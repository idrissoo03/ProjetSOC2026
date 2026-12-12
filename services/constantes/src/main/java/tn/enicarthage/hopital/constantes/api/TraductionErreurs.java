package tn.enicarthage.hopital.constantes.api;

import io.grpc.Status;
import net.devh.boot.grpc.server.advice.GrpcAdvice;
import net.devh.boot.grpc.server.advice.GrpcExceptionHandler;
import org.springframework.dao.DataAccessException;
import tn.enicarthage.hopital.constantes.domaine.CapteurInconnuException;
import tn.enicarthage.hopital.constantes.domaine.MesureInvalideException;

/**
 * Codes d'erreur gRPC de la phase 2 section 5, messages en français. La
 * journalisation est faite dans {@link ServiceGrpcConstantes}, où le
 * correlationId est encore disponible.
 */
@GrpcAdvice
public class TraductionErreurs {

    @GrpcExceptionHandler(MesureInvalideException.class)
    public Status mesureInvalide(MesureInvalideException e) {
        return statut(e);
    }

    @GrpcExceptionHandler(CapteurInconnuException.class)
    public Status capteurInconnu(CapteurInconnuException e) {
        return statut(e);
    }

    @GrpcExceptionHandler(DataAccessException.class)
    public Status baseIndisponible(DataAccessException e) {
        return statut(e);
    }

    static Status statut(Throwable e) {
        if (e instanceof MesureInvalideException) {
            return Status.INVALID_ARGUMENT.withDescription(e.getMessage());
        }
        if (e instanceof CapteurInconnuException) {
            return Status.NOT_FOUND.withDescription(e.getMessage());
        }
        if (e instanceof DataAccessException) {
            return Status.UNAVAILABLE.withDescription("Base de données des constantes inaccessible.");
        }
        return Status.INTERNAL.withDescription("Erreur interne du service Constantes.");
    }
}
