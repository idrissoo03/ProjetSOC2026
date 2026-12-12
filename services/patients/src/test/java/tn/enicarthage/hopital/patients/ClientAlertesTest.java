package tn.enicarthage.hopital.patients;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tn.enicarthage.hopital.patients.client.ClientAlertes;
import tn.enicarthage.hopital.patients.domaine.ErreurMetier;

/** GAT-07 : lecture des alertes transmises auprès d'un faux service Alertes. */
class ClientAlertesTest {

    private final AtomicInteger appels = new AtomicInteger();
    private final AtomicReference<String> recu = new AtomicReference<>();
    private HttpServer serveur;

    /** Les « echecs » premiers appels répondent 503, les suivants la réponse donnée. */
    private ClientAlertes client(int echecs, String reponse) throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/graphql", echange -> {
            recu.set(new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            boolean echec = appels.incrementAndGet() <= echecs;
            byte[] corps = (echec ? "{}" : reponse).getBytes(StandardCharsets.UTF_8);
            echange.getResponseHeaders().add("Content-Type", "application/json");
            echange.sendResponseHeaders(echec ? 503 : 200, corps.length);
            echange.getResponseBody().write(corps);
            echange.close();
        });
        serveur.start();
        return new ClientAlertes("http://127.0.0.1:" + serveur.getAddress().getPort() + "/graphql");
    }

    @AfterEach
    void arreter() {
        serveur.stop(0);
    }

    @Test
    void vraiSiUneAlerteDuPatientAEteTransmise() throws IOException {
        UUID patient = UUID.randomUUID();
        ClientAlertes client = client(0,
                "{\"data\":{\"alertes\":[{\"transmiseGardeLe\":null},{\"transmiseGardeLe\":\"2026-12-10T10:00:00Z\"}]}}");
        assertThat(client.alerteTransmise(patient)).isTrue();
        assertThat(recu.get()).contains(patient.toString()).contains("transmiseGardeLe");
    }

    @Test
    void fauxSiAucuneNAEteTransmise() throws IOException {
        ClientAlertes client = client(0, "{\"data\":{\"alertes\":[{\"transmiseGardeLe\":null}]}}");
        assertThat(client.alerteTransmise(UUID.randomUUID())).isFalse();
    }

    @Test
    void unNouvelEssaiApresUneErreur() throws IOException {
        ClientAlertes client = client(1, "{\"data\":{\"alertes\":[]}}");
        assertThat(client.alerteTransmise(UUID.randomUUID())).isFalse();
        assertThat(appels.get()).isEqualTo(2);
    }

    @Test
    void serviceIndisponibleApresDeuxEchecs() throws IOException {
        ClientAlertes client = client(2, "{}");
        assertThatThrownBy(() -> client.alerteTransmise(UUID.randomUUID()))
                .isInstanceOfSatisfying(ErreurMetier.class, e -> assertThat(e.code()).isEqualTo("SERVICE_INDISPONIBLE"));
        assertThat(appels.get()).isEqualTo(2);
    }

    @Test
    void uneErreurGraphqlNAccordePasLAcces() throws IOException {
        ClientAlertes client = client(0, "{\"errors\":[{\"message\":\"panne\"}],\"data\":null}");
        assertThatThrownBy(() -> client.alerteTransmise(UUID.randomUUID())).isInstanceOf(ErreurMetier.class);
    }
}
