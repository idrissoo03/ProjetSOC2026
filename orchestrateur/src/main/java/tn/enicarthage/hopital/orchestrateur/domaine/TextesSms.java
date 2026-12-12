package tn.enicarthage.hopital.orchestrateur.domaine;

import java.util.Locale;

/**
 * Textes des SMS de la phase 1, section 10 (NFR-11) : seulement l'initiale du prénom, le nom, le niveau et
 * la consigne ; ni diagnostic ni valeur mesurée.
 */
public final class TextesSms {

    private TextesSms() {}

    public static String alerteCritique(String prenom, String nom) {
        return "ALERTE CRITIQUE : patient " + patient(prenom, nom) + ". Ouvrez le tableau de bord.";
    }

    public static String relanceCritique(String prenom, String nom, long minutes) {
        return "Alerte critique non traitée depuis " + minutes + " min : patient " + patient(prenom, nom)
                + ". Transmise au médecin de garde.";
    }

    public static String transmissionCritique(String prenom, String nom) {
        return "Alerte critique transmise : patient " + patient(prenom, nom)
                + ". Le médecin référent n'a pas répondu. Ouvrez le tableau de bord.";
    }

    /** « M. Trabelsi » : initiale du prénom seulement. */
    static String patient(String prenom, String nom) {
        String p = prenom == null ? "" : prenom.strip();
        String initiale = p.isEmpty() ? "" : p.substring(0, 1).toUpperCase(Locale.ROOT) + ". ";
        return initiale + (nom == null ? "" : nom.strip());
    }
}
