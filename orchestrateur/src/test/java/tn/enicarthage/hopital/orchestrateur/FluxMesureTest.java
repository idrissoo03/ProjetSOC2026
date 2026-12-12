package tn.enicarthage.hopital.orchestrateur;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tn.enicarthage.hopital.orchestrateur.client.AlertesClientMemoire;
import tn.enicarthage.hopital.orchestrateur.client.MoteurClient;
import tn.enicarthage.hopital.orchestrateur.client.PatientsClient;
import tn.enicarthage.hopital.orchestrateur.client.RendezVousClient;
import tn.enicarthage.hopital.orchestrateur.domaine.*;

/**
 * POST /interne/mesures, flux principal de la phase 2 section 3 (ORC-01, ORC-02, ORC-03, ORC-07, NFR-11),
 * en profil « mock » : Alertes et Rendez-vous en mémoire ; Patients et le moteur simulés par Mockito.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("mock")
@ExtendWith(OutputCaptureExtension.class)
class FluxMesureTest {

    private static final String TELEPHONE = "+21620000001";

    @Autowired
    private MockMvc mvc;

    @MockitoSpyBean
    private AlertesClientMemoire alertes;

    @MockitoBean
    private PatientsClient patients;

    @MockitoBean
    private MoteurClient moteur;

    @Autowired
    private RendezVousClient rendezVous;

    private final UUID patient = UUID.randomUUID();
    private final UUID medecin = UUID.randomUUID();
    private final String capteur = "CAPT-" + UUID.randomUUID().toString().substring(0, 8);

    @BeforeEach
    void patientConnu() {
        when(patients.referentParCapteur(capteur)).thenReturn(Optional.of(
                new ReferentCapteur(patient, medecin, TELEPHONE, "Trabelsi", "mohamed", "12 rue de Carthage, Tunis")));
    }

    @AfterEach
    void raz() {
        reset(alertes);
    }

    @Test
    void uneMesureStableEnregistreSeulementLEvaluation(CapturedOutput sortie) throws Exception {
        niveau(Niveau.STABLE, 0, null);

        envoyer("corr-stable").andExpect(status().isAccepted());

        assertThat(alertes.evaluations(patient)).singleElement().satisfies(e -> {
            assertThat(e.niveau()).isEqualTo(Niveau.STABLE);
            assertThat(e.aggravation()).isFalse();
        });
        assertThat(alertes.alertes(medecin, null)).isEmpty();
        assertThat(alertes.recommandations(patient)).isEmpty();
        assertThat(sortie.getOut()).doesNotContain("[SMS SIMULÉ]");
    }

    @Test
    void uneMesureCritiqueCreeUneAlerteEtEnvoieUnSmsSansValeurMesuree(CapturedOutput sortie) throws Exception {
        niveau(Niveau.CRITIQUE, 9, new RecommandationMoteur(0, FormeRendezVous.URGENCES, "Contact immédiat"));

        envoyer("corr-critique").andExpect(status().isAccepted());

        Alerte alerte = assertThat(alertes.alertes(medecin, StatutAlerte.OUVERTE)).singleElement().actual();
        assertThat(alerte.niveau()).isEqualTo(Niveau.CRITIQUE);
        String texte = "ALERTE CRITIQUE : patient M. Trabelsi. Ouvrez le tableau de bord."; // phase 1 section 10
        assertThat(alertes.notifications(alerte.id())).singleElement().satisfies(n -> {
            assertThat(n.type()).isEqualTo(TypeNotification.ALERTE_MEDECIN);
            assertThat(n.statut()).isEqualTo(StatutNotification.ENVOYE);
            assertThat(n.destinataire()).isEqualTo(TypeDestinataire.MEDECIN);
            assertThat(n.telephone()).isEqualTo(TELEPHONE);
            assertThat(n.contenu()).isEqualTo(texte).doesNotContainPattern("[0-9]"); // NFR-11
        });
        assertThat(sortie.getOut()).contains("[SMS SIMULÉ] à " + TELEPHONE + " : " + texte);
        // I5, TRI-06 : recommandation Critique sans créneau ; aucun créneau n'est cherché
        assertThat(alertes.recommandations(patient)).singleElement().satisfies(r -> {
            assertThat(r.motif()).isEqualTo("Contact immédiat ou ambulance");
            assertThat(r.forme()).isEqualTo(FormeRendezVous.URGENCES);
            assertThat(r.delaiMaxHeures()).isZero();
            assertThat(r.creneauProposeDebut()).isNull();
        });
        assertThat(sortie.getOut()).doesNotContain("ProposerPremierCreneau reçu : medecinId=" + medecin);
    }

    @Test
    void uneSecondeMesureCritiqueNEnvoiePasDeSecondSms(CapturedOutput sortie) throws Exception {
        niveau(Niveau.CRITIQUE, 9, null);

        envoyer("corr-critique-1").andExpect(status().isAccepted());
        envoyer("corr-critique-2").andExpect(status().isAccepted());

        assertThat(alertes.evaluations(patient)).hasSize(2);
        Alerte alerte = assertThat(alertes.alertes(medecin, null)).singleElement().actual();
        assertThat(alertes.notifications(alerte.id())).hasSize(1);
        assertThat(sortie.getOut().lines().filter(l -> l.contains("[SMS SIMULÉ]") && l.contains("M. Trabelsi"))).hasSize(1);
    }

    @Test
    void uneMesureUrgenteCreeUneAlerteSansSmsEtUneRecommandation(CapturedOutput sortie) throws Exception {
        niveau(Niveau.URGENT, 6, new RecommandationMoteur(24, FormeRendezVous.PRESENTIEL, "Niveau urgent"));

        envoyer("corr-urgent").andExpect(status().isAccepted());

        Alerte alerte = assertThat(alertes.alertes(medecin, null)).singleElement().actual();
        assertThat(alerte.niveau()).isEqualTo(Niveau.URGENT);
        assertThat(alertes.notifications(alerte.id())).isEmpty();
        assertThat(sortie.getOut()).doesNotContain("[SMS SIMULÉ]");
        assertThat(alertes.recommandations(patient)).singleElement().satisfies(r -> {
            assertThat(r.delaiMaxHeures()).isEqualTo(24);
            assertThat(r.forme()).isEqualTo(FormeRendezVous.PRESENTIEL);
            assertThat(r.statut()).isEqualTo(StatutRecommandation.PROPOSEE);
        });
        // Créneau d'urgence sous 24 h, ou aucun (week-end) : dans les deux cas la recommandation est enregistrée.
        assertThat(sortie.getOut()).contains("[mock Rendez-vous] ProposerPremierCreneau reçu : medecinId=" + medecin
                + ", delaiMaxHeures=24, urgence=true");
    }

    @Test
    void uneMesureASurveillerEnregistreUneRecommandationEnTeleconsultationSansAlerte(CapturedOutput sortie) throws Exception {
        niveau(Niveau.A_SURVEILLER, 3, new RecommandationMoteur(168, FormeRendezVous.TELECONSULTATION, "À surveiller"));

        envoyer("corr-surveiller").andExpect(status().isAccepted());

        assertThat(alertes.alertes(medecin, null)).isEmpty();
        assertThat(sortie.getOut()).doesNotContain("[SMS SIMULÉ]");
        assertThat(alertes.recommandations(patient)).singleElement().satisfies(r -> {
            assertThat(r.delaiMaxHeures()).isEqualTo(168);
            assertThat(r.forme()).isEqualTo(FormeRendezVous.TELECONSULTATION);
            // Une semaine contient toujours un créneau ordinaire libre dans l'agenda vide de la doublure.
            assertThat(r.creneauProposeDebut()).isNotNull();
        });
        assertThat(sortie.getOut()).contains("[mock Rendez-vous] ProposerPremierCreneau reçu : medecinId=" + medecin
                + ", delaiMaxHeures=168, urgence=false");
    }

    @Test
    void sansRecommandationDuMoteurLesValeursDeDepartSontUtilisees() throws Exception {
        niveau(Niveau.A_SURVEILLER, 3, null);

        envoyer("corr-defaut").andExpect(status().isAccepted());

        assertThat(alertes.recommandations(patient)).singleElement().satisfies(r -> {
            assertThat(r.delaiMaxHeures()).isEqualTo(168);
            assertThat(r.forme()).isEqualTo(FormeRendezVous.TELECONSULTATION);
        });
    }

    // --- TRI-08 : pas de recommandation si un rendez-vous est déjà planifié dans le délai ---

    @Test
    void unRendezVousDejaPlanifieDansLeDelaiEmpecheLaRecommandation(CapturedOutput sortie) throws Exception {
        Creneau creneau = rendezVous.proposerPremierCreneau(UUID.randomUUID(), 168, false).orElseThrow();
        RendezVous pris = rendezVous.creerRendezVous(medecin, patient, creneau.debut(), FormeRendezVous.PRESENTIEL, "Suivi");
        niveau(Niveau.A_SURVEILLER, 3, new RecommandationMoteur(168, FormeRendezVous.TELECONSULTATION, "À surveiller"));

        envoyer("corr-tri08").andExpect(status().isAccepted());

        assertThat(alertes.evaluations(patient)).hasSize(1);
        assertThat(alertes.recommandations(patient)).isEmpty();
        assertThat(sortie.getOut()).contains("[mock Rendez-vous] ConsulterAgenda reçu : medecinId=null, patientId=" + patient,
                "rendez-vous " + pris.id() + " déjà planifié")
                .doesNotContain("ProposerPremierCreneau reçu : medecinId=" + medecin);
    }

    @Test
    void unRendezVousAuDelaDuDelaiNEmpechePasLaRecommandation() throws Exception {
        java.time.ZoneId tunis = java.time.ZoneId.of("Africa/Tunis");
        java.time.Instant lundiDansDeuxSemaines = java.time.LocalDate.now(tunis).plusWeeks(2)
                .with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY))
                .atTime(9, 0).atZone(tunis).toInstant();
        rendezVous.creerRendezVous(UUID.randomUUID(), patient, lundiDansDeuxSemaines, FormeRendezVous.PRESENTIEL, "Bilan");
        niveau(Niveau.A_SURVEILLER, 3, new RecommandationMoteur(168, FormeRendezVous.TELECONSULTATION, "À surveiller"));

        envoyer("corr-tri08-loin").andExpect(status().isAccepted());

        assertThat(alertes.recommandations(patient)).hasSize(1);
    }

    @Test
    void unCapteurInconnuEstJournaliseEtIgnore(CapturedOutput sortie) throws Exception {
        when(patients.referentParCapteur(capteur)).thenReturn(Optional.empty());

        envoyer("corr-inconnu").andExpect(status().isAccepted());

        assertThat(alertes.evaluations(patient)).isEmpty();
        assertThat(sortie.getOut()).contains("Capteur " + capteur + " sans patient actif");
    }

    @Test
    void alertesEnPanneDonne503EtLEvaluationResteSansAlerte(CapturedOutput sortie) throws Exception {
        niveau(Niveau.CRITIQUE, 9, null);
        doThrow(new ServiceIndisponibleException("Alertes", null)).when(alertes).creerAlerte(any());

        envoyer("corr-panne")
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("X-Correlation-Id", "corr-panne"))
                .andExpect(jsonPath("$.code").value("SERVICE_INDISPONIBLE"))
                .andExpect(jsonPath("$.correlationId").value("corr-panne"))
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(jsonPath("$.horodatage").isNotEmpty());

        assertThat(alertes.evaluations(patient)).hasSize(1);
        assertThat(alertes.alertes(medecin, null)).isEmpty();
        assertThat(sortie.getOut()).doesNotContain("[SMS SIMULÉ]");
        assertThat(sortie.getOut().lines().filter(l -> l.contains("Alertes ne répond pas"))).singleElement()
                .satisfies(l -> assertThat(l).contains("\"niveau\":\"ERROR\"", "\"correlationId\":\"corr-panne\""));
    }

    @Test
    void unePanneAvantLEvaluationNEnregistreRien() throws Exception {
        when(moteur.evaluer(eq(capteur), any(), any(), anyList()))
                .thenThrow(new ServiceIndisponibleException("Moteur", null));

        envoyer("corr-moteur").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Le service Moteur ne répond pas."));

        assertThat(alertes.evaluations(patient)).isEmpty();
    }

    @Test
    void uneMesureIncompleteDonne400() throws Exception {
        mvc.perform(post("/interne/mesures").header("X-Correlation-Id", "corr-400")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"capteurId\":\"" + capteur + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DONNEES_INVALIDES"))
                .andExpect(jsonPath("$.correlationId").value("corr-400"));
    }

    private void niveau(Niveau niveau, int score, RecommandationMoteur recommandation) {
        when(moteur.evaluer(eq(capteur), any(), any(), anyList())).thenReturn(new EvaluationMoteur(score, niveau, false,
                List.of(new PointsConstante("saturation", 93, 2)), "Score " + score, recommandation));
    }

    private ResultActions envoyer(String correlationId) throws Exception {
        return mvc.perform(post("/interne/mesures").header("X-Correlation-Id", correlationId)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"mesureId":"%s","capteurId":"%s","horodatage":"2026-12-05T10:15:00Z","recuLe":"2026-12-05T10:15:01Z",
                         "mesure":{"frequenceCardiaque":118,"saturation":93,"temperature":38.6,"tensionSystolique":98,
                         "frequenceRespiratoire":22}}""".formatted(UUID.randomUUID(), capteur)));
    }
}
