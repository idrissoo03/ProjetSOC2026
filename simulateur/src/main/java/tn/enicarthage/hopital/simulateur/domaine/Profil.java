package tn.enicarthage.hopital.simulateur.domaine;

import java.time.Instant;
import java.util.random.RandomGenerator;

/**
 * Profil de simulation (phase 2 section 14) : une plage par constante, avec en option une évolution
 * (dégradation, crise) ou un arrêt des envois (silenceApresSecondes, 0 : jamais).
 */
public record Profil(
        String nom,
        String description,
        Plage frequenceCardiaque,
        Plage saturation,
        Plage temperature,
        Plage tensionSystolique,
        Plage frequenceRespiratoire,
        Evolution evolution,
        int silenceApresSecondes) {

    /** Une mesure tirée dans les plages de départ. */
    public MesureSimulee generer(String capteurId, Instant horodatage, RandomGenerator aleatoire) {
        double[] positions = new double[5];
        for (int i = 0; i < positions.length; i++) {
            positions[i] = aleatoire.nextDouble();
        }
        return mesure(capteurId, horodatage, positions, 0);
    }

    /** Mesure à la position donnée (0 à 1) dans les plages atteintes après ecouleSecondes. */
    MesureSimulee mesure(String capteurId, Instant horodatage, double[] positions, long ecouleSecondes) {
        double f = evolution == null ? 0 : evolution.avancement(ecouleSecondes);
        Evolution v = evolution;
        return new MesureSimulee(capteurId, horodatage,
                (int) Math.round(valeur(frequenceCardiaque, v == null ? null : v.frequenceCardiaque(), f, positions[0])),
                (int) Math.round(valeur(saturation, v == null ? null : v.saturation(), f, positions[1])),
                Math.round(valeur(temperature, v == null ? null : v.temperature(), f, positions[2]) * 10) / 10.0,
                (int) Math.round(valeur(tensionSystolique, v == null ? null : v.tensionSystolique(), f, positions[3])),
                (int) Math.round(valeur(frequenceRespiratoire, v == null ? null : v.frequenceRespiratoire(), f, positions[4])));
    }

    private static double valeur(Plage depart, Plage visee, double avancement, double position) {
        Plage plage = visee == null ? depart : depart.vers(visee, avancement);
        return plage.min() + position * (plage.max() - plage.min());
    }
}
