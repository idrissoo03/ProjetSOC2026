package tn.enicarthage.hopital.simulateur;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.grpc.Context;
import io.grpc.Contexts;
import io.grpc.Metadata;
import io.grpc.Server;
import io.grpc.ServerInterceptor;
import io.grpc.ServerInterceptors;
import io.grpc.Status;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import tn.enicarthage.hopital.constantes.grpc.ConstantesGrpc;
import tn.enicarthage.hopital.constantes.grpc.Mesure;
import tn.enicarthage.hopital.constantes.grpc.ResumeEnvoi;

/**
 * Le simulateur complet contre un faux service Constantes en mémoire : un flux
 * par capteur, bons profils, x-correlation-id, réouverture d'un flux interrompu.
 */
@SpringBootTest(properties = {
        "grpc.client.constantes.address=in-process:simulateur-test",
        "simulateur.intervalle=100ms",
        "simulateur.repertoire=src/test/resources/emetteur",
        "simulateur.crise-capteur=CAPT-002"
})
class EmetteurMesuresTest {

    private static final FauxConstantes FAUX = new FauxConstantes();
    private static final Server SERVEUR = demarrer();

    @AfterAll
    static void arreter() {
        SERVEUR.shutdownNow();
    }

    @Test
    void envoieLesMesuresDeChaqueCapteurSurSonFlux() {
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            Map<String, Long> parCapteur = FAUX.recues.stream()
                    .collect(Collectors.groupingBy(r -> r.mesure().getCapteurId(), Collectors.counting()));
            assertThat(parCapteur.keySet()).containsExactlyInAnyOrder("CAPT-001", "CAPT-002", "CAPT-003", "CAPT-004", "CAPT-005");
            assertThat(parCapteur.values()).allMatch(n -> n >= 4);
        });

        // Profils : CAPT-003 (capteurs.yml) et CAPT-002 (CRISE_CAPTEUR) en crise, les autres stables.
        for (Recue r : FAUX.recues) {
            boolean crise = Set.of("CAPT-002", "CAPT-003").contains(r.mesure().getCapteurId());
            if (crise) {
                assertThat(r.mesure().getFrequenceCardiaque()).isBetween(132, 140);
                assertThat(r.mesure().getSaturation()).isBetween(87, 90);
            } else {
                assertThat(r.mesure().getFrequenceCardiaque()).isBetween(64, 82);
                assertThat(r.mesure().getSaturation()).isBetween(96, 99);
            }
            assertThat(r.mesure().hasHorodatage()).isTrue();
            assertThat(r.correlationId()).isNotBlank();
        }

        // Un seul flux par capteur, sauf CAPT-001 dont le premier flux a été coupé par le serveur.
        Map<String, Set<Integer>> flux = FAUX.recues.stream().collect(Collectors.groupingBy(
                r -> r.mesure().getCapteurId(), Collectors.mapping(Recue::flux, Collectors.toSet())));
        assertThat(flux.get("CAPT-003")).hasSize(1);
        assertThat(flux.get("CAPT-001")).hasSizeGreaterThanOrEqualTo(2);
        Set<String> correlationsCapt001 = FAUX.recues.stream()
                .filter(r -> r.mesure().getCapteurId().equals("CAPT-001"))
                .map(Recue::correlationId).collect(Collectors.toSet());
        assertThat(correlationsCapt001).as("un nouveau x-correlation-id par flux").hasSizeGreaterThanOrEqualTo(2);
    }

    private static Server demarrer() {
        Context.Key<String> cle = FauxConstantes.CORRELATION;
        ServerInterceptor lireEntete = new ServerInterceptor() {
            @Override
            public <Q, R> io.grpc.ServerCall.Listener<Q> interceptCall(io.grpc.ServerCall<Q, R> appel, Metadata entetes,
                                                                     io.grpc.ServerCallHandler<Q, R> suite) {
                String id = entetes.get(Metadata.Key.of("x-correlation-id", Metadata.ASCII_STRING_MARSHALLER));
                return Contexts.interceptCall(Context.current().withValue(cle, id), appel, entetes, suite);
            }
        };
        try {
            return InProcessServerBuilder.forName("simulateur-test").directExecutor()
                    .addService(ServerInterceptors.intercept(FAUX, lireEntete)).build().start();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    record Recue(int flux, String correlationId, Mesure mesure) {
    }

    /** Faux service Constantes : enregistre tout et coupe le premier flux de CAPT-001 (UNAVAILABLE). */
    static final class FauxConstantes extends ConstantesGrpc.ConstantesImplBase {

        static final Context.Key<String> CORRELATION = Context.key("correlation");

        final List<Recue> recues = new CopyOnWriteArrayList<>();
        private final AtomicInteger numero = new AtomicInteger();
        private final Set<String> dejaCoupe = ConcurrentHashMap.newKeySet();

        @Override
        public StreamObserver<Mesure> envoyerMesures(StreamObserver<ResumeEnvoi> reponse) {
            int flux = numero.incrementAndGet();
            String correlationId = CORRELATION.get();
            return new StreamObserver<>() {
                private int acceptees;
                private boolean ferme;

                @Override
                public void onNext(Mesure mesure) {
                    if (ferme) {
                        return;
                    }
                    recues.add(new Recue(flux, correlationId, mesure));
                    acceptees++;
                    if (mesure.getCapteurId().equals("CAPT-001") && dejaCoupe.add("CAPT-001")) {
                        ferme = true;
                        reponse.onError(Status.UNAVAILABLE.withDescription("redémarrage simulé").asRuntimeException());
                    }
                }

                @Override
                public void onError(Throwable t) {
                }

                @Override
                public void onCompleted() {
                    if (!ferme) {
                        reponse.onNext(ResumeEnvoi.newBuilder().setAcceptees(acceptees).build());
                        reponse.onCompleted();
                    }
                }
            };
        }
    }
}
