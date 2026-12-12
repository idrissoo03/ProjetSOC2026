package tn.enicarthage.hopital.orchestrateur.client;

import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import tn.enicarthage.hopital.orchestrateur.config.AppelsInternes;
import tn.enicarthage.hopital.orchestrateur.domaine.MetierException;

/** Lecture des erreurs REST au format commun de la phase 2 section 11. */
final class ErreursRest {

    record Erreur(String code, String message) {}

    private ErreursRest() {
    }

    /** Panne à réessayer : réseau, délai dépassé ou réponse 5xx. Un 4xx est un refus métier. */
    static boolean panne(Throwable e) {
        return e instanceof HttpServerErrorException || AppelsInternes.causeReseau(e);
    }

    /** Un 4xx devient une MetierException avec le code et le message renvoyés par le service. */
    static MetierException metier(HttpClientErrorException e, String codeParDefaut) {
        Erreur erreur = null;
        try {
            erreur = e.getResponseBodyAs(Erreur.class);
        } catch (RuntimeException illisible) {
            // corps absent ou hors format commun
        }
        String code = erreur != null && erreur.code() != null ? erreur.code() : codeParDefaut;
        String message = erreur != null && erreur.message() != null ? erreur.message() : e.getStatusText();
        return new MetierException(code, message);
    }
}
