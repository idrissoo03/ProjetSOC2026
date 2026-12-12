package tn.enicarthage.hopital.simulateur.config;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.enicarthage.hopital.simulateur.domaine.Capteur;
import tn.enicarthage.hopital.simulateur.domaine.ChargeurConfiguration;

@Configuration
public class ConfigurationCapteurs {

    private static final Logger LOG = LoggerFactory.getLogger(ConfigurationCapteurs.class);

    @Bean
    public List<Capteur> capteurs(ProprietesSimulateur proprietes) {
        List<Capteur> capteurs = ChargeurConfiguration.charger(proprietes.dossier(), proprietes.criseCapteur());
        if (proprietes.criseCapteur() != null && !proprietes.criseCapteur().isBlank()) {
            LOG.warn("CRISE_CAPTEUR : le capteur {} passe sur le profil crise", proprietes.criseCapteur().trim());
        }
        capteurs.forEach(c -> LOG.info("Capteur {} : profil {} ({})", c.id(), c.profil().nom(), c.profil().description()));
        return capteurs;
    }
}
