package tn.enicarthage.hopital.constantes.client;

import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.enicarthage.hopital.constantes.config.ProprietesConstantes;

/**
 * POST /interne/mesures vers l'orchestrateur : 2 secondes au plus, un seul envoi.
 * C'est une écriture : elle n'est jamais rejouée (règle « lectures seulement » du README
 * de l'orchestrateur), car un second envoi après une réponse perdue ferait traiter deux fois
 * la même mesure. Ne lève jamais d'exception : un échec est journalisé avec l'identifiant de
 * suivi, et la mesure reste enregistrée dans la base ; la mesure suivante relance le flux.
 */
@Component
public class ClientOrchestrateur {

    static final Duration DELAI = Duration.ofSeconds(2);

    private static final Logger LOG = LoggerFactory.getLogger(ClientOrchestrateur.class);

    private final RestClient client;

    public ClientOrchestrateur(RestClient.Builder builder, ProprietesConstantes proprietes) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(DELAI).build();
        JdkClientHttpRequestFactory fabrique = new JdkClientHttpRequestFactory(http);
        fabrique.setReadTimeout(DELAI);
        this.client = builder.baseUrl(proprietes.orchestrateurUrl()).requestFactory(fabrique).build();
    }

    /** @return vrai si l'orchestrateur a accepté la mesure */
    public boolean envoyer(MesureEnregistree mesure, String correlationId) {
        try {
            client.post().uri("/interne/mesures")
                    .header("X-Correlation-Id", correlationId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(mesure)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (RestClientException e) {
            LOG.error("Mesure {} enregistrée mais non transmise à l'orchestrateur, sans nouvel essai "
                    + "(correlationId {}) : {}", mesure.mesureId(), correlationId, cause(e));
            return false;
        }
    }

    /** Cause lisible, par exemple « UnknownHostException: orchestrateur ». */
    private static String cause(RestClientException e) {
        Throwable cause = e.getMostSpecificCause();
        String message = cause.getMessage();
        return cause.getClass().getSimpleName() + (message == null ? "" : " : " + message);
    }
}
