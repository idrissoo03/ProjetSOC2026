package tn.enicarthage.hopital.orchestrateur;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.web.client.RestClient;
import tn.enicarthage.hopital.orchestrateur.FauxServeur.Reponse;
import tn.enicarthage.hopital.orchestrateur.client.MoteurClient;
import tn.enicarthage.hopital.orchestrateur.client.PatientsClient;
import tn.enicarthage.hopital.orchestrateur.domaine.EvaluationMoteur;
import tn.enicarthage.hopital.orchestrateur.domaine.FormeRendezVous;
import tn.enicarthage.hopital.orchestrateur.domaine.Mesure;
import tn.enicarthage.hopital.orchestrateur.domaine.MetierException;
import tn.enicarthage.hopital.orchestrateur.domaine.Niveau;
import tn.enicarthage.hopital.orchestrateur.domaine.ServiceIndisponibleException;

/** PatientsClient et MoteurClient : contrats REST, 2 s, un seul nouvel essai sur panne, X-Correlation-Id (ORC-05, ORC-06). */
class ClientsRestTest {

    private static final String REFERENT = """
            {"patientId":"a0000000-0000-4000-8000-000000000001","medecinId":"11111111-1111-4111-8111-111111111111",
             "telephoneMedecin":"+21620000001","nomPatient":"Trabelsi","prenomPatient":"Mohamed","adresse":"Tunis"}""";

    private final FauxServeur serveur = new FauxServeur();
    private final PatientsClient patients = new PatientsClient(RestClient.builder(), serveur.url());
    private final MoteurClient moteur = new MoteurClient(RestClient.builder(), serveur.url());

    @AfterEach
    void fermer() {
        serveur.close();
        MDC.clear();
    }

    @Test
    void referentParCapteurTransmetLIdentifiantDeSuivi() {
        MDC.put("correlationId", "corr-orc-1");
        serveur.reponse = r -> Reponse.json(200, REFERENT);

        var referent = patients.referentParCapteur("CAPT-001").orElseThrow();

        assertThat(referent.medecinId()).isEqualTo(UUID.fromString("11111111-1111-4111-8111-111111111111"));
        assertThat(referent.telephoneMedecin()).isEqualTo("+21620000001");
        assertThat(serveur.recues).singleElement().satisfies(r -> {
            assertThat(r.chemin()).isEqualTo("/patients/par-capteur/CAPT-001");
            assertThat(r.correlationId()).isEqualTo("corr-orc-1");
        });
    }

    @Test
    void capteurInconnuDonneVideSansNouvelEssai() {
        serveur.reponse = r -> Reponse.json(404, "{\"code\":\"PATIENT_INTROUVABLE\",\"message\":\"Aucun patient.\"}");
        assertThat(patients.referentParCapteur("CAPT-999")).isEmpty();
        assertThat(serveur.recues).hasSize(1);
    }

    @Test
    void pasDeMedecinDeGardeDonneVide() {
        serveur.reponse = r -> Reponse.json(404, "{\"code\":\"MEDECIN_INTROUVABLE\",\"message\":\"Aucun.\"}");
        assertThat(patients.medecinDeGarde()).isEmpty();
        assertThat(serveur.recues).singleElement().satisfies(r -> assertThat(r.chemin()).isEqualTo("/interne/medecins/garde"));
    }

    @Test
    void reponse5xxReessayeeUneFoisAvecLeMemeIdentifiantPuisServiceIndisponible() {
        serveur.reponse = r -> Reponse.json(500, "{}");

        assertThatThrownBy(() -> patients.medecinDeGarde())
                .isInstanceOf(ServiceIndisponibleException.class)
                .extracting(e -> ((MetierException) e).code()).isEqualTo("SERVICE_INDISPONIBLE");

        assertThat(serveur.recues).hasSize(2);
        // Hors requête entrante, un identifiant est créé pour l'appel et sert aux deux essais.
        assertThat(serveur.recues.get(0).correlationId()).isNotBlank()
                .isEqualTo(serveur.recues.get(1).correlationId());
    }

    @Test
    void unSeul5xxPuisSuccesReussitAuSecondEssai() {
        serveur.reponse = r -> serveur.recues.size() == 1
                ? Reponse.json(503, "{}") : Reponse.json(200, "{\"id\":\"22222222-2222-4222-8222-222222222222\",\"telephone\":\"+21620000002\"}");
        assertThat(patients.medecinDeGarde()).hasValueSatisfying(g -> assertThat(g.telephone()).isEqualTo("+21620000002"));
        assertThat(serveur.recues).hasSize(2);
    }

    @Test
    void serviceTropLentInterrompuApresDeuxSecondesPuisUnNouvelEssai() {
        serveur.reponse = r -> Reponse.lente(3_000);
        long debut = System.nanoTime();

        assertThatThrownBy(() -> patients.referentParCapteur("CAPT-001")).isInstanceOf(ServiceIndisponibleException.class);

        Duration duree = Duration.ofNanos(System.nanoTime() - debut);
        assertThat(serveur.recues).hasSize(2);
        assertThat(duree).isBetween(Duration.ofMillis(3_900), Duration.ofMillis(5_900));
    }

    @Test
    void serviceArreteDonneServiceIndisponibleApresDeuxEssais() {
        serveur.close();
        assertThatThrownBy(() -> patients.referentParCapteur("CAPT-001"))
                .isInstanceOf(ServiceIndisponibleException.class)
                .hasMessageContaining("Patients");
    }

    @Test
    void moteurRecoitLaRequeteDuContratEtRenvoieLEvaluation() {
        MDC.put("correlationId", "corr-orc-2");
        serveur.reponse = r -> Reponse.json(200, """
                {"scoreTotal":9,"niveau":"CRITIQUE","aggravation":true,
                 "details":[{"constante":"saturation","valeur":93,"points":2}],
                 "explication":"Score 9","recommandation":{"delaiMaxHeures":0,"forme":"URGENCES","motif":"Contact immédiat"}}""");

        EvaluationMoteur e = moteur.evaluer("CAPT-001", Instant.parse("2026-11-29T10:15:00Z"),
                new Mesure(118, 93, 38.6, 98, 22), List.of(6, 7));

        assertThat(e.niveau()).isEqualTo(Niveau.CRITIQUE);
        assertThat(e.recommandation().forme()).isEqualTo(FormeRendezVous.URGENCES);
        assertThat(serveur.recues).singleElement().satisfies(r -> {
            assertThat(r.methode()).isEqualTo("POST");
            assertThat(r.chemin()).isEqualTo("/evaluations");
            assertThat(r.correlationId()).isEqualTo("corr-orc-2");
            assertThat(r.corps()).contains("\"capteurId\":\"CAPT-001\"", "\"horodatage\":\"2026-11-29T10:15:00Z\"",
                    "\"frequenceCardiaque\":118", "\"temperature\":38.6", "\"scoresPrecedents\":[6,7]");
        });
    }

    @Test
    void refus400DuMoteurNEstPasReessaye() {
        serveur.reponse = r -> Reponse.json(400, "{\"code\":\"DONNEES_INVALIDES\",\"message\":\"Saturation impossible.\"}");
        assertThatThrownBy(() -> moteur.evaluer("CAPT-001", Instant.now(), new Mesure(80, 140, 37.0, 120, 16), List.of()))
                .isInstanceOf(MetierException.class)
                .isNotInstanceOf(ServiceIndisponibleException.class)
                .hasMessage("Saturation impossible.")
                .extracting(e -> ((MetierException) e).code()).isEqualTo("DONNEES_INVALIDES");
        assertThat(serveur.recues).hasSize(1);
    }

    /** B1 : forme exacte de la réponse de Patients GET /medecins/{id} (voir PatientsApiTest côté Patients). */
    @Test
    void profilDUnMedecinTelQuePatientsLeRenvoie() {
        serveur.reponse = r -> r.chemin().equals("/medecins/22222222-2222-4222-8222-222222222222")
                ? Reponse.json(200, """
                    {"id":"22222222-2222-4222-8222-222222222222","nom":"Trabelsi","prenom":"Karim",
                     "telephone":"+21620000002","role":"GARDE"}""")
                : Reponse.json(404, "{\"code\":\"MEDECIN_INTROUVABLE\",\"message\":\"Médecin introuvable.\"}");

        var garde = patients.medecin(java.util.UUID.fromString("22222222-2222-4222-8222-222222222222")).orElseThrow();

        assertThat(garde.garde()).isTrue();
        assertThat(garde.telephone()).isEqualTo("+21620000002");
        assertThat(patients.telephoneMedecin(java.util.UUID.randomUUID())).isNull();
    }

    /** ORC-16 : PUT fiche-medicale au nom du médecin, sans X-Medecin-Role, jamais rejoué. */
    @Test
    void modifierFicheEnvoieLAlerteEtNEstPasRejouee() {
        java.util.UUID medecin = java.util.UUID.randomUUID(), patient = java.util.UUID.randomUUID(), alerte = java.util.UUID.randomUUID();
        serveur.reponse = r -> Reponse.json(200, "{}");
        var traitement = new tn.enicarthage.hopital.orchestrateur.domaine.TraitementSaisi(null, "Furosémide", "60 mg",
                "1 fois par jour", java.time.LocalDate.of(2026, 1, 10), null);
        patients.modifierFiche(medecin, patient, false, "Hospitalisation", null, "Pénicilline", java.util.List.of(traitement), alerte);
        assertThat(serveur.recues).singleElement().satisfies(r -> {
            assertThat(r.methode()).isEqualTo("PUT");
            assertThat(r.chemin()).isEqualTo("/patients/" + patient + "/fiche-medicale");
            assertThat(r.corps()).contains("\"alerteId\":\"" + alerte + "\"", "\"aucunChangement\":false", "Pénicilline", "\"debut\":\"2026-01-10\"");
        });

        serveur.recues.clear();
        serveur.reponse = r -> Reponse.json(503, "{}");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> patients.modifierFiche(medecin, patient, true, null, null, null, null, alerte))
                .isInstanceOf(tn.enicarthage.hopital.orchestrateur.domaine.ServiceIndisponibleException.class);
        assertThat(serveur.recues).hasSize(1);
    }
}
