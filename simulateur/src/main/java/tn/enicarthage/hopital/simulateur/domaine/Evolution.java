package tn.enicarthage.hopital.simulateur.domaine;

/**
 * Changement d'état d'un profil : après apresSecondes, les plages glissent vers les plages visées en
 * dureeSecondes (0 : changement brutal).
 */
public record Evolution(
        int apresSecondes,
        int dureeSecondes,
        Plage frequenceCardiaque,
        Plage saturation,
        Plage temperature,
        Plage tensionSystolique,
        Plage frequenceRespiratoire) {

    /** Part du chemin parcouru, de 0 (plages de départ) à 1 (plages visées). */
    public double avancement(long ecouleSecondes) {
        if (ecouleSecondes < apresSecondes) {
            return 0;
        }
        return dureeSecondes == 0 ? 1 : Math.min(1.0, (ecouleSecondes - apresSecondes) / (double) dureeSecondes);
    }
}
