package tn.enicarthage.hopital.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import tn.enicarthage.hopital.gateway.config.Jetons;

/** Chemins internes bloqués et règles de nouvel essai à la connexion, avec un faux service Patients. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayTest {

    private static final String MEDECIN = "11111111-1111-4111-8111-111111111111";
    private static final HttpServer PATIENTS = demarrerPatients();
    private static final AtomicInteger APPELS_CONNEXION = new AtomicInteger();
    private static final List<String> RECUS = new CopyOnWriteArrayList<>();
    private static volatile int statutConnexion;
    private static volatile String corpsConnexion;

    @Autowired
    private WebTestClient client;

    @Autowired
    private Jetons jetons;

    @org.springframework.boot.test.web.server.LocalServerPort
    private int port;

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry registre) {
        String url = "http://127.0.0.1:" + PATIENTS.getAddress().getPort();
        registre.add("PATIENTS_URL", () -> url);
        registre.add("app.patients-url", () -> url);
        registre.add("app.jwt.secret", () -> "une-cle-de-test-de-plus-de-32-caracteres-abc");
    }

    @BeforeEach
    void raz() {
        APPELS_CONNEXION.set(0);
        RECUS.clear();
    }

    @AfterAll
    static void arreter() {
        PATIENTS.stop(0);
    }

    // --- Correctif 2 : chemins réservés à l'orchestrateur ---

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/patients/par-capteur/CAPT-001",
            "/api/patients/par%2Dcapteur/CAPT-001",
            "/api/patients//par-capteur/CAPT-001",
            "/api/patients/PAR-CAPTEUR/CAPT-001",
            "/api/patients/par-capteur;x=1/CAPT-001",
            "/api/interne/medecins/garde",
            "/api/patients/interne/x",
            "/api/a/b/interne"})
    void cheminsInternesDonnent404MemeAvecUnJeton(String chemin) {
        client.get().uri(URI.create("http://localhost:" + port + chemin)).header("Authorization", "Bearer " + jeton())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.code").isEqualTo("RESSOURCE_INTROUVABLE");
        assertThat(RECUS).isEmpty();
    }

    @Test
    void lesAutresCheminsPatientsPassentAvecXMedecinId() {
        client.get().uri("/api/patients/a0000000-0000-4000-8000-000000000001")
                .header("Authorization", "Bearer " + jeton())
                .header("X-Medecin-Id", "33333333-3333-4333-8333-333333333333") // écrasé par la Gateway
                .exchange()
                .expectStatus().isOk();
        assertThat(RECUS).singleElement().asString().startsWith("GET /patients/a0000000-0000-4000-8000-000000000001 medecin=" + MEDECIN);
    }

    /** PAT-04 à PAT-06, PAT-14 : écritures routées vers Patients ; X-Medecin-Role du client écrasé par celui du jeton. */
    @Test
    void ecrituresPatientsRouteesAvecLeRoleDuJeton() {
        String id = "a0000000-0000-4000-8000-000000000001";
        client.put().uri("/api/patients/" + id + "/fiche-medicale").header("Authorization", "Bearer " + jeton())
                .header("X-Medecin-Role", "GARDE").header("Content-Type", "application/json")
                .bodyValue("{\"aucunChangement\":true}").exchange().expectStatus().isOk();
        client.put().uri("/api/patients/" + id + "/medecin").header("Authorization", "Bearer " + jeton())
                .header("Content-Type", "application/json").bodyValue("{}").exchange().expectStatus().isOk();
        client.delete().uri("/api/patients/" + id).header("Authorization", "Bearer " + jeton())
                .exchange().expectStatus().isOk();
        client.get().uri("/api/patients/" + id + "/fiche-medicale/historique").header("Authorization", "Bearer " + jeton())
                .exchange().expectStatus().isOk();
        assertThat(RECUS).containsExactly(
                "PUT /patients/" + id + "/fiche-medicale medecin=" + MEDECIN + " role=REFERENT",
                "PUT /patients/" + id + "/medecin medecin=" + MEDECIN + " role=REFERENT",
                "DELETE /patients/" + id + " medecin=" + MEDECIN + " role=REFERENT",
                "GET /patients/" + id + "/fiche-medicale/historique medecin=" + MEDECIN + " role=REFERENT");
    }

    // --- Correctif 4 : connexion ---

    @Test
    void reponse400DePatientsRenvoyee400SansNouvelEssai() {
        repondre(400, """
                {"code":"DONNEES_INVALIDES","message":"Champ manquant ou valeur impossible.",
                 "details":["motDePasse must not be blank"],"correlationId":"x","horodatage":"2026-12-05T10:00:00Z"}""");
        connexion("{\"login\":\"dr.referent\"}")
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("DONNEES_INVALIDES")
                .jsonPath("$.message").isEqualTo("Champ manquant ou valeur impossible.")
                .jsonPath("$.details[0]").isEqualTo("motDePasse must not be blank")
                .jsonPath("$.correlationId").isEqualTo("test-connexion");
        assertThat(APPELS_CONNEXION).hasValue(1);
    }

    @Test
    void reponse401SansNouvelEssai() {
        repondre(401, "{\"code\":\"NON_AUTHENTIFIE\",\"message\":\"Login ou mot de passe incorrect.\"}");
        connexion("{\"login\":\"dr.referent\",\"motDePasse\":\"faux\"}")
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.code").isEqualTo("NON_AUTHENTIFIE");
        assertThat(APPELS_CONNEXION).hasValue(1);
    }

    @Test
    void reponse5xxReessayeeUneFoisPuis503() {
        repondre(500, "{}");
        connexion("{\"login\":\"dr.referent\",\"motDePasse\":\"demo123\"}")
                .expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.code").isEqualTo("SERVICE_INDISPONIBLE");
        assertThat(APPELS_CONNEXION).hasValue(2);
    }

    @Test
    void connexionReussieDelivreUnJeton() {
        repondre(200, "{\"id\":\"" + MEDECIN + "\",\"nom\":\"Ben Salah\",\"prenom\":\"Amira\",\"role\":\"REFERENT\"}");
        connexion("{\"login\":\"dr.referent\",\"motDePasse\":\"demo123\"}")
                .expectStatus().isOk()
                .expectBody().jsonPath("$.token").isNotEmpty().jsonPath("$.medecin.role").isEqualTo("REFERENT");
        assertThat(APPELS_CONNEXION).hasValue(1);
    }

    private WebTestClient.ResponseSpec connexion(String corps) {
        return client.post().uri("/api/connexion").header("X-Correlation-Id", "test-connexion")
                .contentType(MediaType.APPLICATION_JSON).bodyValue(corps).exchange();
    }

    private String jeton() {
        return jetons.creer(MEDECIN, "Ben Salah", "REFERENT");
    }

    private static void repondre(int statut, String corps) {
        statutConnexion = statut;
        corpsConnexion = corps;
    }

    private static HttpServer demarrerPatients() {
        try {
            HttpServer serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            serveur.createContext("/", echange -> {
                String chemin = echange.getRequestURI().getRawPath();
                int statut = 200;
                String corps = "{}";
                if (chemin.equals("/medecins/connexion")) {
                    APPELS_CONNEXION.incrementAndGet();
                    statut = statutConnexion;
                    corps = corpsConnexion;
                } else {
                    RECUS.add(echange.getRequestMethod() + " " + chemin + " medecin=" + echange.getRequestHeaders().getFirst("X-Medecin-Id")
                            + " role=" + echange.getRequestHeaders().getFirst("X-Medecin-Role"));
                }
                byte[] octets = corps.getBytes(StandardCharsets.UTF_8);
                echange.getResponseHeaders().add("Content-Type", "application/json");
                echange.sendResponseHeaders(statut, octets.length);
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
