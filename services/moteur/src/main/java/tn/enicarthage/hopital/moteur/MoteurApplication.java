package tn.enicarthage.hopital.moteur;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MoteurApplication {

    public static void main(String[] args) {
        SpringApplication.run(MoteurApplication.class, args);
    }
}
