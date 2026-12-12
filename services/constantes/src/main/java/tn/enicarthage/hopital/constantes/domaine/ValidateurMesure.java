package tn.enicarthage.hopital.constantes.domaine;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Bornes des valeurs acceptées (phase 2 section 5, CON-03). */
public final class ValidateurMesure {

    private ValidateurMesure() {
    }

    /** @throws MesureInvalideException si un champ manque ou sort des bornes ; le message liste chaque erreur. */
    public static void valider(String capteurId, Instant horodatage, int frequenceCardiaque, int saturation,
                               double temperature, int tensionSystolique, int frequenceRespiratoire) {
        List<String> erreurs = new ArrayList<>();
        if (capteurId == null || capteurId.isBlank()) {
            erreurs.add("capteur_id est obligatoire");
        }
        if (horodatage == null) {
            erreurs.add("horodatage est obligatoire");
        }
        borner(erreurs, "fréquence cardiaque", frequenceCardiaque, 20, 250, "bpm");
        borner(erreurs, "saturation", saturation, 50, 100, "%");
        if (Double.isNaN(temperature) || temperature < 30.0 || temperature > 45.0) {
            erreurs.add(String.format(Locale.FRANCE, "température %.1f °C hors des valeurs acceptées (30,0 à 45,0 °C)",
                    temperature));
        }
        borner(erreurs, "tension systolique", tensionSystolique, 50, 260, "mmHg");
        borner(erreurs, "fréquence respiratoire", frequenceRespiratoire, 4, 60, "resp/min");
        if (!erreurs.isEmpty()) {
            throw new MesureInvalideException(erreurs);
        }
    }

    private static void borner(List<String> erreurs, String nom, int valeur, int min, int max, String unite) {
        if (valeur < min || valeur > max) {
            erreurs.add(nom + " " + valeur + " " + unite + " hors des valeurs acceptées ("
                    + min + " à " + max + " " + unite + ")");
        }
    }
}
