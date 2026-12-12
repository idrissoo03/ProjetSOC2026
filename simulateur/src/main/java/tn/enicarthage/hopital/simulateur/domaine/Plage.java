package tn.enicarthage.hopital.simulateur.domaine;

/** Plage de valeurs d'une constante dans un profil, bornes incluses. */
public record Plage(double min, double max) {

    public Plage {
        if (min > max) {
            throw new IllegalArgumentException("min (" + min + ") supérieur à max (" + max + ")");
        }
    }

    /** Plage intermédiaire : avancement 0 donne celle-ci, 1 la plage visée. */
    Plage vers(Plage visee, double avancement) {
        return new Plage(min + (visee.min - min) * avancement, max + (visee.max - max) * avancement);
    }
}
