package tn.enicarthage.hopital.alertes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureHttpGraphQlTester;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.graphql.test.tester.HttpGraphQlTester;

/**
 * Règles de la phase 2 sections 3, 4, 7 et 14 : anti-doublon (ALE-03), verrou d'escalade (NFR-13),
 * pause après un appel, requalification, compte rendu et clôture. Appels de l'orchestrateur (sans X-Medecin-Id).
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureHttpGraphQlTester
class MutationsAlerteTest extends AvecPostgres {

    private static final String CHAMPS = "{ id niveau statut palier palierLe pauseJusqua clotureeLe "
            + "compteRendu { aucunChangement resume medecinId } }";

    @Autowired
    private HttpGraphQlTester graphql;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    private final UUID medecin = UUID.randomUUID();
    private final UUID patient = UUID.randomUUID();

    // --- Phase 2 section 14 : anti-doublon des alertes (ALE-03) ---

    @Test
    void creerAlerteRenvoieNullSiUneAlerteOuverteDeNiveauEgalOuSuperieurExiste() {
        String critique = evaluation("CRITIQUE");
        assertThat(creerAlerte(critique)).isNotNull();

        assertThat(creerAlerte(critique)).as("même évaluation").isNull();
        assertThat(creerAlerte(evaluation("CRITIQUE"))).as("même niveau").isNull();
        assertThat(creerAlerte(evaluation("URGENT"))).as("niveau inférieur").isNull();
        assertThat(ouvertes()).hasSize(1);
    }

    @Test
    void uneAlerteDeNiveauSuperieurEstCreeeMalgreUneAlerteOuverte() {
        assertThat(creerAlerte(evaluation("URGENT"))).isNotNull();
        assertThat(creerAlerte(evaluation("CRITIQUE"))).isNotNull();
        assertThat(ouvertes()).hasSize(2);
    }

    @Test
    void apresUneDecisionPasDeNouvelleAlerteDeNiveauEgalOuInferieur() {
        String id = alerte("CRITIQUE");
        decider(id);

        assertThat(creerAlerte(evaluation("CRITIQUE"))).as("même niveau, alerte décidée").isNull();
        assertThat(creerAlerte(evaluation("URGENT"))).as("niveau inférieur").isNull();
        executer("mutation($id: ID!) { enregistrerCompteRendu(id: $id, entree: {aucunChangement: true}) { statut } }",
                Map.of("id", id)).errors().verify();
        assertThat(creerAlerte(evaluation("CRITIQUE"))).as("alerte clôturée").isNull();
        assertThat(ouvertes()).isEmpty();
    }

    @Test
    void apresUneDecisionUnNiveauSuperieurAlerteAussitot() {
        decider(alerte("URGENT"));
        assertThat(creerAlerte(evaluation("CRITIQUE"))).isNotNull();
    }

    @Test
    void passeLeDelaiDeSilenceUnPatientToujoursCritiqueAlerteDeNouveau() {
        String id = alerte("CRITIQUE");
        decider(id);
        jdbc.update("UPDATE alerte SET decision_le = decision_le - INTERVAL '14 minutes' WHERE id = ?", UUID.fromString(id));
        assertThat(creerAlerte(evaluation("CRITIQUE"))).as("14 minutes").isNull();
        jdbc.update("UPDATE alerte SET decision_le = decision_le - INTERVAL '2 minutes' WHERE id = ?", UUID.fromString(id));
        assertThat(creerAlerte(evaluation("CRITIQUE"))).as("16 minutes").isNotNull();
    }

    /** TRI-08 : pas deux recommandations identiques en attente pour un même patient. */
    @Test
    void uneRecommandationEnAttenteEstActualiseeAuLieuDEtreDoublee() {
        String premiere = recommander(evaluation("URGENT"), 24);
        assertThat(recommander(evaluation("URGENT"), 24)).isEqualTo(premiere);
        assertThat(recommander(evaluation("A_SURVEILLER"), 168)).isNotEqualTo(premiere);
    }

    private String recommander(String evaluationId, int delai) {
        return executer("mutation($e: RecommandationEntree!) { enregistrerRecommandation(entree: $e) { id } }",
                Map.of("e", Map.of("patientId", patient.toString(), "medecinId", medecin.toString(),
                        "evaluationId", evaluationId, "delaiMaxHeures", delai, "forme", "URGENCES", "motif", "Suivi")))
                .path("enregistrerRecommandation.id").entity(String.class).get();
    }

    // --- Phase 2 section 14 : verrou d'escalade (NFR-13) ---

    @Test
    void secondEscaladerAlerteAuMemePalierDonnePalierDejaAtteint() {
        String id = alerte("CRITIQUE");
        executer("mutation($id: ID!) { escaladerAlerte(id: $id, palier: 1) { palier } }", Map.of("id", id))
                .path("escaladerAlerte.palier").entity(Integer.class).isEqualTo(1);

        erreur("mutation($id: ID!) { escaladerAlerte(id: $id, palier: 1) { palier } }", Map.of("id", id),
                "PALIER_DEJA_ATTEINT");
        erreur("mutation($id: ID!) { escaladerAlerte(id: $id, palier: 0) { palier } }", Map.of("id", id),
                "PALIER_DEJA_ATTEINT");
        executer("mutation($id: ID!) { escaladerAlerte(id: $id, palier: 2) { palier } }", Map.of("id", id))
                .path("escaladerAlerte.palier").entity(Integer.class).isEqualTo(2);
    }

    // --- suspendreEscalade ---

    @Test
    void suspendreEscaladeFixeUnePauseDeCinqMinutesEtJournaliseAppelLance() {
        String id = alerte("CRITIQUE");
        OffsetDateTime pause = executer("mutation($id: ID!) { suspendreEscalade(id: $id) " + CHAMPS + " }",
                Map.of("id", id)).path("suspendreEscalade.pauseJusqua").entity(OffsetDateTime.class).get();

        assertThat(pause).isCloseTo(OffsetDateTime.now().plusMinutes(5), within(30, ChronoUnit.SECONDS));
        assertThat(journal(id)).containsExactly("APPEL_LANCE");

        decider(id);
        erreur("mutation($id: ID!) { suspendreEscalade(id: $id) { id } }", Map.of("id", id), "DONNEES_INVALIDES");
    }

    // --- requalifierAlerte ---

    @Test
    void requalifierAlerteFaitPasserUrgentEnCritiqueAuPalierZero() {
        String id = alerte("URGENT");
        executer("mutation($id: ID!) { escaladerAlerte(id: $id, palier: 3) { palier } }", Map.of("id", id));

        var requalifiee = executer("mutation($id: ID!) { requalifierAlerte(id: $id) " + CHAMPS + " }", Map.of("id", id));
        requalifiee.path("requalifierAlerte.niveau").entity(String.class).isEqualTo("CRITIQUE");
        requalifiee.path("requalifierAlerte.palier").entity(Integer.class).isEqualTo(0);
        requalifiee.path("requalifierAlerte.palierLe").valueIsNull();

        // La chaîne Critique repart : le palier 1 est de nouveau exécutable.
        executer("mutation($id: ID!) { escaladerAlerte(id: $id, palier: 1) { palier } }", Map.of("id", id))
                .path("escaladerAlerte.palier").entity(Integer.class).isEqualTo(1);
        erreur("mutation($id: ID!) { requalifierAlerte(id: $id) { id } }", Map.of("id", id), "DONNEES_INVALIDES");
    }

    // --- enregistrerCompteRendu et cloturerAlerte ---

    @Test
    void cloturerSansCompteRenduDonneCompteRenduRequis() {
        String id = alerte("CRITIQUE");
        decider(id);
        erreur("mutation($id: ID!) { cloturerAlerte(id: $id) { id } }", Map.of("id", id), "COMPTE_RENDU_REQUIS");
        executer("query($m: ID!) { alertes(medecinId: $m) { statut } }", Map.of("m", medecin))
                .path("alertes[0].statut").entity(String.class).isEqualTo("DECIDEE");
    }

    @Test
    void compteRenduAucunChangementClotureLAlerte() {
        String id = alerte("CRITIQUE");
        decider(id);

        var cloturee = executer("mutation($id: ID!) { enregistrerCompteRendu(id: $id, entree: {aucunChangement: true}) "
                + CHAMPS + " }", Map.of("id", id));
        cloturee.path("enregistrerCompteRendu.statut").entity(String.class).isEqualTo("CLOTUREE");
        cloturee.path("enregistrerCompteRendu.clotureeLe").hasValue();
        cloturee.path("enregistrerCompteRendu.compteRendu.aucunChangement").entity(Boolean.class).isEqualTo(true);
        cloturee.path("enregistrerCompteRendu.compteRendu.medecinId").entity(String.class).isEqualTo(medecin.toString());
        assertThat(journal(id)).containsExactly("DECISION", "COMPTE_RENDU", "CLOTURE");

        // Un seul compte rendu par alerte ; l'alerte clôturée ne se clôture pas deux fois.
        erreur("mutation($id: ID!) { enregistrerCompteRendu(id: $id, entree: {aucunChangement: true}) { id } }",
                Map.of("id", id), "DONNEES_INVALIDES");
        erreur("mutation($id: ID!) { cloturerAlerte(id: $id) { id } }", Map.of("id", id), "DONNEES_INVALIDES");
    }

    @Test
    void compteRenduAvecResumeEtRefusSansContenuOuAvantDecision() {
        String id = alerte("URGENT");
        erreur("mutation($id: ID!) { enregistrerCompteRendu(id: $id, entree: {aucunChangement: true}) { id } }",
                Map.of("id", id), "DONNEES_INVALIDES"); // pas encore décidée
        decider(id);
        erreur("mutation($id: ID!) { enregistrerCompteRendu(id: $id, entree: {aucunChangement: false, resume: \"  \"}) { id } }",
                Map.of("id", id), "DONNEES_INVALIDES");

        executer("mutation($id: ID!) { enregistrerCompteRendu(id: $id, entree: {aucunChangement: false, "
                + "resume: \"Furosémide passé à 60 mg\"}) " + CHAMPS + " }", Map.of("id", id))
                .path("enregistrerCompteRendu.compteRendu.resume").entity(String.class).isEqualTo("Furosémide passé à 60 mg");
    }

    // --- Utilitaires ---

    private String evaluation(String niveau) {
        return executer("""
                mutation($p: ID!, $m: ID!, $n: Niveau!) { enregistrerEvaluation(entree: {patientId: $p, medecinId: $m,
                  horodatage: "2026-12-05T10:00:00Z", details: [], scoreTotal: 7, niveau: $n, aggravation: false,
                  explication: "test"}) { id } }""", Map.of("p", patient, "m", medecin, "n", niveau))
                .path("enregistrerEvaluation.id").entity(String.class).get();
    }

    /** Identifiant de l'alerte créée, ou null si creerAlerte a renvoyé null (sans erreur). */
    private String creerAlerte(String evaluationId) {
        GraphQlTester.Response reponse = executer("mutation($e: ID!) { creerAlerte(evaluationId: $e) { id } }",
                Map.of("e", evaluationId));
        reponse.errors().verify();
        try {
            reponse.path("creerAlerte").valueIsNull();
            return null;
        } catch (AssertionError pasNull) {
            return reponse.path("creerAlerte.id").entity(String.class).get();
        }
    }

    private String alerte(String niveau) {
        String id = executer("mutation($e: ID!) { creerAlerte(evaluationId: $e) { id } }",
                Map.of("e", evaluation(niveau))).path("creerAlerte.id").entity(String.class).get();
        assertThat(id).isNotNull();
        return id;
    }

    private void decider(String id) {
        executer("mutation($id: ID!) { deciderAlerte(id: $id, decision: FAUSSE_ALERTE) { statut } }", Map.of("id", id))
                .path("deciderAlerte.statut").entity(String.class).isEqualTo("DECIDEE");
    }

    private List<String> ouvertes() {
        return executer("query($m: ID!) { alertes(medecinId: $m, statut: OUVERTE) { id } }", Map.of("m", medecin))
                .path("alertes[*].id").entityList(String.class).get();
    }

    private List<String> journal(String id) {
        return executer("query($a: ID!) { notifications(alerteId: $a) { type } }", Map.of("a", id))
                .path("notifications[*].type").entityList(String.class).get();
    }

    private GraphQlTester.Response executer(String document, Map<String, Object> variables) {
        GraphQlTester.Request<?> requete = graphql.document(document);
        variables.forEach(requete::variable);
        return requete.execute();
    }

    private void erreur(String document, Map<String, Object> variables, String code) {
        GraphQlTester.Request<?> requete = graphql.document(document);
        variables.forEach(requete::variable);
        requete.execute().errors().satisfy(erreurs -> assertThat(erreurs).singleElement()
                .satisfies(e -> assertThat(e.getExtensions()).containsEntry("code", code)));
    }
}
