package tn.enicarthage.hopital.constantes.client;

import jakarta.annotation.PreDestroy;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import tn.enicarthage.hopital.constantes.config.IntercepteurCorrelationId;
import tn.enicarthage.hopital.constantes.domaine.MesureVitale;

/**
 * Transmet les mesures enregistrées à l'orchestrateur en arrière-plan (CON-05),
 * pour que l'appel gRPC ne dépende jamais de l'orchestrateur. Un seul fil :
 * les mesures partent dans l'ordre de réception. Chaque mesure reçoit un
 * nouvel X-Correlation-Id (phase 2 section 11).
 */
@Component
public class TransmissionMesures {

    private static final Logger LOG = LoggerFactory.getLogger(TransmissionMesures.class);
    private static final int CAPACITE = 10_000;

    private final ClientOrchestrateur client;
    private final ThreadPoolExecutor executeur = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(CAPACITE), r -> new Thread(r, "transmission-orchestrateur"));

    public TransmissionMesures(ClientOrchestrateur client) {
        this.client = client;
    }

    public void transmettre(MesureVitale mesure) {
        String correlationId = UUID.randomUUID().toString();
        LOG.info("Mesure {} transmise à l'orchestrateur avec l'identifiant de suivi {}", mesure.id(), correlationId);
        try {
            executeur.execute(() -> {
                MDC.put(IntercepteurCorrelationId.CLE_MDC, correlationId);
                try {
                    client.envoyer(MesureEnregistree.depuis(mesure), correlationId);
                } finally {
                    MDC.remove(IntercepteurCorrelationId.CLE_MDC);
                }
            });
        } catch (RejectedExecutionException e) {
            LOG.warn("File de transmission pleine : mesure {} enregistrée mais non transmise", mesure.id());
        }
    }

    @PreDestroy
    void arreter() throws InterruptedException {
        executeur.shutdown();
        executeur.awaitTermination(5, TimeUnit.SECONDS);
    }
}
