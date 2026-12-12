package tn.enicarthage.hopital.constantes.api;

import static tn.enicarthage.hopital.constantes.api.ConversionGrpc.instant;
import static tn.enicarthage.hopital.constantes.api.ConversionGrpc.timestamp;
import static tn.enicarthage.hopital.constantes.api.ConversionGrpc.versGrpc;

import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tn.enicarthage.hopital.constantes.domaine.CapteurInconnuException;
import tn.enicarthage.hopital.constantes.domaine.MesureInvalideException;
import tn.enicarthage.hopital.constantes.domaine.MesureVitale;
import tn.enicarthage.hopital.constantes.domaine.ServiceMesures;
import tn.enicarthage.hopital.constantes.domaine.StatutCapteur;
import tn.enicarthage.hopital.constantes.grpc.AccuseMesure;
import tn.enicarthage.hopital.constantes.grpc.CapteurRequete;
import tn.enicarthage.hopital.constantes.grpc.ConstantesGrpc;
import tn.enicarthage.hopital.constantes.grpc.HistoriqueRequete;
import tn.enicarthage.hopital.constantes.grpc.Mesure;
import tn.enicarthage.hopital.constantes.grpc.ResumeEnvoi;
import tn.enicarthage.hopital.constantes.grpc.StatutCapteurReponse;

/** Implémentation du contrat contracts/grpc/constantes.proto (CON-01 à CON-08). */
@GrpcService
public class ServiceGrpcConstantes extends ConstantesGrpc.ConstantesImplBase {

    private static final Logger LOG = LoggerFactory.getLogger(ServiceGrpcConstantes.class);

    private final ServiceMesures service;

    public ServiceGrpcConstantes(ServiceMesures service) {
        this.service = service;
    }

    /** CON-01. Les erreurs sont traduites en statuts gRPC par {@link TraductionErreurs}. */
    @Override
    public void envoyerMesure(Mesure requete, StreamObserver<AccuseMesure> reponse) {
        journaliserErreurs(() -> {
            MesureVitale mesure = recevoir(requete);
            reponse.onNext(AccuseMesure.newBuilder()
                    .setMesureId(mesure.id().toString())
                    .setRecuLe(timestamp(mesure.horodatageReception()))
                    .build());
            reponse.onCompleted();
        });
    }

    /** CON-02 : une mesure invalide est comptée comme rejetée sans interrompre le flux. */
    @Override
    public StreamObserver<Mesure> envoyerMesures(StreamObserver<ResumeEnvoi> reponse) {
        return new StreamObserver<>() {
            private int acceptees;
            private int rejetees;
            private boolean termine;

            @Override
            public void onNext(Mesure requete) {
                if (termine) {
                    return;
                }
                try {
                    recevoir(requete);
                    acceptees++;
                } catch (MesureInvalideException e) {
                    rejetees++;
                    LOG.warn("{} (capteur {}, flux)", e.getMessage(), requete.getCapteurId());
                } catch (RuntimeException e) {
                    termine = true;
                    journaliser(e);
                    reponse.onError(TraductionErreurs.statut(e).asRuntimeException());
                }
            }

            @Override
            public void onError(Throwable erreur) {
                LOG.warn("Flux de mesures interrompu par le capteur : {}", erreur.getMessage());
            }

            @Override
            public void onCompleted() {
                if (termine) {
                    return;
                }
                LOG.info("Flux de mesures terminé : {} acceptée(s), {} rejetée(s)", acceptees, rejetees);
                reponse.onNext(ResumeEnvoi.newBuilder().setAcceptees(acceptees).setRejetees(rejetees).build());
                reponse.onCompleted();
            }
        };
    }

    /** CON-06. */
    @Override
    public void derniereMesure(CapteurRequete requete, StreamObserver<Mesure> reponse) {
        journaliserErreurs(() -> {
            reponse.onNext(versGrpc(service.derniere(requete.getCapteurId())));
            reponse.onCompleted();
        });
    }

    /** CON-07. */
    @Override
    public void historique(HistoriqueRequete requete, StreamObserver<Mesure> reponse) {
        journaliserErreurs(() -> {
            service.historique(requete.getCapteurId(),
                    instant(requete.hasDebut(), requete.getDebut()),
                    instant(requete.hasFin(), requete.getFin()),
                    mesure -> reponse.onNext(versGrpc(mesure)));
            reponse.onCompleted();
        });
    }

    /** CON-08. */
    @Override
    public void statutCapteur(CapteurRequete requete, StreamObserver<StatutCapteurReponse> reponse) {
        journaliserErreurs(() -> {
            StatutCapteur statut = service.statut(requete.getCapteurId());
            reponse.onNext(StatutCapteurReponse.newBuilder()
                    .setCapteurId(statut.capteurId())
                    .setSilencieux(statut.silencieux())
                    .setDerniereMesure(timestamp(statut.derniereMesure()))
                    .build());
            reponse.onCompleted();
        });
    }

    /**
     * Journalise l'erreur ici, pendant que le MDC porte le correlationId, puis la relance :
     * {@link TraductionErreurs} la traduit en statut gRPC hors de ce contexte.
     */
    private static void journaliserErreurs(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            journaliser(e);
            throw e;
        }
    }

    private static void journaliser(RuntimeException e) {
        if (e instanceof MesureInvalideException || e instanceof CapteurInconnuException) {
            LOG.warn(e.getMessage());
        } else {
            LOG.error("Erreur pendant l'appel gRPC", e);
        }
    }

    private MesureVitale recevoir(Mesure m) {
        return service.recevoir(m.getCapteurId(), instant(m.hasHorodatage(), m.getHorodatage()),
                m.getFrequenceCardiaque(), m.getSaturation(), m.getTemperature(),
                m.getTensionSystolique(), m.getFrequenceRespiratoire());
    }
}
