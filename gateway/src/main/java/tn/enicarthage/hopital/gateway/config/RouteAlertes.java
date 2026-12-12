package tn.enicarthage.hopital.gateway.config;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * /api/graphql vers Alertes. ALERTES_URL est l'adresse complète (phase 2 section 13,
 * http://alertes:8083/graphql) : la route vise son hôte et réécrit le chemin avec le sien.
 */
@Configuration
public class RouteAlertes {

    @Bean
    RouteLocator routeGraphql(RouteLocatorBuilder routes, @Value("${app.alertes-url}") String alertesUrl) {
        URI adresse = URI.create(alertesUrl);
        String base = adresse.getScheme() + "://" + adresse.getRawAuthority();
        String chemin = adresse.getRawPath() == null || adresse.getRawPath().isEmpty() ? "/graphql" : adresse.getRawPath();
        return routes.routes()
                .route("graphql", r -> r.order(1).path("/api/graphql").filters(f -> f.setPath(chemin)).uri(base))
                .build();
    }
}
