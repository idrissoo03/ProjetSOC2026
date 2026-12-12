package tn.enicarthage.hopital.patients.domaine;

/** Erreur prévue, avec son code de la phase 2 section 11 ; traduite en HTTP par l'API. */
public class ErreurMetier extends RuntimeException {

    public static final String DONNEES_INVALIDES = "DONNEES_INVALIDES";
    public static final String NON_AUTHENTIFIE = "NON_AUTHENTIFIE";
    public static final String ACCES_REFUSE = "ACCES_REFUSE";
    public static final String PATIENT_INTROUVABLE = "PATIENT_INTROUVABLE";
    public static final String MEDECIN_INTROUVABLE = "MEDECIN_INTROUVABLE";
    public static final String CAPTEUR_DEJA_UTILISE = "CAPTEUR_DEJA_UTILISE";
    public static final String SERVICE_INDISPONIBLE = "SERVICE_INDISPONIBLE";

    private final String code;

    public ErreurMetier(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }

    /** Même message quel que soit le champ faux (phase 2 section 10, point 4). */
    public static ErreurMetier identifiantsIncorrects() {
        return new ErreurMetier(NON_AUTHENTIFIE, "Login ou mot de passe incorrect.");
    }

    public static ErreurMetier medecinNonIdentifie() {
        return new ErreurMetier(NON_AUTHENTIFIE, "Médecin non identifié : en-tête X-Medecin-Id absent ou invalide.");
    }

    public static ErreurMetier accesRefuse() {
        return new ErreurMetier(ACCES_REFUSE, "Ce patient n'est pas suivi par ce médecin.");
    }

    public static ErreurMetier patientIntrouvable(Object id) {
        return new ErreurMetier(PATIENT_INTROUVABLE, "Patient " + id + " introuvable.");
    }

    public static ErreurMetier aucunPatientPourCapteur(String capteurId) {
        return new ErreurMetier(PATIENT_INTROUVABLE, "Aucun patient suivi pour le capteur " + capteurId + ".");
    }

    public static ErreurMetier capteurDejaUtilise(String capteurId) {
        return new ErreurMetier(CAPTEUR_DEJA_UTILISE, "Le capteur " + capteurId + " est déjà attribué à un autre patient.");
    }
}
