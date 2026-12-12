package tn.enicarthage.hopital.patients;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** API complète sur H2 avec les données de démonstration (db/demo). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PatientsApiTest {

    private static final String REFERENT = "11111111-1111-4111-8111-111111111111";
    private static final String GARDE = "22222222-2222-4222-8222-222222222222";
    private static final String PATIENT_CAPT_001 = "a0000000-0000-4000-8000-000000000001";
    private static final String PATIENT_CAPT_003 = "a0000000-0000-4000-8000-000000000003";
    private static final String MESSAGE_CONNEXION = "Login ou mot de passe incorrect.";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private tn.enicarthage.hopital.patients.client.ClientAlertes alertes;

    /** Un second référent avec un patient à lui, recréé pour chaque test. */
    private UUID autreReferent;
    private UUID patientDeLAutre;

    @BeforeEach
    void autreMedecin() {
        autreReferent = UUID.randomUUID();
        patientDeLAutre = UUID.randomUUID();
        jdbc.update("INSERT INTO medecin VALUES (?, 'Zribi', 'Nadia', ?, 'x', '+21620009999', 'REFERENT')",
                autreReferent, "dr." + autreReferent);
        jdbc.update("""
                INSERT INTO patient VALUES (?, 'Kefi', 'Ali', DATE '1949-02-02', '+21650009999', '1 rue X, Tunis',
                ?, ?, TRUE, ?)""", patientDeLAutre, "CAPT-" + patientDeLAutre, autreReferent, OffsetDateTime.now());
    }

    // --- PAT-08 : connexion ---

    // --- PAT-04, PAT-05, PAT-06, PAT-14 ---

    private String nouveauPatient() throws Exception {
        String capteur = "CAPT-T" + UUID.randomUUID().toString().substring(0, 6);
        String corps = "{\"nom\":\"Gharbi\",\"prenom\":\"Leila\",\"dateNaissance\":\"1950-02-03\",\"telephone\":\"+21620000300\","
                + "\"adresse\":\"3 rue de Tunis\",\"capteurId\":\"" + capteur + "\"}";
        String reponse = mvc.perform(post("/patients").header("X-Medecin-Id", autreReferent).contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(reponse, "$.id");
    }

    @Test
    void modifierUnPatientEtRefuserUnCapteurDejaPris() throws Exception {
        String id = nouveauPatient();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/patients/{id}", id)
                        .header("X-Medecin-Id", autreReferent).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"Gharbi\",\"prenom\":\"Leila\",\"dateNaissance\":\"1950-02-03\",\"telephone\":\"+21620000399\",\"adresse\":\"5 avenue Bourguiba\",\"capteurId\":\"CAPT-T-NEUF-" + id.substring(0, 4) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telephone").value("+21620000399"))
                .andExpect(jsonPath("$.adresse").value("5 avenue Bourguiba"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/patients/{id}", id)
                        .header("X-Medecin-Id", autreReferent).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"G\",\"prenom\":\"L\",\"dateNaissance\":\"1950-02-03\",\"telephone\":\"+2162\",\"adresse\":\"x\",\"capteurId\":\"CAPT-001\"}"))
                .andExpect(status().isConflict());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/patients/{id}", id)
                        .header("X-Medecin-Id", GARDE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"G\",\"prenom\":\"L\",\"dateNaissance\":\"1950-02-03\",\"telephone\":\"+2162\",\"adresse\":\"x\",\"capteurId\":\"CAPT-X1\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void confierAUnAutreReferentPuisLAncienNeLeVoitPlus() throws Exception {
        String id = nouveauPatient();
        UUID troisieme = UUID.randomUUID();
        jdbc.update("INSERT INTO medecin VALUES (?, 'Haddad', 'Sami', ?, 'x', '+21620008888', 'REFERENT')", troisieme, "dr." + troisieme);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/patients/{id}/medecin", id)
                        .header("X-Medecin-Id", autreReferent).contentType(MediaType.APPLICATION_JSON).content("{\"medecinId\":\"" + GARDE + "\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/patients/{id}/medecin", id)
                        .header("X-Medecin-Id", autreReferent).contentType(MediaType.APPLICATION_JSON).content("{\"medecinId\":\"" + troisieme + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.medecinId").value(troisieme.toString()));
        mvc.perform(get("/patients/{id}", id).header("X-Medecin-Id", autreReferent)).andExpect(status().isForbidden());
    }

    @Test
    void retirerDesactiveSansSupprimer() throws Exception {
        String id = nouveauPatient();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/patients/{id}", id)
                        .header("X-Medecin-Id", GARDE)).andExpect(status().isForbidden());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/patients/{id}", id)
                        .header("X-Medecin-Id", autreReferent)).andExpect(status().isNoContent());
        mvc.perform(get("/patients/{id}", id).header("X-Medecin-Id", autreReferent))
                .andExpect(status().isOk()).andExpect(jsonPath("$.actif").value(false));
    }

    @Test
    void ficheModifieeEtHistoriqueConserve() throws Exception {
        String id = nouveauPatient();
        var put = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/patients/{id}/fiche-medicale", id);
        mvc.perform(put.header("X-Medecin-Id", autreReferent).header("X-Medecin-Role", "REFERENT").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aucunChangement\":false,\"resume\":\"Allergie à la pénicilline ajoutée\",\"allergies\":\"Pénicilline\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allergies").value("Pénicilline"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/patients/{id}/fiche-medicale", id)
                        .header("X-Medecin-Id", autreReferent).contentType(MediaType.APPLICATION_JSON).content("{\"aucunChangement\":true}"))
                .andExpect(status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/patients/{id}/fiche-medicale", id)
                        .header("X-Medecin-Id", autreReferent).contentType(MediaType.APPLICATION_JSON).content("{\"aucunChangement\":false}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/patients/{id}/fiche-medicale/historique", id).header("X-Medecin-Id", autreReferent))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].aucunChangement").value(true))
                .andExpect(jsonPath("$[1].resume").value("Allergie à la pénicilline ajoutée"))
                .andExpect(jsonPath("$[1].medecinId").value(autreReferent.toString()));
    }

    /** WEB-16 : ajouter, modifier et arrêter un traitement ; une saisie refusée n'écrit rien. */
    @Test
    void lesTraitementsSontAjoutesPuisModifiesSansSuppression() throws Exception {
        String id = nouveauPatient();
        String nouveau = "{\"medicament\":\"Furosémide\",\"dose\":\"40 mg\",\"frequence\":\"1 fois par jour\",\"debut\":\"2026-01-10\"}";
        String reponse = modifier(id, "{\"aucunChangement\":false,\"resume\":\"Diurétique\",\"traitements\":[" + nouveau + "]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.traitements.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        String traitement = com.jayway.jsonpath.JsonPath.read(reponse, "$.traitements[0].id");

        modifier(id, "{\"aucunChangement\":false,\"resume\":\"Arrêt\",\"traitements\":[{\"id\":\"" + traitement + "\","
                + "\"medicament\":\"Furosémide\",\"dose\":\"60 mg\",\"frequence\":\"1 fois par jour\",\"debut\":\"2026-01-10\",\"fin\":\"2026-02-01\"}]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.traitements.length()").value(1))
                .andExpect(jsonPath("$.traitements[0].dose").value("60 mg"))
                .andExpect(jsonPath("$.traitements[0].fin").value("2026-02-01"));

        // Traitement inconnu pour ce patient : tout est refusé, y compris les allergies saisies avec.
        modifier(id, "{\"aucunChangement\":false,\"resume\":\"x\",\"allergies\":\"Latex\",\"traitements\":[{\"id\":\"" + UUID.randomUUID()
                + "\",\"medicament\":\"A\",\"dose\":\"1\",\"frequence\":\"1\",\"debut\":\"2026-01-10\"}]}")
                .andExpect(status().isBadRequest());
        modifier(id, "{\"aucunChangement\":false,\"resume\":\"x\",\"traitements\":[{\"medicament\":\" \",\"dose\":\"1\",\"frequence\":\"1\",\"debut\":\"2026-01-10\"}]}")
                .andExpect(status().isBadRequest());
        transmettre(id);
        mvc.perform(get("/patients/{id}/fiche-medicale", id).header("X-Medecin-Id", GARDE))
                .andExpect(jsonPath("$.allergies").value(""));
    }

    private org.springframework.test.web.servlet.ResultActions modifier(String id, String corps) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/patients/{id}/fiche-medicale", id)
                .header("X-Medecin-Id", GARDE).contentType(MediaType.APPLICATION_JSON)
                .content(corps.replaceFirst("\\{", "{\"alerteId\":\"" + UUID.randomUUID() + "\",")));
    }

    @Test
    void laGardeNEcritLaFicheQueParLOrchestrateurAvecUneAlerte() throws Exception {
        String id = nouveauPatient();
        String alerte = UUID.randomUUID().toString();
        String corps = "{\"aucunChangement\":false,\"resume\":\"Hospitalisation\",\"alerteId\":\"" + alerte + "\"}";
        // Depuis le navigateur : la Gateway ajoute X-Medecin-Role.
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/patients/{id}/fiche-medicale", id)
                        .header("X-Medecin-Id", GARDE).header("X-Medecin-Role", "GARDE").contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isForbidden());
        // Sans alerte : refusé.
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/patients/{id}/fiche-medicale", id)
                        .header("X-Medecin-Id", GARDE).contentType(MediaType.APPLICATION_JSON).content("{\"aucunChangement\":false,\"resume\":\"x\"}"))
                .andExpect(status().isForbidden());
        // Appel interne de l'orchestrateur pour une alerte transmise : accepté, auteur = la garde.
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/patients/{id}/fiche-medicale", id)
                        .header("X-Medecin-Id", GARDE).contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isOk());
        transmettre(id);
        mvc.perform(get("/patients/{id}/fiche-medicale/historique", id).header("X-Medecin-Id", GARDE))
                .andExpect(jsonPath("$[0].medecinId").value(GARDE))
                .andExpect(jsonPath("$[0].alerteId").value(alerte));
    }

    @Test
    void profilDUnMedecinAvecTelephoneEtRole() throws Exception {
        mvc.perform(get("/medecins/{id}", "22222222-2222-4222-8222-222222222222"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("22222222-2222-4222-8222-222222222222"))
                .andExpect(jsonPath("$.nom").value("Trabelsi"))
                .andExpect(jsonPath("$.prenom").value("Karim"))
                .andExpect(jsonPath("$.telephone").isString())
                .andExpect(jsonPath("$.role").value("GARDE"))
                .andExpect(jsonPath("$.login").doesNotExist())
                .andExpect(jsonPath("$.motDePasseHash").doesNotExist());
    }

    @Test
    void medecinInconnuDonne404() throws Exception {
        mvc.perform(get("/medecins/{id}", java.util.UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEDECIN_INTROUVABLE"));
    }

    @Test
    void routeInconnueDonne404() throws Exception {
        mvc.perform(get("/inexistant"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));
    }

    @Test
    void connexionReussieRenvoieLeMedecinSansHash() throws Exception {
        connexion("dr.referent", "demo123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(REFERENT))
                .andExpect(jsonPath("$.nom").value("Ben Salah"))
                .andExpect(jsonPath("$.prenom").value("Amira"))
                .andExpect(jsonPath("$.role").value("REFERENT"))
                .andExpect(jsonPath("$.motDePasseHash").doesNotExist())
                .andExpect(content().string(not(containsString("$2a$"))));
        connexion("dr.garde", "demo123").andExpect(jsonPath("$.role").value("GARDE"));
    }

    @Test
    void motDePasseFauxDonne401AvecUnMessageGenerique() throws Exception {
        connexion("dr.referent", "mauvais")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("NON_AUTHENTIFIE"))
                .andExpect(jsonPath("$.message").value(MESSAGE_CONNEXION))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.correlationId").value("test-connexion"))
                .andExpect(jsonPath("$.horodatage").exists());
    }

    @Test
    void loginInconnuDonneExactementLeMemeMessage() throws Exception {
        connexion("dr.inconnu", "demo123")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("NON_AUTHENTIFIE"))
                .andExpect(jsonPath("$.message").value(MESSAGE_CONNEXION));
    }

    @Test
    void connexionSansMotDePasseDonne400() throws Exception {
        mvc.perform(post("/medecins/connexion").contentType(MediaType.APPLICATION_JSON).content("{\"login\":\"dr.referent\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DONNEES_INVALIDES"));
    }

    // --- Droits (phase 2 section 10, point 3) ---

    @Test
    void patientDUnAutreMedecinDonne403() throws Exception {
        mvc.perform(get("/patients/{id}", patientDeLAutre).header("X-Medecin-Id", REFERENT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCES_REFUSE"))
                .andExpect(jsonPath("$.message").value("Ce patient n'est pas suivi par ce médecin."));
        mvc.perform(get("/patients/{id}/fiche-medicale", patientDeLAutre).header("X-Medecin-Id", REFERENT))
                .andExpect(status().isForbidden());
        mvc.perform(get("/patients").param("medecinId", autreReferent.toString()).header("X-Medecin-Id", REFERENT))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
    }

    // --- GAT-07 : le médecin de garde ---

    private void transmettre(Object patientId) {
        org.mockito.Mockito.when(alertes.alerteTransmise(UUID.fromString(patientId.toString()))).thenReturn(true);
    }

    @Test
    void medecinDeGardeLitLePatientDUneAlerteTransmise() throws Exception {
        transmettre(patientDeLAutre);
        for (String chemin : new String[] {"/patients/{id}", "/patients/{id}/fiche-medicale",
                "/patients/{id}/fiche-medicale/historique"}) {
            mvc.perform(get(chemin, patientDeLAutre).header("X-Medecin-Id", GARDE)).andExpect(status().isOk());
        }
    }

    @Test
    void medecinDeGardeRefuseSansAlerteTransmise() throws Exception {
        for (String chemin : new String[] {"/patients/{id}", "/patients/{id}/fiche-medicale",
                "/patients/{id}/fiche-medicale/historique"}) {
            mvc.perform(get(chemin, patientDeLAutre).header("X-Medecin-Id", GARDE))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
        }
    }

    @Test
    void medecinDeGardeNeListePasLesPatientsDUnAutre() throws Exception {
        mvc.perform(get("/patients").param("medecinId", autreReferent.toString()).header("X-Medecin-Id", GARDE))
                .andExpect(status().isForbidden());
    }

    @Test
    void alertesInjoignableDonne503ALaGarde() throws Exception {
        org.mockito.Mockito.when(alertes.alerteTransmise(patientDeLAutre)).thenThrow(
                new tn.enicarthage.hopital.patients.domaine.ErreurMetier("SERVICE_INDISPONIBLE", "Alertes ne répond pas."));
        mvc.perform(get("/patients/{id}", patientDeLAutre).header("X-Medecin-Id", GARDE))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("SERVICE_INDISPONIBLE"));
        // Le référent n'a pas besoin d'Alertes.
        mvc.perform(get("/patients/{id}", patientDeLAutre).header("X-Medecin-Id", autreReferent))
                .andExpect(status().isOk());
    }

    @Test
    void sansEnTeteMedecinDonne401() throws Exception {
        mvc.perform(get("/patients/{id}", PATIENT_CAPT_001))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("NON_AUTHENTIFIE"));
        mvc.perform(get("/patients").header("X-Medecin-Id", "pas-un-uuid"))
                .andExpect(status().isUnauthorized());
    }

    // --- PAT-02, PAT-13 ---

    @Test
    void ficheDuPatientAvecTraitementsAntecedentsEtAllergies() throws Exception {
        mvc.perform(get("/patients/{id}", PATIENT_CAPT_003).header("X-Medecin-Id", REFERENT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capteurId").value("CAPT-003"))
                .andExpect(jsonPath("$.adresse").value("8 impasse des Oliviers, 2035 Charguia"))
                .andExpect(jsonPath("$.ficheMedicale.allergies").value("Pénicilline"))
                .andExpect(jsonPath("$.ficheMedicale.antecedents").value("BPCO ; insuffisance cardiaque"))
                .andExpect(jsonPath("$.ficheMedicale.traitements.length()").value(2))
                .andExpect(jsonPath("$.ficheMedicale.traitements[0].medicament").value("Salbutamol"));
        mvc.perform(get("/patients/{id}/fiche-medicale", PATIENT_CAPT_003).header("X-Medecin-Id", REFERENT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.traitements.length()").value(2));
    }

    @Test
    void patientInexistantDonne404() throws Exception {
        mvc.perform(get("/patients/{id}", UUID.randomUUID()).header("X-Medecin-Id", REFERENT))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PATIENT_INTROUVABLE"));
    }

    // --- PAT-03 ---

    @Test
    void listeDuMedecinAvecRechercheEtPagination() throws Exception {
        mvc.perform(get("/patients").header("X-Medecin-Id", REFERENT).param("taille", "2").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(10))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.elements.length()").value(2))
                .andExpect(jsonPath("$.elements[0].nom").value("Chaabane")); // Ayari, Bouazizi | Chaabane, Dridi | ...
        mvc.perform(get("/patients").header("X-Medecin-Id", REFERENT).param("q", "fAtM"))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.elements[0].capteurId").value("CAPT-002"));
        mvc.perform(get("/patients").header("X-Medecin-Id", REFERENT).param("q", "%"))
                .andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/patients").header("X-Medecin-Id", REFERENT).param("taille", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DONNEES_INVALIDES"));
    }

    // --- PAT-01 ---

    @Test
    void creationPuisCapteurDejaUtiliseDonne409() throws Exception {
        String capteur = "CAPT-T-" + UUID.randomUUID().toString().substring(0, 8);
        String corps = """
                {"nom":"Nouri","prenom":"Rim","dateNaissance":"1952-08-19","telephone":"+21650001234",
                 "adresse":"9 rue des Palmiers, Sousse","capteurId":"%s"}""".formatted(capteur);

        // Créé par l'autre référent, pour ne pas changer la liste des patients de démonstration.
        String medecin = autreReferent.toString();
        mvc.perform(post("/patients").header("X-Medecin-Id", medecin).contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/patients/")))
                .andExpect(jsonPath("$.medecinId").value(medecin))
                .andExpect(jsonPath("$.actif").value(true))
                .andExpect(jsonPath("$.ficheMedicale.traitements").isEmpty());

        mvc.perform(post("/patients").header("X-Medecin-Id", medecin).contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CAPTEUR_DEJA_UTILISE"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM patient WHERE capteur_id = ?", Integer.class, capteur))
                .isEqualTo(1);
    }

    @Test
    void creationAvecChampsInvalidesDonne400AvecLesDetails() throws Exception {
        mvc.perform(post("/patients").header("X-Medecin-Id", REFERENT).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"\",\"prenom\":\"Rim\",\"dateNaissance\":\"2999-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DONNEES_INVALIDES"))
                .andExpect(jsonPath("$.details.length()").value(5));
    }

    // --- PAT-07, PAT-10, PAT-12 : appels de l'orchestrateur ---

    @Test
    void referentDUnCapteur() throws Exception {
        mvc.perform(get("/patients/par-capteur/CAPT-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patientId").value(PATIENT_CAPT_001))
                .andExpect(jsonPath("$.medecinId").value(REFERENT))
                .andExpect(jsonPath("$.telephoneMedecin").value("+21620000101"))
                .andExpect(jsonPath("$.nomPatient").value("Gharbi"))
                .andExpect(jsonPath("$.prenomPatient").value("Mohamed"))
                .andExpect(jsonPath("$.adresse").value("12 rue des Jasmins, 2080 Ariana"));
        mvc.perform(get("/patients/par-capteur/CAPT-999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PATIENT_INTROUVABLE"));
    }

    @Test
    void capteurDUnPatientDesactiveDonne404() throws Exception {
        jdbc.update("UPDATE patient SET actif = FALSE WHERE id = ?", patientDeLAutre);
        mvc.perform(get("/patients/par-capteur/{c}", "CAPT-" + patientDeLAutre)).andExpect(status().isNotFound());
    }

    @Test
    void medecinDeGarde() throws Exception {
        mvc.perform(get("/interne/medecins/garde").header("X-Correlation-Id", "orc-1"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", "orc-1"))
                .andExpect(jsonPath("$.id").value(GARDE))
                .andExpect(jsonPath("$.telephone").value("+21620000102"));
    }

    @Test
    void santeRepond() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    private ResultActions connexion(String login, String motDePasse) throws Exception {
        return mvc.perform(post("/medecins/connexion").header("X-Correlation-Id", "test-connexion")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"login\":\"%s\",\"motDePasse\":\"%s\"}".formatted(login, motDePasse)));
    }

    private static org.springframework.test.web.servlet.result.ContentResultMatchers content() {
        return org.springframework.test.web.servlet.result.MockMvcResultMatchers.content();
    }
}
