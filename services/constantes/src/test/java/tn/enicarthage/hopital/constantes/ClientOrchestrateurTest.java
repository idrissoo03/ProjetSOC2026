package tn.enicarthage.hopital.constantes;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.web.client.RestClient;
import tn.enicarthage.hopital.constantes.client.ClientOrchestrateur;
import tn.enicarthage.hopital.constantes.client.MesureEnregistree;
import tn.enicarthage.hopital.constantes.config.ProprietesConstantes;
import tn.enicarthage.hopital.constantes.domaine.MesureVitale;

/** POST /interne/mesures contre un vrai serveur HTTP local (CON-05, phase 2 section 11). */
@ExtendWith(OutputCaptureExtension.class)
class ClientOrchestrateurTest {

    private static final MesureVitale MESURE = new MesureVitale(UUID.randomUUID(), "CAP-001",
            Instant.parse("2026-11-29T10:15:00Z"), Instant.parse("2026-11-29T10:15:01Z"), 118, 93, 38.6, 98, 22);

    private HttpServer serveur;
    private final List<String> corps = new CopyOnWriteArrayList<>();
    private final List<String> correlations = new CopyOnWriteArrayList<>();

    @AfterEach
    void arreter() {
        if (serveur != null) {
            serveur.stop(0);
        }
    }

    @Test
    void envoieLaMesureEnJsonAvecLIdentifiantDeSuivi() throws IOException {
        demarrer(202, 202);

        boolean ok = client("http://localhost:" + serveur.getAddress().getPort())
                .envoyer(MesureEnregistree.depuis(MESURE), "corr-1");

        assertThat(ok).isTrue();
        assertThat(correlations).containsExactly("corr-1");
        assertThat(corps.get(0))
                .contains("\"mesureId\":\"" + MESURE.id() + "\"")
                .contains("\"capteurId\":\"CAP-001\"")
                .contains("\"horodatage\":\"2026-11-29T10:15:00Z\"")
                .contains("\"recuLe\":\"2026-11-29T10:15:01Z\"")
                .contains("\"saturation\":93")
                .contains("\"temperature\":38.6");
    }

    @Test
    void uneErreurNEstPasRejoueeEtEstJournaliseeAvecLIdentifiant(CapturedOutput sortie) throws IOException {
        demarrer(503, 202);

        boolean ok = client("http://localhost:" + serveur.getAddress().getPort())
                .envoyer(MesureEnregistree.depuis(MESURE), "corr-2");

        assertThat(ok).isFalse();
        assertThat(correlations).containsExactly("corr-2");
        assertThat(sortie.getOut()).contains("Mesure " + MESURE.id() + " enregistrée mais non transmise",
                "sans nouvel essai (correlationId corr-2)");
    }

    @Test
    void orchestrateurInjoignableNeLevePasDException() throws IOException {
        int portLibre;
        try (ServerSocket s = new ServerSocket(0)) {
            portLibre = s.getLocalPort();
        }

        assertThat(client("http://localhost:" + portLibre).envoyer(MesureEnregistree.depuis(MESURE), "corr-4"))
                .isFalse();
    }

    private void demarrer(int... statuts) throws IOException {
        AtomicInteger appel = new AtomicInteger();
        serveur = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        serveur.createContext("/interne/mesures", echange -> {
            corps.add(new String(echange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            correlations.add(echange.getRequestHeaders().getFirst("X-Correlation-Id"));
            echange.sendResponseHeaders(statuts[Math.min(appel.getAndIncrement(), statuts.length - 1)], -1);
            echange.close();
        });
        serveur.start();
    }

    private static ClientOrchestrateur client(String url) {
        return new ClientOrchestrateur(RestClient.builder(), new ProprietesConstantes(url, 60));
    }
}
