package tn.enicarthage.hopital.gateway.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Locale;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Les appels réservés à l'orchestrateur ne sont jamais servis au navigateur (phase 2 section 10, point 6) :
 * /api/patients/par-capteur/** et tout chemin /api/** contenant un segment « interne » donnent 404.
 * Les segments sont comparés décodés (par%2Dcapteur), sans paramètres matriciels ni segments vides.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1) // après FiltreCorrelationId
public class FiltreCheminsInternes implements WebFilter {
    private final ObjectMapper json;

    public FiltreCheminsInternes(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange echange, WebFilterChain chaine) {
        if (!interdit(segments(echange))) {
            return chaine.filter(echange);
        }
        var reponse = echange.getResponse();
        reponse.setStatusCode(HttpStatus.NOT_FOUND);
        reponse.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        try {
            byte[] corps = json.writeValueAsBytes(Erreur.de("RESSOURCE_INTROUVABLE", "Ressource introuvable.",
                    echange.getRequest().getHeaders().getFirst("X-Correlation-Id")));
            return reponse.writeWith(Mono.just(reponse.bufferFactory().wrap(corps)));
        } catch (JsonProcessingException e) {
            return Mono.error(e);
        }
    }

    static boolean interdit(List<String> s) {
        if (s.isEmpty() || !s.get(0).equals("api")) {
            return false;
        }
        if (s.contains("interne")) {
            return true;
        }
        return s.size() >= 3 && s.get(1).equals("patients") && s.get(2).equals("par-capteur");
    }

    private static List<String> segments(ServerWebExchange echange) {
        return echange.getRequest().getPath().pathWithinApplication().elements().stream()
                .filter(PathContainer.PathSegment.class::isInstance)
                .map(e -> ((PathContainer.PathSegment) e).valueToMatch().toLowerCase(Locale.ROOT))
                .filter(v -> !v.isEmpty())
                .toList();
    }
}
