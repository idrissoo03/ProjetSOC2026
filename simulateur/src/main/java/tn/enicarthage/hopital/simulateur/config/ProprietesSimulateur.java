package tn.enicarthage.hopital.simulateur.config;

import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param repertoire   dossier qui contient capteurs.yml et profils/ (SIMULATEUR_REPERTOIRE)
 * @param intervalle   délai entre deux mesures d'un capteur (SIMULATEUR_INTERVALLE_SECONDES)
 * @param criseCapteur capteur à passer sur le profil « crise » (CRISE_CAPTEUR), vide sinon
 */
@ConfigurationProperties(prefix = "simulateur")
public record ProprietesSimulateur(String repertoire, Duration intervalle, String criseCapteur) {

    public ProprietesSimulateur {
        if (intervalle == null || intervalle.isZero() || intervalle.isNegative()) {
            throw new IllegalStateException("SIMULATEUR_INTERVALLE_SECONDES doit être strictement positif.");
        }
    }

    /**
     * Dossier de configuration, relatif au dossier de lancement. Lu comme texte :
     * la conversion de Spring en Path résoudrait « . » dans le classpath.
     */
    public Path dossier() {
        return Path.of(repertoire == null || repertoire.isBlank() ? "." : repertoire);
    }
}
