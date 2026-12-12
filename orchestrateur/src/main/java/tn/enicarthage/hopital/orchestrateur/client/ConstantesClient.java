package tn.enicarthage.hopital.orchestrateur.client;

import com.google.protobuf.Timestamp;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.MetadataUtils;
import jakarta.annotation.PreDestroy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.enicarthage.hopital.constantes.grpc.ConstantesGrpc;
import tn.enicarthage.hopital.constantes.grpc.HistoriqueRequete;
import tn.enicarthage.hopital.constantes.grpc.Mesure;
import tn.enicarthage.hopital.orchestrateur.config.AppelsInternes;
import tn.enicarthage.hopital.orchestrateur.domaine.MesureDatee;
import tn.enicarthage.hopital.orchestrateur.domaine.MetierException;

/** Service Constantes en gRPC (CONSTANTES_GRPC, contrat contracts/grpc/constantes.proto). */
@Component
public class ConstantesClient {
    static final String SERVICE = "Constantes";
    static final Metadata.Key<String> CORRELATION = Metadata.Key.of("x-correlation-id", Metadata.ASCII_STRING_MARSHALLER);

    private final ManagedChannel canal;

    @org.springframework.beans.factory.annotation.Autowired
    public ConstantesClient(@Value("${orchestrateur.constantes-grpc}") String cible) {
        this(ManagedChannelBuilder.forTarget(cible).usePlaintext().build());
    }

    ConstantesClient(ManagedChannel canal) {
        this.canal = canal;
    }

    /** Historique d'un capteur sur [debut, fin] (lecture : 2 s, un nouvel essai). */
    public List<MesureDatee> historique(String capteurId, Instant debut, Instant fin) {
        return AppelsInternes.lire(SERVICE, "Historique", () -> {
            Metadata entetes = new Metadata();
            entetes.put(CORRELATION, AppelsInternes.correlationId());
            var stub = ConstantesGrpc.newBlockingStub(canal)
                    .withInterceptors(MetadataUtils.newAttachHeadersInterceptor(entetes))
                    .withDeadlineAfter(AppelsInternes.DELAI.toMillis(), TimeUnit.MILLISECONDS);
            List<MesureDatee> mesures = new ArrayList<>();
            try {
                stub.historique(HistoriqueRequete.newBuilder().setCapteurId(capteurId)
                        .setDebut(horodatage(debut)).setFin(horodatage(fin)).build())
                        .forEachRemaining(m -> mesures.add(domaine(m)));
            } catch (StatusRuntimeException e) {
                if (e.getStatus().getCode() == Status.Code.INVALID_ARGUMENT) {
                    throw new MetierException("DONNEES_INVALIDES", e.getStatus().getDescription());
                }
                throw e;
            }
            return mesures;
        }, ConstantesClient::panne);
    }

    /** StatutCapteur (lecture) : silencieux ou non, et date de la dernière mesure. */
    public tn.enicarthage.hopital.orchestrateur.domaine.StatutCapteur statutCapteur(String capteurId) {
        return AppelsInternes.lire(SERVICE, "StatutCapteur", () -> {
            Metadata entetes = new Metadata();
            entetes.put(CORRELATION, AppelsInternes.correlationId());
            var r = ConstantesGrpc.newBlockingStub(canal)
                    .withInterceptors(MetadataUtils.newAttachHeadersInterceptor(entetes))
                    .withDeadlineAfter(AppelsInternes.DELAI.toMillis(), TimeUnit.MILLISECONDS)
                    .statutCapteur(tn.enicarthage.hopital.constantes.grpc.CapteurRequete.newBuilder()
                            .setCapteurId(capteurId).build());
            return new tn.enicarthage.hopital.orchestrateur.domaine.StatutCapteur(r.getCapteurId(), r.getSilencieux(),
                    r.hasDerniereMesure() ? Instant.ofEpochSecond(r.getDerniereMesure().getSeconds(),
                            r.getDerniereMesure().getNanos()) : null);
        }, ConstantesClient::panne);
    }

    static boolean panne(Throwable e) {
        return e instanceof StatusRuntimeException s && switch (s.getStatus().getCode()) {
            case UNAVAILABLE, DEADLINE_EXCEEDED, INTERNAL, UNKNOWN, RESOURCE_EXHAUSTED -> true;
            default -> false;
        };
    }

    private static MesureDatee domaine(Mesure m) {
        return new MesureDatee(Instant.ofEpochSecond(m.getHorodatage().getSeconds(), m.getHorodatage().getNanos()),
                m.getFrequenceCardiaque(), m.getSaturation(), m.getTemperature(), m.getTensionSystolique(),
                m.getFrequenceRespiratoire());
    }

    private static Timestamp horodatage(Instant i) {
        return Timestamp.newBuilder().setSeconds(i.getEpochSecond()).setNanos(i.getNano()).build();
    }

    @PreDestroy
    void fermer() {
        canal.shutdownNow();
    }
}
