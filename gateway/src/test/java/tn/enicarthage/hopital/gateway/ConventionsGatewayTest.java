package tn.enicarthage.hopital.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import tn.enicarthage.hopital.gateway.config.Jetons;

/**
 * Phase 2 sections 11 et 13 : ALERTES_URL complète (…/graphql), X-Correlation-Id transmis et renvoyé,
 * journal JSON, et 503 SERVICE_INDISPONIBLE au format commun quand un service en aval est arrêté.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ExtendWith(OutputCaptureExtension.class)
class ConventionsGatewayTest {

    private static final String MEDECIN = "11111111-1111-4111-8111-111111111111";
    private static final HttpServer AVAL = demarrerAval();
    private static final int PORT_FERME = portLibre();
    /** « chemin correlationId » de chaque requête reçue par le faux service. */
    private static final List<String> RECUS = new CopyOnWriteArrayList<>();

    @Autowired
    private WebTestClient client;

    @Autowired
    private Jetons jetons;

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registre) {
        String aval = "http://127.0.0.1:" + AVAL.getAddress().getPort();
        registre.add("ALERTES_URL", () -> aval + "/graphql");
        registre.add("PATIENTS_URL", () -> aval);
        registre.add("ORCHESTRATEUR_URL", () -> "http://127.0.0.1:" + PORT_FERME);
        registre.add("app.jwt.secret", () -> "une-cle-de-test-de-plus-de-32-caracteres-abc");
    }

    @BeforeEach
    void raz() {
        RECUS.clear();
    }

    @AfterAll
    static void arreter() {
        AVAL.stop(0);
    }

    @Test
    void graphqlRouteVersLAdresseComplete_EtIdentifiantTransmisEtRenvoye() {
        client.post().uri("/api/graphql").header("Authorization", "Bearer " + jeton())
                .header("X-Correlation-Id", "corr-gql-1").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"query\":\"{ __typename }\"}").exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Correlation-Id", "corr-gql-1");
        assertThat(RECUS).containsExactly("/graphql corr-gql-1");
    }

    @Test
    void sansIdentifiantLaGatewayEnCreeUnEtLeTransmet() {
        String cree = client.get().uri("/api/patients").header("Authorization", "Bearer " + jeton()).exchange()
                .expectStatus().isOk()
                .returnResult(String.class).getResponseHeaders().getFirst("X-Correlation-Id");
        assertThat(cree).isNotBlank();
        assertThat(RECUS).containsExactly("/patients " + cree);
    }

    @Test
    void serviceArreteDonne503ServiceIndisponibleAuFormatCommun(CapturedOutput sortie) {
        client.get().uri("/api/alertes").header("Authorization", "Bearer " + jeton())
                .header("X-Correlation-Id", "corr-panne-2").exchange()
                .expectStatus().isEqualTo(503)
                .expectHeader().valueEquals("X-Correlation-Id", "corr-panne-2")
                .expectBody()
                .jsonPath("$.code").isEqualTo("SERVICE_INDISPONIBLE")
                .jsonPath("$.message").isNotEmpty()
                .jsonPath("$.correlationId").isEqualTo("corr-panne-2")
                .jsonPath("$.horodatage").isNotEmpty();

        assertThat(sortie.getOut().lines().filter(l -> l.contains("503 SERVICE_INDISPONIBLE"))).singleElement()
                .satisfies(l -> assertThat(l).startsWith("{\"timestamp\":")
                        .contains("\"service\":\"gateway\"", "\"correlationId\":\"corr-panne-2\""));
    }

    @Test
    void refusDuJetonJournaliseAvecLIdentifiant(CapturedOutput sortie) {
        client.get().uri("/api/patients").header("X-Correlation-Id", "corr-jeton-3").exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.correlationId").isEqualTo("corr-jeton-3");
        assertThat(sortie.getOut().lines().filter(l -> l.contains("Jeton absent"))).singleElement()
                .satisfies(l -> assertThat(l).contains("\"correlationId\":\"corr-jeton-3\""));
        assertThat(RECUS).isEmpty();
    }

    private String jeton() {
        return jetons.creer(MEDECIN, "Ben Salah", "REFERENT");
    }

    private static int portLibre() {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort(); // refermé : la connexion y sera refusée
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServer demarrerAval() {
        try {
            HttpServer serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            serveur.createContext("/", echange -> {
                RECUS.add(echange.getRequestURI().getRawPath() + " "
                        + echange.getRequestHeaders().getFirst("X-Correlation-Id"));
                byte[] octets = "{}".getBytes(StandardCharsets.UTF_8);
                echange.getResponseHeaders().add("Content-Type", "application/json");
                echange.sendResponseHeaders(200, octets.length);
                echange.getResponseBody().write(octets);
                echange.close();
            });
            serveur.start();
            return serveur;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
