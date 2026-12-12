package tn.enicarthage.hopital.moteur.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.enicarthage.hopital.moteur.config.ConfigurationMoteur;

@RestController
public class ConfigurationController {

    private final ConfigurationMoteur configuration;

    public ConfigurationController(ConfigurationMoteur configuration) {
        this.configuration = configuration;
    }

    /** Seuils et délais actuellement utilisés (TRI-09). */
    @GetMapping("/configuration")
    public ConfigurationMoteur lire() {
        return configuration;
    }
}
