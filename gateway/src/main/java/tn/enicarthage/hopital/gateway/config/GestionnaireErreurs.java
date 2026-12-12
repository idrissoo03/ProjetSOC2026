package tn.enicarthage.hopital.gateway.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Toute erreur de la Gateway au format commun (phase 2 section 11). Un service en aval injoignable
 * (connexion refusée, nom inconnu, délai dépassé) donne 503 SERVICE_INDISPONIBLE au lieu d'un 500 brut.
 * Placé avant le gestionnaire par défaut de Spring Boot (ordre -1).
 */
@Component
@Order(-2)
public class GestionnaireErreurs implements ErrorWebExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(GestionnaireErreurs.class);

    private final ObjectMapper json;

    public GestionnaireErreurs(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange echange, Throwable erreur) {
        var reponse = echange.getResponse();
        if (reponse.isCommitted()) {
            return Mono.error(erreur);
        }
        HttpStatus statut;
        String code;
        String message;
        if (indisponible(erreur)) {
            statut = HttpStatus.SERVICE_UNAVAILABLE;
            code = "SERVICE_INDISPONIBLE";
            message = "Le service demandé ne répond pas. Réessayez dans un instant.";
        } else if (erreur instanceof ResponseStatusException e && e.getStatusCode().value() < 500) {
            statut = HttpStatus.valueOf(e.getStatusCode().value());
            code = switch (statut) {
                case NOT_FOUND -> "RESSOURCE_INTROUVABLE";
                case UNAUTHORIZED -> "NON_AUTHENTIFIE";
                case FORBIDDEN -> "ACCES_REFUSE";
                default -> "DONNEES_INVALIDES";
            };
            message = statut == HttpStatus.NOT_FOUND ? "Ressource introuvable." : "Requête refusée.";
        } else {
            statut = HttpStatus.INTERNAL_SERVER_ERROR;
            code = "ERREUR_INTERNE";
            message = "Erreur interne de la Gateway.";
        }
        String suivi = FiltreCorrelationId.de(echange);
        journaliser(suivi, statut, code, echange, erreur);
        reponse.setStatusCode(statut);
        reponse.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        if (suivi != null) {
            reponse.getHeaders().set(FiltreCorrelationId.EN_TETE, suivi);
        }
        try {
            byte[] corps = json.writeValueAsBytes(Erreur.de(code, message, suivi));
            return reponse.writeWith(Mono.just(reponse.bufferFactory().wrap(corps)));
        } catch (JsonProcessingException e) {
            return Mono.error(e);
        }
    }

    /** Vrai si la cause est un service en aval injoignable ou trop lent (504 du routage compris). */
    static boolean indisponible(Throwable erreur) {
        for (Throwable t = erreur; t != null; t = t.getCause()) {
            if (t instanceof ConnectException || t instanceof UnknownHostException || t instanceof TimeoutException) {
                return true;
            }
            if (t instanceof ResponseStatusException r
                    && (r.getStatusCode().value() == 503 || r.getStatusCode().value() == 504)) {
                return true;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return false;
    }

    private static void journaliser(String suivi, HttpStatus statut, String code, ServerWebExchange echange, Throwable erreur) {
        if (suivi != null) {
            MDC.put(FiltreCorrelationId.CLE_MDC, suivi);
        }
        try {
            String requete = echange.getRequest().getMethod() + " " + echange.getRequest().getPath().value();
            if (statut.is5xxServerError() && statut != HttpStatus.SERVICE_UNAVAILABLE) {
                LOG.error("{} {} sur {}", statut.value(), code, requete, erreur);
            } else {
                LOG.warn("{} {} sur {} : {}", statut.value(), code, requete, erreur.getMessage());
            }
        } finally {
            MDC.remove(FiltreCorrelationId.CLE_MDC);
        }
    }
}
