package tn.enicarthage.hopital.patients.api;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tn.enicarthage.hopital.patients.config.FiltreCorrelationId;
import tn.enicarthage.hopital.patients.domaine.ErreurMetier;

/** Toutes les erreurs au format commun {code, message, details, correlationId, horodatage} (phase 2 section 11). */
@RestControllerAdvice
public class GestionnaireErreurs {

    private static final Logger LOG = LoggerFactory.getLogger(GestionnaireErreurs.class);

    @ExceptionHandler(ErreurMetier.class)
    public ResponseEntity<Erreur> metier(ErreurMetier e) {
        HttpStatus statut = switch (e.code()) {
            case ErreurMetier.NON_AUTHENTIFIE -> HttpStatus.UNAUTHORIZED;
            case ErreurMetier.ACCES_REFUSE -> HttpStatus.FORBIDDEN;
            case ErreurMetier.PATIENT_INTROUVABLE, ErreurMetier.MEDECIN_INTROUVABLE -> HttpStatus.NOT_FOUND;
            case ErreurMetier.CAPTEUR_DEJA_UTILISE -> HttpStatus.CONFLICT;
            case ErreurMetier.SERVICE_INDISPONIBLE -> HttpStatus.SERVICE_UNAVAILABLE;
            default -> HttpStatus.BAD_REQUEST;
        };
        return reponse(statut, e.code(), e.getMessage(), List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Erreur> champsInvalides(MethodArgumentNotValidException e) {
        List<String> details = e.getBindingResult().getFieldErrors().stream()
                .map(erreur -> erreur.getField() + " " + erreur.getDefaultMessage())
                .sorted()
                .toList();
        return invalide("Champ manquant ou valeur impossible.", details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Erreur> corpsIllisible(HttpMessageNotReadableException e) {
        return invalide("Corps de la requête illisible ou mal formé.", List.of());
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<Erreur> enTeteAbsent(MissingRequestHeaderException e) {
        if (PatientController.EN_TETE_MEDECIN.equalsIgnoreCase(e.getHeaderName())) {
            return metier(ErreurMetier.medecinNonIdentifie());
        }
        return invalide("En-tête " + e.getHeaderName() + " absent.", List.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Erreur> typeInvalide(MethodArgumentTypeMismatchException e) {
        if (PatientController.EN_TETE_MEDECIN.equalsIgnoreCase(e.getName())) {
            return metier(ErreurMetier.medecinNonIdentifie());
        }
        return invalide("Valeur impossible pour " + e.getName() + ".", List.of(e.getName() + " : " + e.getValue()));
    }

    /** Erreur imprévue : journalisée avec sa pile, renvoyée au format commun sans détail interne. */
    /** M1 : route inconnue → 404, pas 500. */
    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public ResponseEntity<Erreur> routeInconnue(org.springframework.web.servlet.resource.NoResourceFoundException e) {
        return reponse(HttpStatus.NOT_FOUND, "RESSOURCE_INTROUVABLE", "Adresse inconnue : " + e.getResourcePath(), List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Erreur> imprevue(Exception e) {
        LOG.error("Erreur imprévue", e);
        return reponse(HttpStatus.INTERNAL_SERVER_ERROR, "ERREUR_INTERNE", "Erreur interne du service Patients.", List.of());
    }

    private ResponseEntity<Erreur> invalide(String message, List<String> details) {
        return reponse(HttpStatus.BAD_REQUEST, ErreurMetier.DONNEES_INVALIDES, message, details);
    }

    private ResponseEntity<Erreur> reponse(HttpStatus statut, String code, String message, List<String> details) {
        LOG.warn("{} {} : {} {}", statut.value(), code, message, details);
        return ResponseEntity.status(statut).body(new Erreur(code, message, details,
                MDC.get(FiltreCorrelationId.CLE_MDC), Instant.now().truncatedTo(ChronoUnit.SECONDS)));
    }
}
