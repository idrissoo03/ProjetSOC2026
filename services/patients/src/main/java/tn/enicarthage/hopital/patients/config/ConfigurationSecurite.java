package tn.enicarthage.hopital.patients.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Seul spring-security-crypto est utilisé : aucun filtre de connexion, la Gateway
 * vérifie les jetons et transmet X-Medecin-Id (phase 2 section 10).
 */
@Configuration
public class ConfigurationSecurite {

    @Bean
    public PasswordEncoder encodeurMotDePasse() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public Clock horloge() {
        return Clock.systemUTC();
    }
}
