package tn.enicarthage.hopital.gateway.config;

import io.micrometer.context.ContextRegistry;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Lit X-Correlation-Id ou le crée (la Gateway est le point d'entrée, phase 2 section 11), le transmet
 * aux services en aval, le renvoie au navigateur et le place dans le MDC de chaque ligne de journal :
 * la valeur est écrite dans le contexte Reactor, que la propagation automatique recopie dans le MDC.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class FiltreCorrelationId implements WebFilter {
    public static final String EN_TETE = "X-Correlation-Id";
    public static final String CLE_MDC = "correlationId";
    /** Attribut partagé avec les échanges dérivés, lu par le gestionnaire d'erreurs (hors chaîne de filtres). */
    public static final String ATTRIBUT = FiltreCorrelationId.class.getName();

    static {
        ContextRegistry.getInstance().registerThreadLocalAccessor(CLE_MDC,
                () -> MDC.get(CLE_MDC), valeur -> MDC.put(CLE_MDC, valeur), () -> MDC.remove(CLE_MDC));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange echange, WebFilterChain chaine) {
        String recu = echange.getRequest().getHeaders().getFirst(EN_TETE);
        String suivi = StringUtils.hasText(recu) ? recu.strip() : UUID.randomUUID().toString();
        echange.getAttributes().put(ATTRIBUT, suivi);
        echange.getResponse().getHeaders().set(EN_TETE, suivi);
        ServerWebExchange transmis = echange.mutate()
                .request(r -> r.headers(h -> h.set(EN_TETE, suivi)))
                .build();
        return chaine.filter(transmis).contextWrite(contexte -> contexte.put(CLE_MDC, suivi));
    }

    /** Identifiant de l'échange, même hors de la chaîne de filtres. */
    public static String de(ServerWebExchange echange) {
        Object valeur = echange.getAttribute(ATTRIBUT);
        return valeur == null ? null : valeur.toString();
    }
}
