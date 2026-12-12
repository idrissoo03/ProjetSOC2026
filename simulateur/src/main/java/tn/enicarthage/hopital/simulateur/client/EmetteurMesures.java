package tn.enicarthage.hopital.simulateur.client;

import com.google.protobuf.Timestamp;
import io.grpc.Metadata;
import io.grpc.stub.MetadataUtils;
import io.grpc.stub.StreamObserver;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import tn.enicarthage.hopital.constantes.grpc.ConstantesGrpc;
import tn.enicarthage.hopital.constantes.grpc.Mesure;
import tn.enicarthage.hopital.constantes.grpc.ResumeEnvoi;
import tn.enicarthage.hopital.simulateur.config.JournalJsonFormatter;
import tn.enicarthage.hopital.simulateur.config.ProprietesSimulateur;
import tn.enicarthage.hopital.simulateur.domaine.Capteur;
import tn.enicarthage.hopital.simulateur.domaine.MesureSimulee;

/**
 * Envoie une mesure par capteur toutes les SIMULATEUR_INTERVALLE_SECONDES, sur
 * un flux gRPC EnvoyerMesures par capteur (CON-02). Un flux interrompu (service
 * Constantes arrêté ou redémarré) est rouvert au tour suivant. Chaque flux porte
 * son propre x-correlation-id (phase 2 section 11).
 */
@Component
public class EmetteurMesures implements SmartLifecycle {

    static final Metadata.Key<String> CORRELATION = Metadata.Key.of("x-correlation-id", Metadata.ASCII_STRING_MARSHALLER);

    private static final Logger LOG = LoggerFactory.getLogger(EmetteurMesures.class);

    @GrpcClient("constantes")
    private ConstantesGrpc.ConstantesStub constantes;

    private final List<Capteur> capteurs;
    private final ProprietesSimulateur proprietes;
    private final Map<String, Flux> flux = new LinkedHashMap<>();
    private ScheduledExecutorService planificateur;
    private volatile boolean demarre;

    public EmetteurMesures(List<Capteur> capteurs, ProprietesSimulateur proprietes) {
        this.capteurs = capteurs;
        this.proprietes = proprietes;
    }

    @Override
    public void start() {
        planificateur = Executors.newSingleThreadScheduledExecutor(r -> new Thread(r, "simulateur"));
        long periode = proprietes.intervalle().toMillis();
        planificateur.scheduleAtFixedRate(this::tour, 0, periode, TimeUnit.MILLISECONDS);
        demarre = true;
        LOG.info("Simulateur démarré : {} capteur(s), une mesure toutes les {} s",
                capteurs.size(), periode / 1000.0);
    }

    /** Un tour : une mesure par capteur. Exécuté sur un seul fil, donc sans accès concurrent aux flux. */
    void tour() {
        Instant maintenant = Instant.now();
        for (Capteur capteur : capteurs) {
            try {
                var mesure = capteur.mesurer(maintenant);
                if (mesure.isPresent()) {
                    envoyer(capteur, mesure.get());
                } else if (flux.containsKey(capteur.id())) {
                    LOG.info("Capteur {} : silencieux à partir de maintenant (profil {})", capteur.id(), capteur.profil().nom());
                    fermer(capteur.id());
                }
            } catch (RuntimeException e) {
                LOG.warn("Capteur {} : envoi impossible : {}", capteur.id(), e.getMessage());
                fermer(capteur.id());
            }
        }
    }

    private void envoyer(Capteur capteur, MesureSimulee mesure) {
        Flux f = flux.get(capteur.id());
        if (f == null || f.interrompu) {
            f = ouvrir(capteur);
            flux.put(capteur.id(), f);
        }
        f.envoi.onNext(versGrpc(mesure));
        MDC.put(JournalJsonFormatter.CLE_MDC, f.correlationId);
        try {
            LOG.info("{} ({}) : {}", capteur.id(), capteur.profil().nom(), mesure.resume());
        } finally {
            MDC.remove(JournalJsonFormatter.CLE_MDC);
        }
    }

    private Flux ouvrir(Capteur capteur) {
        Flux f = new Flux(capteur.id(), UUID.randomUUID().toString());
        Metadata entetes = new Metadata();
        entetes.put(CORRELATION, f.correlationId);
        f.envoi = constantes.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(entetes))
                .envoyerMesures(f);
        LOG.info("Capteur {} : flux ouvert vers Constantes (x-correlation-id {})", capteur.id(), f.correlationId);
        return f;
    }

    private void fermer(String capteurId) {
        Flux f = flux.remove(capteurId);
        if (f != null && !f.interrompu) {
            f.envoi.onCompleted();
        }
    }

    @Override
    public void stop() {
        demarre = false;
        if (planificateur == null) {
            return;
        }
        planificateur.shutdown();
        try {
            planificateur.awaitTermination(5, TimeUnit.SECONDS);
            // Ferme les flux sur le fil du simulateur, puis laisse le temps aux résumés d'arriver.
            List.copyOf(flux.keySet()).forEach(this::fermer);
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        LOG.info("Simulateur arrêté");
    }

    @Override
    public boolean isRunning() {
        return demarre;
    }

    private static Mesure versGrpc(MesureSimulee m) {
        return Mesure.newBuilder()
                .setCapteurId(m.capteurId())
                .setHorodatage(Timestamp.newBuilder()
                        .setSeconds(m.horodatage().getEpochSecond())
                        .setNanos(m.horodatage().getNano()))
                .setFrequenceCardiaque(m.frequenceCardiaque())
                .setSaturation(m.saturation())
                .setTemperature(m.temperature())
                .setTensionSystolique(m.tensionSystolique())
                .setFrequenceRespiratoire(m.frequenceRespiratoire())
                .build();
    }

    /** Flux gRPC d'un capteur ; reçoit le résumé (acceptées / rejetées) à la fermeture. */
    private static final class Flux implements StreamObserver<ResumeEnvoi> {

        private final String capteurId;
        private final String correlationId;
        private StreamObserver<Mesure> envoi;
        private volatile boolean interrompu;

        Flux(String capteurId, String correlationId) {
            this.capteurId = capteurId;
            this.correlationId = correlationId;
        }

        @Override
        public void onNext(ResumeEnvoi resume) {
            MDC.put(JournalJsonFormatter.CLE_MDC, correlationId);
            try {
                LOG.info("Capteur {} : flux fermé, {} mesure(s) acceptée(s), {} rejetée(s)",
                        capteurId, resume.getAcceptees(), resume.getRejetees());
            } finally {
                MDC.remove(JournalJsonFormatter.CLE_MDC);
            }
        }

        @Override
        public void onError(Throwable erreur) {
            interrompu = true;
            MDC.put(JournalJsonFormatter.CLE_MDC, correlationId);
            try {
                LOG.warn("Capteur {} : flux interrompu ({}), il sera rouvert au prochain envoi",
                        capteurId, io.grpc.Status.fromThrowable(erreur));
            } finally {
                MDC.remove(JournalJsonFormatter.CLE_MDC);
            }
        }

        @Override
        public void onCompleted() {
        }
    }
}
