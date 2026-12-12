package tn.enicarthage.hopital.simulateur;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Simulateur de capteurs (CON-09) : application en ligne de commande, sans serveur web. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class SimulateurApplication {

    public static void main(String[] args) {
        SpringApplication.run(SimulateurApplication.class, args);
    }
}
