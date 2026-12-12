package tn.enicarthage.hopital.moteur.api;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tn.enicarthage.hopital.moteur.config.FiltreCorrelationId;

@RestControllerAdvice
public class GestionnaireErreurs {

    private static final Logger LOG = LoggerFactory.getLogger(GestionnaireErreurs.class);
    private static final String DONNEES_INVALIDES = "DONNEES_INVALIDES";

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Erreur champsInvalides(MethodArgumentNotValidException exception) {
        List<String> details = exception.getBindingResult().getFieldErrors().stream()
                .map(erreur -> erreur.getField() + " " + erreur.getDefaultMessage())
                .sorted()
                .toList();
        return erreur("Champ manquant ou valeur impossible.", details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Erreur corpsIllisible(HttpMessageNotReadableException exception) {
        return erreur("Corps de la requête illisible ou mal formé.", List.of());
    }

    private Erreur erreur(String message, List<String> details) {
        LOG.warn("{} {}", message, details);
        return new Erreur(DONNEES_INVALIDES, message, details,
                MDC.get(FiltreCorrelationId.CLE_MDC), Instant.now().truncatedTo(ChronoUnit.SECONDS));
    }
}
