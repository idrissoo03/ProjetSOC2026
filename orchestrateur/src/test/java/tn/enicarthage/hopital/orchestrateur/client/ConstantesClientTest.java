package tn.enicarthage.hopital.orchestrateur.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.protobuf.Timestamp;
import io.grpc.*;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import tn.enicarthage.hopital.constantes.grpc.ConstantesGrpc;
import tn.enicarthage.hopital.constantes.grpc.HistoriqueRequete;
import tn.enicarthage.hopital.constantes.grpc.Mesure;
import tn.enicarthage.hopital.orchestrateur.domaine.MetierException;
import tn.enicarthage.hopital.orchestrateur.domaine.ServiceIndisponibleException;

/** Historique en gRPC (contrat constantes.proto) : flux de mesures, x-correlation-id, 2 s, un nouvel essai. */
class ConstantesClientTest {

    private final String nom = InProcessServerBuilder.generateName();
    private final List<String> correlations = new CopyOnWriteArrayList<>();
    private final AtomicInteger appels = new AtomicInteger();
    private Status echec;
    private Server serveur;
    private ConstantesClient client;

    private void demarrer() throws Exception {
        ConstantesGrpc.ConstantesImplBase service = new ConstantesGrpc.ConstantesImplBase() {
            @Override
            public void historique(HistoriqueRequete r, StreamObserver<Mesure> reponse) {
                appels.incrementAndGet();
                if (echec != null) {
                    reponse.onError(echec.asRuntimeException());
                    return;
                }
                for (long s = r.getDebut().getSeconds(); s < r.getFin().getSeconds(); s += 3600) {
                    reponse.onNext(Mesure.newBuilder().setCapteurId(r.getCapteurId())
                            .setHorodatage(Timestamp.newBuilder().setSeconds(s)).setFrequenceCardiaque(80)
                            .setSaturation(97).setTemperature(37.2).setTensionSystolique(120).setFrequenceRespiratoire(15).build());
                }
                reponse.onCompleted();
            }
        };
        ServerInterceptor suivi = new ServerInterceptor() {
            @Override
            public <Q, R> ServerCall.Listener<Q> interceptCall(ServerCall<Q, R> call, Metadata entetes, ServerCallHandler<Q, R> suite) {
                correlations.add(entetes.get(ConstantesClient.CORRELATION));
                return suite.startCall(call, entetes);
            }
        };
        serveur = InProcessServerBuilder.forName(nom).directExecutor()
                .addService(ServerInterceptors.intercept(service, suivi)).build().start();
        client = new ConstantesClient(InProcessChannelBuilder.forName(nom).directExecutor().build());
    }

    @AfterEach
    void arreter() {
        client.fermer();
        serveur.shutdownNow();
        MDC.clear();
    }

    @Test
    void historiqueRenvoieLesMesuresAvecLeSuivi() throws Exception {
        demarrer();
        MDC.put("correlationId", "corr-courbes");

        var mesures = client.historique("CAPT-001", Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2026-12-01T03:00:00Z"));

        assertThat(mesures).hasSize(3);
        assertThat(mesures.get(1).horodatage()).isEqualTo(Instant.parse("2026-12-01T01:00:00Z"));
        assertThat(mesures.get(0).temperature()).isEqualTo(37.2);
        assertThat(correlations).containsExactly("corr-courbes");
    }

    @Test
    void indisponibleReessayeUneFoisPuisServiceIndisponible() throws Exception {
        echec = Status.UNAVAILABLE;
        demarrer();
        assertThatThrownBy(() -> client.historique("CAPT-001", Instant.EPOCH, Instant.now()))
                .isInstanceOf(ServiceIndisponibleException.class);
        assertThat(appels).hasValue(2);
    }

    @Test
    void argumentInvalideDevientDonneesInvalidesSansNouvelEssai() throws Exception {
        echec = Status.INVALID_ARGUMENT.withDescription("Période invalide.");
        demarrer();
        assertThatThrownBy(() -> client.historique("CAPT-001", Instant.EPOCH, Instant.now()))
                .isInstanceOf(MetierException.class).hasMessage("Période invalide.")
                .extracting(e -> ((MetierException) e).code()).isEqualTo("DONNEES_INVALIDES");
        assertThat(appels).hasValue(1);
    }
}
