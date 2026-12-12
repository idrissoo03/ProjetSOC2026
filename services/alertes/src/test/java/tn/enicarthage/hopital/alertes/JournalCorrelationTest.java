package tn.enicarthage.hopital.alertes;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureHttpGraphQlTester;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.graphql.test.tester.HttpGraphQlTester;

/** Phase 2 section 11 : X-Correlation-Id reçu dans chaque ligne de journal JSON, succès comme refus. */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureHttpGraphQlTester
@ExtendWith(OutputCaptureExtension.class)
class JournalCorrelationTest extends AvecPostgres {

    @Autowired
    private HttpGraphQlTester graphql;

    @Test
    void creationEtRefusJournalisesEnJsonAvecLIdentifiantRecu(CapturedOutput sortie) {
        UUID medecin = UUID.randomUUID();
        HttpGraphQlTester orchestrateur = graphql.mutate().header("X-Correlation-Id", "corr-alertes-7").build();
        String evaluation = orchestrateur.document("""
                        mutation($p: ID!, $m: ID!) { enregistrerEvaluation(entree: {patientId: $p, medecinId: $m,
                          horodatage: "2026-12-05T10:00:00Z", details: [], scoreTotal: 9, niveau: CRITIQUE,
                          aggravation: false, explication: "test"}) { id } }""")
                .variable("p", UUID.randomUUID()).variable("m", medecin)
                .execute().path("enregistrerEvaluation.id").entity(String.class).get();
        orchestrateur.document("mutation($e: ID!) { creerAlerte(evaluationId: $e) { id } }").variable("e", evaluation)
                .execute().path("creerAlerte.id").hasValue();

        graphql.mutate().header("X-Correlation-Id", "corr-refus-8")
                .header("X-Medecin-Id", UUID.randomUUID().toString()).header("X-Medecin-Role", "REFERENT").build()
                .document("query($m: ID!) { alertes(medecinId: $m) { id } }").variable("m", medecin)
                .execute().errors().satisfy(e -> assertThat(e).hasSize(1));

        assertThat(sortie.getOut().lines().filter(l -> l.contains("créée pour le patient")))
                .singleElement().satisfies(l -> assertThat(l)
                        .startsWith("{\"timestamp\":")
                        .contains("\"niveau\":\"INFO\"", "\"service\":\"alertes\"", "\"correlationId\":\"corr-alertes-7\""));
        assertThat(sortie.getOut().lines().filter(l -> l.contains("ACCES_REFUSE sur alertes")))
                .singleElement().satisfies(l -> assertThat(l).contains("\"correlationId\":\"corr-refus-8\""));
    }
}
