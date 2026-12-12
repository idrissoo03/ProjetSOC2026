package tn.enicarthage.hopital.gateway.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.util.UUID;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/** Vérifie le jeton de chaque appel routé (NFR-04, NFR-05). */
@Component
public class FiltreJeton implements GlobalFilter, Ordered {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(FiltreJeton.class);
    private final Jetons jetons;
    private final ObjectMapper json;

    public FiltreJeton(Jetons jetons, ObjectMapper json) {
        this.jetons = jetons;
        this.json = json;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange echange, GatewayFilterChain chaine) {
        ServerHttpRequest requete = echange.getRequest();
        String recu = requete.getHeaders().getFirst("X-Correlation-Id");
        String suivi = recu == null ? UUID.randomUUID().toString() : recu;
        String entete = requete.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if (entete == null || !entete.startsWith("Bearer ")) {
            return refuser(echange, suivi);
        }
        Claims contenu;
        try {
            contenu = jetons.lire(entete.substring(7));
        } catch (JwtException | IllegalArgumentException e) {
            return refuser(echange, suivi);
        }

        ServerHttpRequest transmise = requete.mutate().headers(h -> {
            h.remove(HttpHeaders.AUTHORIZATION);
            // set() écrase toute valeur envoyée par le navigateur
            h.set("X-Medecin-Id", contenu.getSubject());
            h.set("X-Medecin-Role", contenu.get("role", String.class));
            h.set("X-Correlation-Id", suivi);
        }).build();
        return chaine.filter(echange.mutate().request(transmise).build());
    }

    private Mono<Void> refuser(ServerWebExchange echange, String suivi) {
        LOG.warn("Jeton absent, invalide ou expiré pour {} {}.", echange.getRequest().getMethod(),
                echange.getRequest().getPath().value());
        var reponse = echange.getResponse();
        reponse.setStatusCode(HttpStatus.UNAUTHORIZED);
        reponse.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        try {
            byte[] corps = json.writeValueAsBytes(
                    Erreur.de("NON_AUTHENTIFIE", "Session expirée ou invalide.", suivi));
            return reponse.writeWith(Mono.just(reponse.bufferFactory().wrap(corps)));
        } catch (JsonProcessingException e) {
            return Mono.error(e);
        }
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
