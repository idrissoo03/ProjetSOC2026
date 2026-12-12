package tn.enicarthage.hopital.alertes.domaine;

public class MetierException extends RuntimeException {
    public final String code;

    public MetierException(String code, String message) {
        super(message);
        this.code = code;
    }
}
