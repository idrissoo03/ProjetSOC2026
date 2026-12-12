package tn.enicarthage.hopital.gateway.api;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;
import tn.enicarthage.hopital.gateway.config.Erreur;
import tn.enicarthage.hopital.gateway.config.Jetons;

@RestController
public class ConnexionController {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(ConnexionController.class);
    public record Identifiants(String login, String motDePasse) {}
    public record Medecin(String id, String nom, String prenom, String role) {}

    private final WebClient patients;
    private final Jetons jetons;

    public ConnexionController(WebClient.Builder constructeur, @Value("${app.patients-url}") String url,
                               Jetons jetons) {
        this.patients = constructeur.baseUrl(url).build();
        this.jetons = jetons;
    }

    @PostMapping("/api/connexion")
    public Mono<ResponseEntity<Object>> connexion(@RequestBody Identifiants identifiants,
            @RequestHeader(value = "X-Correlation-Id", required = false) String recu) {
        String suivi = recu == null || recu.isBlank() ? UUID.randomUUID().toString() : recu;
        return patients.post().uri("/medecins/connexion")
                .header("X-Correlation-Id", suivi)
                .bodyValue(identifiants)
                .retrieve()
                .bodyToMono(Medecin.class)
                .timeout(Duration.ofSeconds(2))
                // Un seul nouvel essai, et seulement si Patients n'a pas répondu ou a échoué (ORC-05) :
                // un refus (4xx) est une réponse définitive.
                .retryWhen(Retry.max(1).filter(ConnexionController::reessayable))
                .map(m -> {
                    LOG.info("Jeton délivré au médecin {}.", m.id());
                    String role = m.role() == null ? "REFERENT" : m.role();
                    Medecin medecin = new Medecin(m.id(), m.nom(), m.prenom(), role);
                    Object corps = Map.of("token", jetons.creer(m.id(), m.nom(), role), "medecin", medecin);
                    return ResponseEntity.ok(corps);
                })
                .onErrorResume(WebClientResponseException.Unauthorized.class, e -> erreur(HttpStatus.UNAUTHORIZED,
                        Erreur.de("NON_AUTHENTIFIE", "Identifiant ou mot de passe incorrect.", suivi)))
                .onErrorResume(WebClientResponseException.BadRequest.class, e -> erreur(HttpStatus.BAD_REQUEST,
                        donneesInvalides(e, suivi)))
                .doOnError(e -> LOG.warn("Connexion refusée ou impossible : {}", e.getMessage()))
                .onErrorResume(e -> erreur(HttpStatus.SERVICE_UNAVAILABLE,
                        Erreur.de("SERVICE_INDISPONIBLE", "Le service Patients ne répond pas.", suivi)));
    }

    static boolean reessayable(Throwable e) {
        return e instanceof WebClientRequestException
                || e instanceof TimeoutException
                || (e instanceof WebClientResponseException r && r.getStatusCode().is5xxServerError());
    }

    /** Reprend le message et les détails de Patients (format commun). */
    @SuppressWarnings("unchecked")
    private static Erreur donneesInvalides(WebClientResponseException e, String suivi) {
        String message = "Champ manquant ou valeur impossible.";
        List<String> details = List.of();
        try {
            Map<String, Object> corps = e.getResponseBodyAs(Map.class);
            if (corps != null && corps.get("message") instanceof String m) {
                message = m;
            }
            if (corps != null && corps.get("details") instanceof List<?> d) {
                details = d.stream().map(String::valueOf).toList();
            }
        } catch (RuntimeException illisible) {
            // corps absent ou non JSON : message générique
        }
        return Erreur.de("DONNEES_INVALIDES", message, details, suivi);
    }

    private static Mono<ResponseEntity<Object>> erreur(HttpStatus statut, Erreur erreur) {
        return Mono.just(ResponseEntity.status(statut).body(erreur));
    }
}
