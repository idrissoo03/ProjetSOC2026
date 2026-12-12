package tn.enicarthage.hopital.constantes.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param orchestrateurUrl adresse de l'orchestrateur (ORCHESTRATEUR_URL)
 * @param silenceSecondes  délai sans mesure après lequel un capteur est silencieux (CON-08)
 */
@ConfigurationProperties(prefix = "constantes")
public record ProprietesConstantes(String orchestrateurUrl, long silenceSecondes) {

    public Duration delaiSilence() {
        return Duration.ofSeconds(silenceSecondes);
    }
}
