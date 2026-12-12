package tn.enicarthage.hopital.rendezvous.domaine;

public class FauteMetier extends RuntimeException {
    public final String code;

    public FauteMetier(String code, String message) {
        super(message);
        this.code = code;
    }
}
