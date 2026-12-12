package tn.enicarthage.hopital.constantes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.google.protobuf.Timestamp;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.stub.StreamObserver;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.enicarthage.hopital.constantes.client.ClientOrchestrateur;
import tn.enicarthage.hopital.constantes.client.MesureEnregistree;
import tn.enicarthage.hopital.constantes.grpc.AccuseMesure;
import tn.enicarthage.hopital.constantes.grpc.CapteurRequete;
import tn.enicarthage.hopital.constantes.grpc.ConstantesGrpc;
import tn.enicarthage.hopital.constantes.grpc.HistoriqueRequete;
import tn.enicarthage.hopital.constantes.grpc.Mesure;
import tn.enicarthage.hopital.constantes.grpc.ResumeEnvoi;
import tn.enicarthage.hopital.constantes.grpc.StatutCapteurReponse;

/** Service gRPC complet : canal en mémoire, base H2 migrée par Flyway, orchestrateur simulé. */
@SpringBootTest
@ActiveProfiles("test")
class ServiceGrpcConstantesTest {

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private ClientOrchestrateur orchestrateur;

    private ManagedChannel canal;
    private ConstantesGrpc.ConstantesBlockingStub bloquant;
    private ConstantesGrpc.ConstantesStub asynchrone;
    private String capteur;

    @BeforeEach
    void ouvrir() {
        canal = InProcessChannelBuilder.forName("constantes-test").directExecutor().build();
        bloquant = ConstantesGrpc.newBlockingStub(canal);
        asynchrone = ConstantesGrpc.newStub(canal);
        capteur = "CAP-" + UUID.randomUUID();
    }

    @AfterEach
    void fermer() {
        canal.shutdownNow();
    }

    // --- CON-01, CON-04, CON-05 ---

    @Test
    void mesureValideEnregistreeAvecSesDeuxHorodatagesPuisTransmise() {
        Instant avant = Instant.now();
        AccuseMesure accuse = bloquant.envoyerMesure(mesure(capteur, "2026-11-29T10:15:00Z", 98));

        assertThat(UUID.fromString(accuse.getMesureId())).isNotNull();
        var ligne = jdbc.queryForMap("SELECT * FROM mesure WHERE id = ?", UUID.fromString(accuse.getMesureId()));
        assertThat(ligne.get("capteur_id")).isEqualTo(capteur);
        assertThat(ligne.get("saturation")).isEqualTo(98);
        assertThat(((java.time.OffsetDateTime) ligne.get("horodatage_emission")).toInstant())
                .isEqualTo(Instant.parse("2026-11-29T10:15:00Z"));
        assertThat(((java.time.OffsetDateTime) ligne.get("horodatage_reception")).toInstant())
                .isAfterOrEqualTo(avant.minusSeconds(1));
        assertThat(Instant.ofEpochSecond(accuse.getRecuLe().getSeconds())).isAfterOrEqualTo(avant.minusSeconds(1));

        ArgumentCaptor<MesureEnregistree> envoyee = ArgumentCaptor.forClass(MesureEnregistree.class);
        ArgumentCaptor<String> correlation = ArgumentCaptor.forClass(String.class);
        verify(orchestrateur, timeout(2000)).envoyer(envoyee.capture(), correlation.capture());
        assertThat(envoyee.getValue().mesureId()).isEqualTo(accuse.getMesureId());
        assertThat(envoyee.getValue().mesure().saturation()).isEqualTo(98);
        assertThat(UUID.fromString(correlation.getValue())).isNotNull();
    }

    // --- CON-03 ---

    @Test
    void mesureImpossibleRejeteeSansEnregistrementNiTransmission() {
        assertThatThrownBy(() -> bloquant.envoyerMesure(mesure(capteur, "2026-11-29T10:15:00Z", 120)))
                .isInstanceOfSatisfying(StatusRuntimeException.class, e -> {
                    assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
                    assertThat(e.getStatus().getDescription())
                            .isEqualTo("Mesure rejetée : saturation 120 % hors des valeurs acceptées (50 à 100 %).");
                });

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mesure WHERE capteur_id = ?", Integer.class, capteur))
                .isZero();
        verify(orchestrateur, after(300).never()).envoyer(any(), anyString());
    }

    @Test
    void lAppelGrpcNAttendPasLOrchestrateur() {
        doAnswer(invocation -> {
            Thread.sleep(3000);
            return false;
        }).when(orchestrateur).envoyer(any(), anyString());

        long debut = System.nanoTime();
        bloquant.envoyerMesure(mesure(capteur, "2026-11-29T10:15:00Z", 98));

        assertThat(Duration.ofNanos(System.nanoTime() - debut)).isLessThan(Duration.ofSeconds(1));
    }

    // --- CON-02 ---

    @Test
    void fluxCompteLesMesuresAccepteesEtRejeteesSansSInterrompre() throws Exception {
        CompletableFuture<ResumeEnvoi> resultat = new CompletableFuture<>();
        StreamObserver<Mesure> flux = asynchrone.envoyerMesures(observateur(resultat));
        flux.onNext(mesure(capteur, "2026-11-29T10:00:00Z", 98));
        flux.onNext(mesure(capteur, "2026-11-29T10:00:05Z", 101));
        flux.onNext(mesure(capteur, "2026-11-29T10:00:10Z", 97));
        flux.onNext(mesure(capteur, "2026-11-29T10:00:15Z", 96));
        flux.onCompleted();

        ResumeEnvoi resume = resultat.get(5, TimeUnit.SECONDS);
        assertThat(resume.getAcceptees()).isEqualTo(3);
        assertThat(resume.getRejetees()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mesure WHERE capteur_id = ?", Integer.class, capteur))
                .isEqualTo(3);
    }

    // --- CON-06 ---

    @Test
    void derniereMesureSelonLHorodatageDEmission() {
        bloquant.envoyerMesure(mesure(capteur, "2026-11-29T10:00:10Z", 97));
        bloquant.envoyerMesure(mesure(capteur, "2026-11-29T10:00:00Z", 95)); // arrivée en retard

        Mesure derniere = bloquant.derniereMesure(CapteurRequete.newBuilder().setCapteurId(capteur).build());

        assertThat(derniere.getSaturation()).isEqualTo(97);
        assertThat(derniere.getHorodatage().getSeconds())
                .isEqualTo(Instant.parse("2026-11-29T10:00:10Z").getEpochSecond());
    }

    @Test
    void capteurInconnuDonneNotFound() {
        assertThatThrownBy(() -> bloquant.derniereMesure(CapteurRequete.newBuilder().setCapteurId("CAP-INCONNU").build()))
                .isInstanceOfSatisfying(StatusRuntimeException.class, e -> {
                    assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.NOT_FOUND);
                    assertThat(e.getStatus().getDescription()).isEqualTo("Aucune mesure reçue pour le capteur CAP-INCONNU.");
                });
    }

    // --- CON-07 ---

    @Test
    void historiqueSurUnePeriodeEnFluxDansLOrdre() {
        for (String h : List.of("2026-11-29T10:00:20Z", "2026-11-29T10:00:00Z", "2026-11-29T10:00:10Z",
                "2026-11-29T11:00:00Z")) {
            bloquant.envoyerMesure(mesure(capteur, h, 98));
        }

        List<Long> secondes = new ArrayList<>();
        bloquant.historique(HistoriqueRequete.newBuilder().setCapteurId(capteur)
                        .setDebut(ts("2026-11-29T10:00:00Z")).setFin(ts("2026-11-29T10:30:00Z")).build())
                .forEachRemaining(m -> secondes.add(m.getHorodatage().getSeconds() % 3600));

        assertThat(secondes).containsExactly(0L, 10L, 20L);
    }

    @Test
    void historiqueAvecFinAvantDebutDonneInvalidArgument() {
        bloquant.envoyerMesure(mesure(capteur, "2026-11-29T10:00:00Z", 98));
        var requete = HistoriqueRequete.newBuilder().setCapteurId(capteur)
                .setDebut(ts("2026-11-29T11:00:00Z")).setFin(ts("2026-11-29T10:00:00Z")).build();

        assertThatThrownBy(() -> bloquant.historique(requete).hasNext())
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT));
    }

    // --- CON-08 ---

    @Test
    void capteurQuiVientDEmettreNEstPasSilencieux() {
        bloquant.envoyerMesure(mesure(capteur, "2026-11-29T10:00:00Z", 98));

        StatutCapteurReponse statut = bloquant.statutCapteur(CapteurRequete.newBuilder().setCapteurId(capteur).build());

        assertThat(statut.getSilencieux()).isFalse();
        assertThat(statut.getCapteurId()).isEqualTo(capteur);
    }

    private static Mesure mesure(String capteur, String horodatage, int saturation) {
        return Mesure.newBuilder().setCapteurId(capteur).setHorodatage(ts(horodatage))
                .setFrequenceCardiaque(72).setSaturation(saturation).setTemperature(37.2)
                .setTensionSystolique(120).setFrequenceRespiratoire(16).build();
    }

    private static Timestamp ts(String iso) {
        return Timestamp.newBuilder().setSeconds(Instant.parse(iso).getEpochSecond()).build();
    }

    private static <T> StreamObserver<T> observateur(CompletableFuture<T> resultat) {
        return new StreamObserver<>() {
            @Override
            public void onNext(T valeur) {
                resultat.complete(valeur);
            }

            @Override
            public void onError(Throwable erreur) {
                resultat.completeExceptionally(erreur);
            }

            @Override
            public void onCompleted() {
            }
        };
    }
}
