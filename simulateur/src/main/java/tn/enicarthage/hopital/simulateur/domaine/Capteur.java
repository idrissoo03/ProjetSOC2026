package tn.enicarthage.hopital.simulateur.domaine;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.SplittableRandom;

/**
 * Un capteur simulé et son profil. Le générateur aléatoire est initialisé à partir de l'identifiant :
 * un même capteur rejoue toujours la même suite de valeurs (scénarios reproductibles, phase 2 section 14).
 * Chaque constante se déplace par petits pas dans sa plage, comme chez un vrai patient.
 */
public final class Capteur {

    private static final double PAS = 0.25;

    private final String id;
    private final Profil profil;
    private final SplittableRandom aleatoire;
    private final double[] positions = new double[5];
    private Instant debut;

    public Capteur(String id, Profil profil) {
        this.id = id;
        this.profil = profil;
        this.aleatoire = new SplittableRandom(id.hashCode());
        for (int i = 0; i < positions.length; i++) {
            positions[i] = aleatoire.nextDouble();
        }
    }

    public String id() {
        return id;
    }

    public Profil profil() {
        return profil;
    }

    /** La mesure à cet instant, ou vide quand le capteur s'est tu (profil silence). */
    public Optional<MesureSimulee> mesurer(Instant maintenant) {
        if (debut == null) {
            debut = maintenant;
        }
        long ecoule = Duration.between(debut, maintenant).toSeconds();
        if (profil.silenceApresSecondes() > 0 && ecoule >= profil.silenceApresSecondes()) {
            return Optional.empty();
        }
        for (int i = 0; i < positions.length; i++) {
            positions[i] = Math.max(0, Math.min(1, positions[i] + (aleatoire.nextDouble() - 0.5) * PAS));
        }
        return Optional.of(profil.mesure(id, maintenant, positions, ecoule));
    }
}
