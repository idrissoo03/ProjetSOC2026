package tn.enicarthage.hopital.orchestrateur.api;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tn.enicarthage.hopital.orchestrateur.config.AppelsInternes;
import tn.enicarthage.hopital.orchestrateur.domaine.MetierException;
import tn.enicarthage.hopital.orchestrateur.domaine.ServiceIndisponibleException;

/** Format d'erreur commun (phase 2 section 11) : {code, message, details, correlationId, horodatage}. */
@RestControllerAdvice
public class GestionnaireErreurs {
    private static final Logger LOG = LoggerFactory.getLogger(GestionnaireErreurs.class);

    public record Erreur(String code, String message, List<String> details, String correlationId, Instant horodatage) {}

    @ExceptionHandler(ServiceIndisponibleException.class)
    ResponseEntity<Erreur> indisponible(ServiceIndisponibleException e) {
        LOG.error("Mesure non traitée jusqu'au bout : {} ne répond pas (correlationId {}).", e.service(),
                AppelsInternes.correlationId());
        return reponse(HttpStatus.SERVICE_UNAVAILABLE, e.code(), e.getMessage(), List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Erreur> invalide(MethodArgumentNotValidException e) {
        List<String> details = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " : " + f.getDefaultMessage()).toList();
        LOG.warn("Mesure refusée : {}", details);
        return reponse(HttpStatus.BAD_REQUEST, "DONNEES_INVALIDES", "Mesure incomplète.", details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Erreur> illisible(HttpMessageNotReadableException e) {
        LOG.warn("Corps illisible : {}", e.getMostSpecificCause().getMessage());
        return reponse(HttpStatus.BAD_REQUEST, "DONNEES_INVALIDES", "Corps de la requête illisible.", List.of());
    }

    @ExceptionHandler(MetierException.class)
    ResponseEntity<Erreur> metier(MetierException e) {
        LOG.warn("Requête refusée : {} {} (correlationId {}).", e.code(), e.getMessage(), AppelsInternes.correlationId());
        return reponse(statut(e.code()), e.code(), e.getMessage(), List.of());
    }

    /** Codes de la phase 2 section 11. */
    static HttpStatus statut(String code) {
        return switch (code) {
            case "DONNEES_INVALIDES" -> HttpStatus.BAD_REQUEST;
            case "NON_AUTHENTIFIE" -> HttpStatus.UNAUTHORIZED;
            case "ACCES_REFUSE", "PATIENT_NON_SUIVI" -> HttpStatus.FORBIDDEN;
            case "PATIENT_INTROUVABLE", "RENDEZ_VOUS_INTROUVABLE" -> HttpStatus.NOT_FOUND;
            case "SERVICE_INDISPONIBLE" -> HttpStatus.SERVICE_UNAVAILABLE;
            default -> HttpStatus.CONFLICT;
        };
    }

    @ExceptionHandler(org.springframework.web.bind.MissingRequestHeaderException.class)
    ResponseEntity<Erreur> sansMedecin(org.springframework.web.bind.MissingRequestHeaderException e) {
        return reponse(HttpStatus.UNAUTHORIZED, "NON_AUTHENTIFIE", "Médecin non identifié (X-Medecin-Id absent).", List.of());
    }

    @ExceptionHandler({org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
            org.springframework.web.bind.MissingServletRequestParameterException.class})
    ResponseEntity<Erreur> parametre(Exception e) {
        return reponse(HttpStatus.BAD_REQUEST, "DONNEES_INVALIDES", "Paramètre absent ou invalide.", List.of(e.getMessage()));
    }

    /** M1 : route inconnue → 404, pas 500. */
    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    ResponseEntity<Erreur> routeInconnue(org.springframework.web.servlet.resource.NoResourceFoundException e) {
        return reponse(HttpStatus.NOT_FOUND, "RESSOURCE_INTROUVABLE", "Adresse inconnue : " + e.getResourcePath(), List.of());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Erreur> interne(Exception e) {
        LOG.error("Erreur interne (correlationId {}).", AppelsInternes.correlationId(), e);
        return reponse(HttpStatus.INTERNAL_SERVER_ERROR, "ERREUR_INTERNE", "Erreur interne de l'orchestrateur.", List.of());
    }

    private static ResponseEntity<Erreur> reponse(HttpStatus statut, String code, String message, List<String> details) {
        return ResponseEntity.status(statut).body(new Erreur(code, message, details, AppelsInternes.correlationId(),
                Instant.now().truncatedTo(ChronoUnit.SECONDS)));
    }
}
