package tn.enicarthage.hopital.orchestrateur.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Lit l'en-tête X-Correlation-Id (ou en crée un), le place dans le MDC pour
 * chaque ligne de journal et le renvoie dans la réponse (phase 2 section 11, ORC-06).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class FiltreCorrelationId extends OncePerRequestFilter {

    public static final String EN_TETE = "X-Correlation-Id";
    public static final String CLE_MDC = "correlationId";

    @Override
    protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain chaine)
            throws ServletException, IOException {
        String correlationId = requete.getHeader(EN_TETE);
        if (!StringUtils.hasText(correlationId)) {
            correlationId = UUID.randomUUID().toString();
        }
        MDC.put(CLE_MDC, correlationId);
        reponse.setHeader(EN_TETE, correlationId);
        try {
            chaine.doFilter(requete, reponse);
        } finally {
            MDC.remove(CLE_MDC);
        }
    }
}
