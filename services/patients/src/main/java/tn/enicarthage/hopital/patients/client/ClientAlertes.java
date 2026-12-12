package tn.enicarthage.hopital.patients.client;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.enicarthage.hopital.patients.config.FiltreCorrelationId;
import tn.enicarthage.hopital.patients.domaine.ErreurMetier;

/**
 * Demande au service Alertes (GraphQL) si une alerte d'un patient a été transmise au médecin de garde
 * (GAT-07, PAT-13). Appel interne, sans X-Medecin-Id. Lecture : délai de 2 secondes et un nouvel essai.
 * Sans réponse, l'accès n'est pas accordé (SERVICE_INDISPONIBLE).
 */
@Component
public class ClientAlertes {
    private static final Logger LOG = LoggerFactory.getLogger(ClientAlertes.class);
    private static final Duration DELAI = Duration.ofSeconds(2);
    private static final String REQUETE =
            "query($patientId: ID!) { alertes(patientId: $patientId) { transmiseGardeLe } }";

    private final RestClient rest;

    public ClientAlertes(@Value("${patients.alertes-url}") String url) {
        var fabrique = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1).connectTimeout(DELAI).build());
        fabrique.setReadTimeout(DELAI);
        this.rest = RestClient.builder().baseUrl(url).requestFactory(fabrique).build();
    }

    public boolean alerteTransmise(UUID patientId) {
        for (int essai = 1; ; essai++) {
            try {
                JsonNode reponse = rest.post()
                        .contentType(MediaType.APPLICATION_JSON)
                        .headers(h -> {
                            String suivi = MDC.get(FiltreCorrelationId.CLE_MDC);
                            if (suivi != null) {
                                h.set(FiltreCorrelationId.EN_TETE, suivi);
                            }
                        })
                        .body(Map.of("query", REQUETE, "variables", Map.of("patientId", patientId.toString())))
                        .retrieve().body(JsonNode.class);
                JsonNode alertes = reponse == null ? null : reponse.path("data").path("alertes");
                if (alertes == null || !alertes.isArray() || reponse.hasNonNull("errors")) {
                    LOG.warn("Réponse inattendue du service Alertes : {}", reponse);
                    throw indisponible();
                }
                for (JsonNode alerte : alertes) {
                    if (alerte.hasNonNull("transmiseGardeLe")) {
                        return true;
                    }
                }
                return false;
            } catch (RestClientException e) {
                LOG.warn("Service Alertes injoignable (essai {}) : {}", essai, e.getMessage());
                if (essai == 2) {
                    throw indisponible();
                }
            }
        }
    }

    private static ErreurMetier indisponible() {
        return new ErreurMetier(ErreurMetier.SERVICE_INDISPONIBLE,
                "Impossible de vérifier votre accès : le service Alertes ne répond pas.");
    }
}
