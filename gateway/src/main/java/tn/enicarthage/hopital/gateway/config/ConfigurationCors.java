package tn.enicarthage.hopital.gateway.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

@Configuration
public class ConfigurationCors {
    @Bean
    CorsWebFilter cors(@Value("${app.cors-origine}") String origine) {
        var regles = new CorsConfiguration();
        regles.setAllowedOrigins(List.of(origine));
        regles.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        regles.setAllowedHeaders(List.of("*"));
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", regles);
        return new CorsWebFilter(source);
    }
}
