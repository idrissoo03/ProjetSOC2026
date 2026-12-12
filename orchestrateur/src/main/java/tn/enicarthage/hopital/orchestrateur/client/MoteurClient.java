package tn.enicarthage.hopital.orchestrateur.client;

import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tn.enicarthage.hopital.orchestrateur.config.AppelsInternes;
import tn.enicarthage.hopital.orchestrateur.domaine.EvaluationMoteur;
import tn.enicarthage.hopital.orchestrateur.domaine.Mesure;

/** Moteur de priorisation en REST (MOTEUR_URL, contrat contracts/openapi/moteur.yaml). */
@Component
public class MoteurClient {
    static final String SERVICE = "Moteur";

    /** Corps de POST /evaluations (schéma EvaluationRequete). */
    record EvaluationRequete(String capteurId, Instant horodatage, Mesure mesure, List<Integer> scoresPrecedents) {}

    private final RestClient client;

    public MoteurClient(RestClient.Builder builder, @Value("${orchestrateur.moteur-url}") String url) {
        this.client = AppelsInternes.restClient(builder, url);
    }

    /**
     * Score, niveau, explication et recommandation d'une mesure. {@code scoresPrecedents} : les deux
     * derniers scores du patient, du plus ancien au plus récent (TRI-04). 400 : DONNEES_INVALIDES.
     * Un POST, mais un calcul sans effet : traité comme une lecture, donc réessayé une fois.
     */
    public EvaluationMoteur evaluer(String capteurId, Instant horodatage, Mesure mesure, List<Integer> scoresPrecedents) {
        EvaluationRequete requete = new EvaluationRequete(capteurId, horodatage, mesure, scoresPrecedents);
        return AppelsInternes.lire(SERVICE, "evaluer", () -> {
            try {
                return client.post().uri("/evaluations").contentType(MediaType.APPLICATION_JSON).body(requete)
                        .retrieve().body(EvaluationMoteur.class);
            } catch (HttpClientErrorException e) {
                throw ErreursRest.metier(e, "DONNEES_INVALIDES");
            }
        }, ErreursRest::panne);
    }
}
