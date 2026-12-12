package tn.enicarthage.hopital.moteur.domaine;

/** Niveaux de gravité (phase 1 section 7, TRI-02). */
public enum Niveau {
    CRITIQUE("Critique"),
    URGENT("Urgent"),
    A_SURVEILLER("À surveiller"),
    STABLE("Stable");

    private final String libelle;

    Niveau(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    /** Niveau immédiatement plus grave ; CRITIQUE reste CRITIQUE (TRI-07). */
    public Niveau relever() {
        return switch (this) {
            case STABLE -> A_SURVEILLER;
            case A_SURVEILLER -> URGENT;
            case URGENT, CRITIQUE -> CRITIQUE;
        };
    }
}
