package tn.enicarthage.hopital.alertes.config;

import graphql.scalars.ExtendedScalars;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.execution.RuntimeWiringConfigurer;

@Configuration
public class ConfigurationGraphql {
    @Bean
    RuntimeWiringConfigurer scalaires() {
        return wiring -> wiring.scalar(ExtendedScalars.DateTime);
    }
}
