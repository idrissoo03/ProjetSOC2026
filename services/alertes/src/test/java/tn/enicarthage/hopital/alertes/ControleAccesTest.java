package tn.enicarthage.hopital.alertes;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureHttpGraphQlTester;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.graphql.test.tester.HttpGraphQlTester;

/** ALE-11 : contrôle d'accès par X-Medecin-Id et X-Medecin-Role, sur PostgreSQL réel. */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureHttpGraphQlTester
class ControleAccesTest extends AvecPostgres {

    @Autowired
    private HttpGraphQlTester orchestrateur; // sans X-Medecin-Id : réseau interne

    private final UUID referent = UUID.randomUUID();
    private final UUID autreReferent = UUID.randomUUID();
    private final UUID garde = UUID.randomUUID();
    private final UUID patient = UUID.randomUUID();
    private String alerteId;

    @BeforeEach
    void alerteCritiqueDuReferent() {
        String evaluationId = orchestrateur.document("""
                        mutation($p: ID!, $m: ID!) { enregistrerEvaluation(entree: {patientId: $p, medecinId: $m,
                          horodatage: "2026-12-05T10:00:00Z", details: [{constante: "saturation", valeur: 88, points: 3}],
                          scoreTotal: 9, niveau: CRITIQUE, aggravation: false, explication: "Saturation 88 %"}) { id } }""")
                .variable("p", patient).variable("m", referent)
                .execute().path("enregistrerEvaluation.id").entity(String.class).get();
        alerteId = orchestrateur.document("mutation($e: ID!) { creerAlerte(evaluationId: $e) { id } }")
                .variable("e", evaluationId).execute().path("creerAlerte.id").entity(String.class).get();
    }

    @Test
    void leReferentVoitSesAlertesEtSesPatients() {
        List<String> ids = medecin(referent, "REFERENT")
                .document("query($m: ID!) { alertes(medecinId: $m) { id } }").variable("m", referent)
                .execute().path("alertes[*].id").entityList(String.class).get();
        assertThat(ids).contains(alerteId);
        medecin(referent, "REFERENT").document("query($p: ID!) { evaluations(patientId: $p) { id } }")
                .variable("p", patient).execute().path("evaluations").entityList(Object.class).hasSize(1);
    }

    @Test
    void unAutreReferentEstRefusePartout() {
        GraphQlTester autre = medecin(autreReferent, "REFERENT");
        refuse(autre.document("query($m: ID!) { alertes(medecinId: $m) { id } }").variable("m", referent));
        refuse(autre.document("query($m: ID!) { patientsParPriorite(medecinId: $m) { patientId } }").variable("m", referent));
        refuse(autre.document("query($m: ID!) { recommandationsEnAttente(medecinId: $m) { id } }").variable("m", referent));
        refuse(autre.document("query($p: ID!) { evaluations(patientId: $p) { id } }").variable("p", patient));
        refuse(autre.document("query($p: ID!) { patient(patientId: $p) { patientId } }").variable("p", patient));
        refuse(autre.document("query($a: ID!) { alerte(id: $a) { id } }").variable("a", alerteId));
        refuse(autre.document("query($a: ID!) { notifications(alerteId: $a) { type } }").variable("a", alerteId));
        refuse(autre.document("mutation($a: ID!) { deciderAlerte(id: $a, decision: FAUSSE_ALERTE) { id } }")
                .variable("a", alerteId));
        // L'alerte n'a pas été décidée par le refus.
        orchestrateur.document("query($m: ID!) { alertes(medecinId: $m, statut: OUVERTE) { id } }").variable("m", referent)
                .execute().path("alertes[*].id").entityList(String.class).contains(alerteId);
    }

    @Test
    void laGardeNeVoitQueLesAlertesTransmises() {
        GraphQlTester medecinDeGarde = medecin(garde, "GARDE");
        String lister = "query($m: ID!) { alertes(medecinId: $m) { id transmiseGardeLe } }";

        assertThat(medecinDeGarde.document(lister).variable("m", garde).execute()
                .path("alertes[*].id").entityList(String.class).get()).doesNotContain(alerteId);
        refuse(medecinDeGarde.document("query($a: ID!) { notifications(alerteId: $a) { type } }").variable("a", alerteId));
        refuse(medecinDeGarde.document("query($p: ID!) { evaluations(patientId: $p) { id } }").variable("p", patient));

        // Palier 1 d'une alerte critique : transmise au médecin de garde.
        orchestrateur.document("mutation($a: ID!) { escaladerAlerte(id: $a, palier: 1) { transmiseGardeLe } }")
                .variable("a", alerteId).execute().path("escaladerAlerte.transmiseGardeLe").hasValue();

        assertThat(medecinDeGarde.document(lister).variable("m", garde).execute()
                .path("alertes[*].id").entityList(String.class).get()).contains(alerteId);
        medecinDeGarde.document("query($a: ID!) { notifications(alerteId: $a) { type } }").variable("a", alerteId)
                .execute().path("notifications").entityList(Object.class).hasSize(0);
        // I1 : la décision passe par l'orchestrateur (sans X-Medecin-Id), jamais directement.
        refuse(medecinDeGarde.document("mutation($a: ID!) { deciderAlerte(id: $a, decision: AMBULANCE_DEMANDEE) { statut } }")
                .variable("a", alerteId));
        orchestrateur.document("mutation($a: ID!) { deciderAlerte(id: $a, decision: AMBULANCE_DEMANDEE) { statut } }")
                .variable("a", alerteId).execute().path("deciderAlerte.statut").entity(String.class).isEqualTo("DECIDEE");
    }

    @Test
    void lesMutationsInternesSontRefuseesAuNavigateur() {
        GraphQlTester navigateur = medecin(referent, "REFERENT");
        refuse(navigateur.document("mutation($a: ID!) { requalifierAlerte(id: $a) { id } }").variable("a", alerteId));
        refuse(navigateur.document("mutation($a: ID!) { escaladerAlerte(id: $a, palier: 1) { id } }").variable("a", alerteId));
        refuse(navigateur.document("mutation($a: ID!) { suspendreEscalade(id: $a) { id } }").variable("a", alerteId));
        refuse(navigateur.document("mutation($a: ID!) { cloturerAlerte(id: $a) { id } }").variable("a", alerteId));
        refuse(navigateur.document("mutation($a: ID!) { deciderAlerte(id: $a, decision: FAUSSE_ALERTE) { id } }")
                .variable("a", alerteId));
        refuse(navigateur.document("""
                mutation($a: ID!) { enregistrerNotification(entree: {alerteId: $a, destinataire: MEDECIN,
                  telephone: "+21620000001", type: RELANCE_MEDECIN, contenu: "x", statut: ENVOYE}) { id } }""")
                .variable("a", alerteId));
        // L'alerte est restée intacte.
        orchestrateur.document("query($a: ID!) { alerte(id: $a) { statut palier pauseJusqua } }").variable("a", alerteId)
                .execute().path("alerte.statut").entity(String.class).isEqualTo("OUVERTE")
                .path("alerte.palier").entity(Integer.class).isEqualTo(0)
                .path("alerte.pauseJusqua").valueIsNull();
    }

    @Test
    void enTeteInvalideDonneNonAuthentifie() {
        orchestrateur.mutate().header("X-Medecin-Id", "pas-un-uuid").build()
                .document("query($m: ID!) { alertes(medecinId: $m) { id } }").variable("m", referent)
                .execute().errors().satisfy(erreurs -> assertThat(erreurs).singleElement()
                        .satisfies(e -> assertThat(e.getExtensions()).containsEntry("code", "NON_AUTHENTIFIE")));
    }

    @Test
    void uneAlerteOuUneRecommandationLueParSonIdentifiant() {
        medecin(referent, "REFERENT").document("query($a: ID!) { alerte(id: $a) { id patientId niveau } }")
                .variable("a", alerteId).execute()
                .path("alerte.patientId").entity(String.class).isEqualTo(patient.toString())
                .path("alerte.niveau").entity(String.class).isEqualTo("CRITIQUE");
        orchestrateur.document("query($a: ID!) { alerte(id: $a) { id } }").variable("a", UUID.randomUUID())
                .execute().path("alerte").valueIsNull();
        orchestrateur.document("query($r: ID!) { recommandation(id: $r) { id } }").variable("r", UUID.randomUUID())
                .execute().path("recommandation").valueIsNull();
    }

    private GraphQlTester medecin(UUID id, String role) {
        return orchestrateur.mutate().header("X-Medecin-Id", id.toString()).header("X-Medecin-Role", role).build();
    }

    private static void refuse(GraphQlTester.Request<?> requete) {
        requete.execute().errors().satisfy(erreurs -> assertThat(erreurs).singleElement().satisfies(e -> {
            assertThat(e.getExtensions()).containsEntry("code", "ACCES_REFUSE");
            assertThat(e.getErrorType()).isEqualTo(org.springframework.graphql.execution.ErrorType.FORBIDDEN);
        }));
    }
}
