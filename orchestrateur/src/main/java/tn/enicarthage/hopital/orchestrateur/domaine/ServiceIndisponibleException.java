package tn.enicarthage.hopital.orchestrateur.domaine;

/** Un service appelé ne répond pas après le nouvel essai (SERVICE_INDISPONIBLE, ORC-05). */
public class ServiceIndisponibleException extends MetierException {
    private final String service;

    public ServiceIndisponibleException(String service, Throwable cause) {
        super("SERVICE_INDISPONIBLE", "Le service " + service + " ne répond pas.");
        this.service = service;
        initCause(cause);
    }

    public String service() {
        return service;
    }
}
