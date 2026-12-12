package tn.enicarthage.hopital.orchestrateur;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tn.enicarthage.hopital.orchestrateur.client.*;
import tn.enicarthage.hopital.orchestrateur.domaine.*;

/** API du navigateur (phase 2 section 9) : droits du médecin, ORC-04, ALE-07 avec ambulance simulée. */
@SpringBootTest
@AutoConfigureMockMvc
class ApiNavigateurTest {

    @Autowired private MockMvc mvc;
    @Autowired private ServiceAmbulanceSimule ambulance;
    @MockitoBean private PatientsClient patients;
    @MockitoBean private ConstantesClient constantes;
    @MockitoBean private AlertesClient alertes;
    @MockitoBean private RendezVousClient rendezVous;

    private final UUID medecin = UUID.randomUUID();
    private final UUID autreMedecin = UUID.randomUUID();
    private final UUID patient = UUID.randomUUID();
    private final UUID alerteId = UUID.randomUUID();
    private final UUID recoId = UUID.randomUUID();
    private final Instant creneau = Instant.parse("2026-12-07T08:00:00Z");

    @BeforeEach
    void donnees() {
        when(patients.patientDuMedecin(medecin, patient)).thenReturn(
                new PatientSuivi(patient, medecin, "CAPT-001", "Trabelsi", "Mohamed", "+21620000009", "12 rue de Carthage, Tunis"));
        when(patients.patientDuMedecin(eq(autreMedecin), any()))
                .thenThrow(new MetierException("ACCES_REFUSE", "Ce patient n'est pas suivi par ce médecin."));
        when(alertes.alerte(alerteId)).thenReturn(Optional.of(alerte(StatutAlerte.OUVERTE)));
        when(alertes.recommandation(recoId)).thenReturn(Optional.of(recommandation(StatutRecommandation.PROPOSEE)));
    }

    @Test
    void delaisDesPaliersPourLeCompteAReboursDuClient() throws Exception {
        mvc.perform(get("/api/escalade").header("X-Medecin-Id", medecin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.critiqueMinutes[0]").isNumber())
                .andExpect(jsonPath("$.critiqueMinutes.length()").value(2));
    }

    @Test
    void mesuresDuPatientEnJson() throws Exception {
        Instant debut = Instant.parse("2026-12-01T00:00:00Z"), fin = Instant.parse("2026-12-02T00:00:00Z");
        when(constantes.historique("CAPT-001", debut, fin)).thenReturn(
                List.of(new MesureDatee(Instant.parse("2026-12-01T10:00:00Z"), 88, 97, 37.1, 125, 16)));

        mvc.perform(get("/api/patients/{id}/mesures", patient).header("X-Medecin-Id", medecin)
                        .param("debut", debut.toString()).param("fin", fin.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].horodatage").value("2026-12-01T10:00:00Z"))
                .andExpect(jsonPath("$[0].saturation").value(97));
    }

    @Test
    void mesuresDUnPatientDUnAutreMedecinRefusees() throws Exception {
        mvc.perform(get("/api/patients/{id}/mesures", patient).header("X-Medecin-Id", autreMedecin)
                        .param("debut", "2026-12-01T00:00:00Z").param("fin", "2026-12-02T00:00:00Z"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCES_REFUSE"))
                .andExpect(jsonPath("$.message").value("Ce patient n'est pas suivi par ce médecin."))
                .andExpect(jsonPath("$.correlationId").exists())
                .andExpect(jsonPath("$.horodatage").exists());
        verify(constantes, never()).historique(any(), any(), any());
    }

    @Test
    void sansMedecinIdentifieNonAuthentifie() throws Exception {
        mvc.perform(post("/api/recommandations/{id}/refus", recoId))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("NON_AUTHENTIFIE"));
    }

    @Test
    void decisionAmbulanceDemandeLAmbulanceSimulee() throws Exception {
        when(alertes.deciderAlerte(alerteId, DecisionAlerte.AMBULANCE_DEMANDEE, "Détresse"))
                .thenReturn(alerte(StatutAlerte.DECIDEE));

        mvc.perform(json(post("/api/alertes/{id}/decision", alerteId),
                        "{\"decision\":\"AMBULANCE_DEMANDEE\",\"commentaire\":\"Détresse\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(alerteId.toString()));

        assertThat(ambulance.demandes()).filteredOn(d -> d.alerteId().equals(alerteId)).singleElement()
                .satisfies(d -> assertThat(d.adresse()).isEqualTo("12 rue de Carthage, Tunis"));
    }

    @Test
    void pasDeSecondeAmbulanceApresCelleDeLEscalade() throws Exception {
        when(alertes.deciderAlerte(alerteId, DecisionAlerte.AMBULANCE_DEMANDEE, null)).thenReturn(alerte(StatutAlerte.DECIDEE));
        when(alertes.ambulanceDemandee(alerteId)).thenReturn(true);

        mvc.perform(json(post("/api/alertes/{id}/decision", alerteId), "{\"decision\":\"AMBULANCE_DEMANDEE\"}"))
                .andExpect(status().isOk());

        assertThat(ambulance.demandes()).noneMatch(d -> d.alerteId().equals(alerteId));
    }

    @Test
    void decisionFausseAlerteSansAmbulance() throws Exception {
        when(alertes.deciderAlerte(alerteId, DecisionAlerte.FAUSSE_ALERTE, null)).thenReturn(alerte(StatutAlerte.CLOTUREE));

        mvc.perform(json(post("/api/alertes/{id}/decision", alerteId), "{\"decision\":\"FAUSSE_ALERTE\"}"))
                .andExpect(status().isOk());

        assertThat(ambulance.demandes()).noneMatch(d -> d.alerteId().equals(alerteId));
    }

    @Test
    void decisionSurLAlerteDUnAutreMedecinRefusee() throws Exception {
        mvc.perform(post("/api/alertes/{id}/decision", alerteId).header("X-Medecin-Id", autreMedecin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"AMBULANCE_DEMANDEE\"}"))
                .andExpect(status().isForbidden());
        verify(alertes, never()).deciderAlerte(any(), any(), any());
        assertThat(ambulance.demandes()).noneMatch(d -> d.alerteId().equals(alerteId));
    }

    @Test
    void decisionAmbulanceInscritLaDemandeSurLAlerte() throws Exception {
        when(alertes.deciderAlerte(alerteId, DecisionAlerte.AMBULANCE_DEMANDEE, null)).thenReturn(alerte(StatutAlerte.DECIDEE));
        when(patients.telephoneMedecin(medecin)).thenReturn("+21620000001");

        mvc.perform(json(post("/api/alertes/{id}/decision", alerteId), "{\"decision\":\"AMBULANCE_DEMANDEE\"}"))
                .andExpect(status().isOk());

        verify(alertes).enregistrerNotification(org.mockito.ArgumentMatchers.argThat(n ->
                n.alerteId().equals(alerteId) && n.type() == TypeNotification.AMBULANCE
                        && n.contenu().contains("12 rue de Carthage, Tunis")));
    }

    @Test
    void appelSuspendLEscalade() throws Exception {
        when(alertes.suspendreEscalade(alerteId)).thenReturn(alerte(StatutAlerte.OUVERTE));
        mvc.perform(post("/api/alertes/{id}/appel", alerteId).header("X-Medecin-Id", medecin)).andExpect(status().isOk());
        verify(alertes).suspendreEscalade(alerteId);
    }

    @Test
    void appelParUnAutreMedecinRefuse() throws Exception {
        mvc.perform(post("/api/alertes/{id}/appel", alerteId).header("X-Medecin-Id", autreMedecin))
                .andExpect(status().isForbidden());
        verify(alertes, never()).suspendreEscalade(any());
    }

    @Test
    void compteRenduPuisCloture() throws Exception {
        when(alertes.alerte(alerteId)).thenReturn(Optional.of(alerte(StatutAlerte.DECIDEE)));
        when(alertes.enregistrerCompteRendu(alerteId, false, "Traitement adapté")).thenReturn(alerte(StatutAlerte.DECIDEE));
        when(alertes.cloturerAlerte(alerteId)).thenReturn(alerte(StatutAlerte.CLOTUREE));

        mvc.perform(json(post("/api/alertes/{id}/compte-rendu", alerteId),
                        "{\"aucunChangement\":false,\"resume\":\"Traitement adapté\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("CLOTUREE"));

        // ORC-16 : fiche médicale (Patients) d'abord, puis compte rendu et clôture (Alertes)
        var ordre = inOrder(patients, alertes);
        ordre.verify(patients).modifierFiche(medecin, patient, false, "Traitement adapté", null, null, null, alerteId);
        ordre.verify(alertes).enregistrerCompteRendu(alerteId, false, "Traitement adapté");
        ordre.verify(alertes).cloturerAlerte(alerteId);
    }

    @Test
    void compteRenduAvantLaDecisionNEcritPasLaFiche() throws Exception {
        mvc.perform(json(post("/api/alertes/{id}/compte-rendu", alerteId), "{\"aucunChangement\":true}"))
                .andExpect(status().isBadRequest());
        verify(patients, never()).modifierFiche(any(), any(), org.mockito.ArgumentMatchers.anyBoolean(), any(), any(), any(), any(), any());
        verify(alertes, never()).enregistrerCompteRendu(any(), org.mockito.ArgumentMatchers.anyBoolean(), any());
    }

    @Test
    void ficheEnEchecRienNEstClos() throws Exception {
        when(alertes.alerte(alerteId)).thenReturn(Optional.of(alerte(StatutAlerte.DECIDEE)));
        org.mockito.Mockito.doThrow(new ServiceIndisponibleException("Patients", new java.io.IOException("x")))
                .when(patients).modifierFiche(any(), any(), org.mockito.ArgumentMatchers.anyBoolean(), any(), any(), any(), any(), any());
        mvc.perform(json(post("/api/alertes/{id}/compte-rendu", alerteId), "{\"aucunChangement\":true}"))
                .andExpect(status().isServiceUnavailable());
        verify(alertes, never()).enregistrerCompteRendu(any(), org.mockito.ArgumentMatchers.anyBoolean(), any());
    }

    @Test
    void laGardeRemplitLeCompteRenduDUneAlerteTransmiseEnSonNom() throws Exception {
        when(alertes.alerte(alerteId)).thenReturn(Optional.of(new Alerte(alerteId, patient, Niveau.CRITIQUE, StatutAlerte.DECIDEE,
                Instant.now(), DecisionAlerte.AMBULANCE_DEMANDEE, Instant.now(), 1, Instant.now(), Instant.now(), null, medecin)));
        when(patients.medecin(autreMedecin)).thenReturn(Optional.of(new ProfilMedecin(autreMedecin, "Trabelsi", "Karim", "+21620000002", "GARDE")));
        when(alertes.enregistrerCompteRendu(alerteId, false, "Hospitalisation")).thenReturn(alerte(StatutAlerte.CLOTUREE));
        mvc.perform(post("/api/alertes/{id}/compte-rendu", alerteId).header("X-Medecin-Id", autreMedecin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"aucunChangement\":false,\"resume\":\"Hospitalisation\"}"))
                .andExpect(status().isOk());
        verify(patients).modifierFiche(autreMedecin, patient, false, "Hospitalisation", null, null, null, alerteId);
    }

    // --- POST /api/rendez-vous (RDV-03) ---

    @Test
    void prendreUnRendezVousDepuisLAgenda() throws Exception {
        UUID rdvId = UUID.randomUUID();
        when(rendezVous.creerRendezVous(medecin, patient, creneau, FormeRendezVous.PRESENTIEL, "Contrôle"))
                .thenReturn(new RendezVous(rdvId, medecin, patient, creneau, creneau.plusSeconds(1200),
                        FormeRendezVous.PRESENTIEL, "Contrôle", false, "PLANIFIE"));
        mvc.perform(json(post("/api/rendez-vous"), "{\"patientId\":\"" + patient + "\",\"debut\":\"" + creneau
                        + "\",\"forme\":\"PRESENTIEL\",\"motif\":\"Contrôle\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(rdvId.toString()));
    }

    @Test
    void rendezVousPourLePatientDUnAutreMedecinRefuse() throws Exception {
        mvc.perform(post("/api/rendez-vous").header("X-Medecin-Id", autreMedecin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":\"" + patient + "\",\"debut\":\"" + creneau + "\",\"forme\":\"PRESENTIEL\",\"motif\":\"x\"}"))
                .andExpect(status().isForbidden());
        verify(rendezVous, never()).creerRendezVous(any(), any(), any(), any(), any());
    }

    @Test
    void rendezVousSurUnCreneauPrisDonne409() throws Exception {
        when(rendezVous.creerRendezVous(any(), any(), any(), any(), any()))
                .thenThrow(new MetierException("CRENEAU_OCCUPE", "Ce créneau vient d'être pris."));
        mvc.perform(json(post("/api/rendez-vous"), "{\"patientId\":\"" + patient + "\",\"debut\":\"" + creneau
                        + "\",\"forme\":\"PRESENTIEL\",\"motif\":\"Contrôle\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CRENEAU_OCCUPE"));
    }

    @Test
    void clotureSansCompteRenduRefusee() throws Exception {
        mvc.perform(json(post("/api/alertes/{id}/compte-rendu", alerteId), "{\"aucunChangement\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DONNEES_INVALIDES"));
        verify(alertes, never()).enregistrerCompteRendu(any(), org.mockito.ArgumentMatchers.anyBoolean(), any());
        verify(alertes, never()).cloturerAlerte(any());
    }

    // --- B2 : le médecin de garde agit sur les alertes qui lui sont transmises, et seulement celles-là ---

    @Test
    void laGardeDecideSurUneAlerteTransmise() throws Exception {
        Alerte transmise = new Alerte(alerteId, patient, Niveau.CRITIQUE, StatutAlerte.OUVERTE, Instant.now(), null, null,
                1, Instant.now(), Instant.now(), null, medecin);
        when(alertes.alerte(alerteId)).thenReturn(Optional.of(transmise));
        when(patients.medecin(autreMedecin)).thenReturn(Optional.of(new ProfilMedecin(autreMedecin, "Trabelsi", "Karim", "+21620000002", "GARDE")));
        when(alertes.deciderAlerte(alerteId, DecisionAlerte.RENDEZ_VOUS_PLANIFIE, null)).thenReturn(transmise);
        when(alertes.suspendreEscalade(alerteId)).thenReturn(transmise);

        mvc.perform(post("/api/alertes/{id}/decision", alerteId).header("X-Medecin-Id", autreMedecin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"RENDEZ_VOUS_PLANIFIE\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/alertes/{id}/appel", alerteId).header("X-Medecin-Id", autreMedecin))
                .andExpect(status().isOk());
        verify(alertes).deciderAlerte(alerteId, DecisionAlerte.RENDEZ_VOUS_PLANIFIE, null);
    }

    @Test
    void laGardeEstRefuseeSurUneAlerteNonTransmise() throws Exception {
        when(patients.medecin(autreMedecin)).thenReturn(Optional.of(new ProfilMedecin(autreMedecin, "Trabelsi", "Karim", "+21620000002", "GARDE")));
        mvc.perform(post("/api/alertes/{id}/appel", alerteId).header("X-Medecin-Id", autreMedecin))
                .andExpect(status().isForbidden());
        verify(alertes, never()).suspendreEscalade(any());
    }

    @Test
    void unAutreReferentEstRefuseMemeSurUneAlerteTransmise() throws Exception {
        when(alertes.alerte(alerteId)).thenReturn(Optional.of(new Alerte(alerteId, patient, Niveau.CRITIQUE, StatutAlerte.OUVERTE,
                Instant.now(), null, null, 1, Instant.now(), Instant.now(), null, medecin)));
        when(patients.medecin(autreMedecin)).thenReturn(Optional.of(new ProfilMedecin(autreMedecin, "X", "Y", "+2160", "REFERENT")));
        mvc.perform(post("/api/alertes/{id}/appel", alerteId).header("X-Medecin-Id", autreMedecin))
                .andExpect(status().isForbidden());
    }

    @Test
    void etatDuCapteur() throws Exception {
        when(constantes.statutCapteur("CAPT-001")).thenReturn(new StatutCapteur("CAPT-001", true, Instant.parse("2026-12-05T10:00:00Z")));
        mvc.perform(get("/api/patients/{id}/capteur", patient).header("X-Medecin-Id", medecin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.silencieux").value(true))
                .andExpect(jsonPath("$.derniereMesure").value("2026-12-05T10:00:00Z"));
    }

    @Test
    void agendaDuMedecinConnecte() throws Exception {
        Instant debut = Instant.parse("2026-12-07T00:00:00Z"), fin = Instant.parse("2026-12-14T00:00:00Z");
        when(rendezVous.consulterAgenda(medecin, null, debut, fin)).thenReturn(List.of(new RendezVous(UUID.randomUUID(),
                medecin, patient, creneau, creneau.plusSeconds(1200), FormeRendezVous.PRESENTIEL, "Suivi", false, "PLANIFIE")));
        mvc.perform(get("/api/rendez-vous").header("X-Medecin-Id", medecin)
                        .param("debut", debut.toString()).param("fin", fin.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].statut").value("PLANIFIE"));
    }

    @Test
    void routeInconnueDonne404() throws Exception {
        mvc.perform(get("/api/inexistant").header("X-Medecin-Id", medecin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
    }

    @Test
    void acceptationCreeLeRendezVousPuisAccepte() throws Exception {
        UUID rdvId = UUID.randomUUID();
        when(rendezVous.creerRendezVous(medecin, patient, creneau, FormeRendezVous.TELECONSULTATION, "Niveau urgent"))
                .thenReturn(new RendezVous(rdvId, medecin, patient, creneau, creneau.plusSeconds(1200),
                        FormeRendezVous.TELECONSULTATION, "Niveau urgent", false, "PLANIFIE"));
        when(alertes.accepterRecommandation(recoId, rdvId)).thenReturn(recommandation(StatutRecommandation.ACCEPTEE));

        mvc.perform(json(post("/api/recommandations/{id}/acceptation", recoId), "{\"forme\":\"TELECONSULTATION\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ACCEPTEE"));

        var ordre = inOrder(rendezVous, alertes);
        ordre.verify(rendezVous).creerRendezVous(medecin, patient, creneau, FormeRendezVous.TELECONSULTATION, "Niveau urgent");
        ordre.verify(alertes).accepterRecommandation(recoId, rdvId);
    }

    /** TRI-08 : un rendez-vous déjà planifié dans le délai bloque l'acceptation, avec sa date à l'heure de Tunis. */
    @Test
    void acceptationRefuseeSiUnRendezVousExisteDejaDansLeDelai() throws Exception {
        Instant prevu = Instant.parse("2026-12-09T15:20:00Z");
        when(rendezVous.consulterAgenda(org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.eq(patient), any(), any()))
                .thenReturn(java.util.List.of(new RendezVous(UUID.randomUUID(), medecin, patient, prevu, prevu.plusSeconds(1200),
                        FormeRendezVous.URGENCES, "x", true, "PLANIFIE")));

        mvc.perform(json(post("/api/recommandations/{id}/acceptation", recoId), "{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("mercredi 9 décembre à 16:20")));

        verify(rendezVous, never()).creerRendezVous(any(), any(), any(), any(), any());
        verify(alertes, never()).accepterRecommandation(any(), any());
    }

    // --- Rendez-vous choisi sur une alerte (phase 1 scénario 1, étape 8) ---

    private static final String CHOIX = "{\"debut\":\"2026-12-09T15:20:00Z\",\"forme\":\"URGENCES\",\"motif\":\"Alerte critique\"}";

    @Test
    void creneauProposeSelonLeNiveau() throws Exception {
        when(alertes.alerte(alerteId)).thenReturn(Optional.of(alerte(StatutAlerte.OUVERTE)));
        mvc.perform(get("/api/alertes/{id}/creneau", alerteId).header("X-Medecin-Id", medecin))
                .andExpect(status().isOk());
        verify(rendezVous).proposerPremierCreneau(org.mockito.ArgumentMatchers.eq(medecin),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.eq(true));
    }

    @Test
    void rendezVousCreeAvantLaDecision() throws Exception {
        Instant debut = Instant.parse("2026-12-09T15:20:00Z");
        when(alertes.alerte(alerteId)).thenReturn(Optional.of(alerte(StatutAlerte.OUVERTE)));
        when(rendezVous.creerRendezVous(medecin, patient, debut, FormeRendezVous.URGENCES, "Alerte critique"))
                .thenReturn(new RendezVous(UUID.randomUUID(), medecin, patient, debut, debut.plusSeconds(1200),
                        FormeRendezVous.URGENCES, "Alerte critique", true, "PLANIFIE"));
        when(alertes.deciderAlerte(any(), any(), any())).thenReturn(alerte(StatutAlerte.DECIDEE));

        mvc.perform(json(post("/api/alertes/{id}/rendez-vous", alerteId), CHOIX)).andExpect(status().isOk());

        var ordre = inOrder(rendezVous, alertes);
        ordre.verify(rendezVous).creerRendezVous(medecin, patient, debut, FormeRendezVous.URGENCES, "Alerte critique");
        ordre.verify(alertes).deciderAlerte(alerteId, DecisionAlerte.RENDEZ_VOUS_PLANIFIE,
                "Rendez-vous le mercredi 9 décembre à 16:20, Urgences");
    }

    @Test
    void creneauPrisRienNEstDecide() throws Exception {
        when(alertes.alerte(alerteId)).thenReturn(Optional.of(alerte(StatutAlerte.OUVERTE)));
        when(rendezVous.creerRendezVous(any(), any(), any(), any(), any()))
                .thenThrow(new MetierException("CRENEAU_OCCUPE", "Ce créneau vient d'être pris."));
        mvc.perform(json(post("/api/alertes/{id}/rendez-vous", alerteId), CHOIX))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CRENEAU_OCCUPE"));
        verify(alertes, never()).deciderAlerte(any(), any(), any());
    }

    @Test
    void creneauOccupeNeModifieRien() throws Exception {
        when(rendezVous.creerRendezVous(any(), any(), any(), any(), any()))
                .thenThrow(new MetierException("CRENEAU_OCCUPE", "Ce créneau vient d'être pris."));

        mvc.perform(json(post("/api/recommandations/{id}/acceptation", recoId), "{}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CRENEAU_OCCUPE"))
                .andExpect(jsonPath("$.message").value("Ce créneau vient d'être pris."));
        verify(alertes, never()).accepterRecommandation(any(), any());
    }

    @Test
    void rendezVousIndisponibleNeModifieRien() throws Exception {
        when(rendezVous.creerRendezVous(any(), any(), any(), any(), any()))
                .thenThrow(new ServiceIndisponibleException("Rendez-vous", new java.io.IOException("refus de connexion")));

        mvc.perform(json(post("/api/recommandations/{id}/acceptation", recoId), "{}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("SERVICE_INDISPONIBLE"));
        verify(alertes, never()).accepterRecommandation(any(), any());
    }

    @Test
    void refusDUneRecommandation() throws Exception {
        when(alertes.refuserRecommandation(recoId)).thenReturn(recommandation(StatutRecommandation.REFUSEE));
        mvc.perform(post("/api/recommandations/{id}/refus", recoId).header("X-Medecin-Id", medecin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("REFUSEE"));
    }

    @Test
    void refusParUnAutreMedecinRefuse() throws Exception {
        mvc.perform(post("/api/recommandations/{id}/refus", recoId).header("X-Medecin-Id", autreMedecin))
                .andExpect(status().isForbidden());
        verify(alertes, never()).refuserRecommandation(any());
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder r, String corps) {
        return r.header("X-Medecin-Id", medecin).contentType(MediaType.APPLICATION_JSON).content(corps);
    }

    private Alerte alerte(StatutAlerte statut) {
        return new Alerte(alerteId, patient, Niveau.CRITIQUE, statut, Instant.now(), null, null, 0, null, null, null, medecin);
    }

    private Recommandation recommandation(StatutRecommandation statut) {
        return new Recommandation(recoId, patient, 24, FormeRendezVous.PRESENTIEL, "Niveau urgent", creneau, statut, null);
    }
}
