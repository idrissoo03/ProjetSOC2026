package tn.enicarthage.hopital.constantes.config;

import io.grpc.ForwardingServerCallListener.SimpleForwardingServerCallListener;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import java.util.UUID;
import java.util.function.Consumer;
import net.devh.boot.grpc.server.interceptor.GrpcGlobalServerInterceptor;
import org.slf4j.MDC;

/**
 * Lit la métadonnée gRPC x-correlation-id (ou en crée une) et la place dans le
 * MDC pendant chaque étape de l'appel, pour qu'elle figure dans chaque ligne de
 * journal (phase 2 section 11, ORC-06).
 */
@GrpcGlobalServerInterceptor
public class IntercepteurCorrelationId implements ServerInterceptor {

    public static final String CLE_MDC = "correlationId";
    public static final Metadata.Key<String> CLE = Metadata.Key.of("x-correlation-id", Metadata.ASCII_STRING_MARSHALLER);

    @Override
    public <Q, R> ServerCall.Listener<Q> interceptCall(ServerCall<Q, R> appel, Metadata entetes,
                                                      ServerCallHandler<Q, R> suite) {
        String recu = entetes.get(CLE);
        String correlationId = recu == null || recu.isBlank() ? UUID.randomUUID().toString() : recu;
        ServerCall.Listener<Q> listener = avecMdc(correlationId, () -> suite.startCall(appel, entetes));
        return new SimpleForwardingServerCallListener<>(listener) {
            @Override
            public void onMessage(Q message) {
                executer(correlationId, () -> super.onMessage(message));
            }

            @Override
            public void onHalfClose() {
                executer(correlationId, super::onHalfClose);
            }

            @Override
            public void onCancel() {
                executer(correlationId, super::onCancel);
            }

            @Override
            public void onComplete() {
                executer(correlationId, super::onComplete);
            }
        };
    }

    private static <T> T avecMdc(String correlationId, java.util.function.Supplier<T> action) {
        MDC.put(CLE_MDC, correlationId);
        try {
            return action.get();
        } finally {
            MDC.remove(CLE_MDC);
        }
    }

    private static void executer(String correlationId, Runnable action) {
        avecMdc(correlationId, () -> {
            action.run();
            return null;
        });
    }
}
