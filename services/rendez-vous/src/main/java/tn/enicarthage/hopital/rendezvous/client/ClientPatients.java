package tn.enicarthage.hopital.rendezvous.client;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import tn.enicarthage.hopital.rendezvous.config.FiltreCorrelationId;
import tn.enicarthage.hopital.rendezvous.domaine.FauteMetier;

/**
 * Demande au service Patients si un patient est suivi par un médecin (phase 2 section 8, PatientNonSuivi) :
 * GET /patients/{patientId} avec X-Medecin-Id. 200 : suivi ; 401, 403 ou 404 : non suivi.
 * Délai de 2 secondes et un seul nouvel essai, seulement si Patients ne répond pas ou renvoie 5xx (ORC-05).
 */
@Component
public class ClientPatients {
    private static final Logger LOG = LoggerFactory.getLogger(ClientPatients.class);
    private static final Duration DELAI = Duration.ofSeconds(2);

    private final RestClient rest;

    public ClientPatients(@Value("${rdv.patients-url}") String url) {
        var fabrique = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(DELAI).build());
        fabrique.setReadTimeout(DELAI);
        this.rest = RestClient.builder().baseUrl(url).requestFactory(fabrique).build();
    }

    public boolean suitLePatient(UUID medecinId, UUID patientId) {
        for (int essai = 1; ; essai++) {
            try {
                return rest.get().uri("/patients/{id}", patientId)
                        .header("X-Medecin-Id", medecinId.toString())
                        .headers(h -> {
                            String suivi = MDC.get(FiltreCorrelationId.CLE_MDC);
                            if (suivi != null) {
                                h.set(FiltreCorrelationId.EN_TETE, suivi);
                            }
                        })
                        .exchange((requete, reponse) -> {
                            int statut = reponse.getStatusCode().value();
                            if (statut == 200) {
                                return true;
                            }
                            if (statut == 401 || statut == 403 || statut == 404) {
                                return false;
                            }
                            if (reponse.getStatusCode().is5xxServerError()) {
                                throw new ResourceAccessException("Patients a répondu " + statut);
                            }
                            throw new FauteMetier("DONNEES_INVALIDES", "Réponse inattendue du service Patients : " + statut + ".");
                        });
            } catch (ResourceAccessException e) {
                LOG.warn("Service Patients injoignable (essai {}) : {}", essai, e.getMessage());
                if (essai == 2) {
                    throw new FauteMetier("SERVICE_INDISPONIBLE", "Le service Patients ne répond pas.");
                }
            }
        }
    }
}
