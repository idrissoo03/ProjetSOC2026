package tn.enicarthage.hopital.constantes.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ConfigurationHorloge {

    /** Horloge UTC, remplaçable en test. */
    @Bean
    public Clock horloge() {
        return Clock.systemUTC();
    }
}
