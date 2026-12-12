package tn.enicarthage.hopital.moteur.domaine;

import java.util.Locale;

/** Les cinq constantes vitales, dans l'ordre du tableau de la phase 1 section 7. */
public enum Constante {
    FREQUENCE_CARDIAQUE("frequenceCardiaque", "fréquence cardiaque", "bpm", 0),
    SATURATION("saturation", "saturation", "%", 0),
    TEMPERATURE("temperature", "température", "°C", 1),
    TENSION_SYSTOLIQUE("tensionSystolique", "tension systolique", "mmHg", 0),
    FREQUENCE_RESPIRATOIRE("frequenceRespiratoire", "fréquence respiratoire", "resp/min", 0);

    private final String cle;
    private final String libelle;
    private final String unite;
    private final int decimales;

    Constante(String cle, String libelle, String unite, int decimales) {
        this.cle = cle;
        this.libelle = libelle;
        this.unite = unite;
        this.decimales = decimales;
    }

    /** Nom JSON et clé du fichier de seuils. */
    public String cle() {
        return cle;
    }

    /** Exemple : « température 38,6 °C ». */
    public String decrire(double valeur) {
        String texte = String.format(Locale.FRANCE, "%." + decimales + "f", valeur);
        return libelle + " " + texte + " " + unite;
    }
}
