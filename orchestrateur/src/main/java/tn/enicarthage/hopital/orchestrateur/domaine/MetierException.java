package tn.enicarthage.hopital.orchestrateur.domaine;

/** Refus métier d'un service appelé (code de la phase 2 section 11 ou du service), jamais réessayé. */
public class MetierException extends RuntimeException {
    private final String code;

    public MetierException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
