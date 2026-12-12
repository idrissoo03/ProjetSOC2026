package tn.enicarthage.hopital.orchestrateur.config;

import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Horloge injectée (remplaçable en test) et tâches planifiées (escalade), coupables par propriété. */
@Configuration
public class Planification {

    @Bean
    Clock horloge() {
        return Clock.systemUTC();
    }

    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(name = "orchestrateur.escalade.planifiee", havingValue = "true", matchIfMissing = true)
    static class Taches {}
}
