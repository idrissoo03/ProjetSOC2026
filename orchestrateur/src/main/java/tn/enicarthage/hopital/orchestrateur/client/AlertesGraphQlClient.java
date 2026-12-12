package tn.enicarthage.hopital.orchestrateur.client;

import java.net.http.HttpClient;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.graphql.ResponseError;
import org.springframework.graphql.client.FieldAccessException;
import org.springframework.graphql.client.HttpGraphQlClient;
import org.springframework.http.client.reactive.JdkClientHttpConnector;
import org.springframework.http.codec.json.Jackson2JsonDecoder;
import org.springframework.http.codec.json.Jackson2JsonEncoder;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import tn.enicarthage.hopital.orchestrateur.config.AppelsInternes;
import tn.enicarthage.hopital.orchestrateur.config.FiltreCorrelationId;
import tn.enicarthage.hopital.orchestrateur.domaine.*;

/**
 * Alertes en GraphQL sur HTTP (ALERTES_URL, contrat contracts/graphql/alertes.graphqls). L'orchestrateur
 * appelle sans X-Medecin-Id : Alertes le traite comme un appel interne autorisé (ALE-11).
 * Une erreur GraphQL devient une MetierException avec le code des extensions (PALIER_DEJA_ATTEINT…).
 */
@Component
@Profile("!mock")
public class AlertesGraphQlClient implements AlertesClient {
    static final String SERVICE = "Alertes";

    static final String EVALUATION = "id patientId horodatage details { constante valeur points } scoreTotal niveau aggravation explication";
    static final String ALERTE = "id patientId medecinId niveau statut creeLe decision decisionLe palier palierLe transmiseGardeLe pauseJusqua";
    static final String RECOMMANDATION = "id patientId delaiMaxHeures forme motif creneauProposeDebut statut rendezVousId";
    static final String NOTIFICATION = "id alerteId destinataire telephone type contenu statut envoyeLe";

    private final HttpGraphQlClient graphql;

    public AlertesGraphQlClient(WebClient.Builder builder, @Value("${orchestrateur.alertes-url}") String url) {
        JdkClientHttpConnector connecteur = new JdkClientHttpConnector(
                HttpClient.newBuilder().connectTimeout(AppelsInternes.DELAI).build());
        var json = AppelsInternes.json();
        WebClient web = builder.clone().clientConnector(connecteur).baseUrl(url)
                .codecs(c -> {
                    c.defaultCodecs().jackson2JsonEncoder(new Jackson2JsonEncoder(json));
                    c.defaultCodecs().jackson2JsonDecoder(new Jackson2JsonDecoder(json));
                })
                .build();
        this.graphql = HttpGraphQlClient.builder(web).build();
    }

    @Override
    public Evaluation enregistrerEvaluation(EvaluationEntree entree) {
        return obligatoire(executer("enregistrerEvaluation",
                "mutation EnregistrerEvaluation($entree: EvaluationEntree!) { enregistrerEvaluation(entree: $entree) { "
                        + EVALUATION + " } }", Map.of("entree", entree), Evaluation.class));
    }

    @Override
    public Optional<Alerte> creerAlerte(UUID evaluationId) {
        return Optional.ofNullable(executer("creerAlerte",
                "mutation CreerAlerte($evaluationId: ID!) { creerAlerte(evaluationId: $evaluationId) { " + ALERTE + " } }",
                Map.of("evaluationId", evaluationId), Alerte.class));
    }

    @Override
    public Alerte escaladerAlerte(UUID id, int palier) {
        return obligatoire(executer("escaladerAlerte",
                "mutation EscaladerAlerte($id: ID!, $palier: Int!) { escaladerAlerte(id: $id, palier: $palier) { "
                        + ALERTE + " } }", Map.of("id", id, "palier", palier), Alerte.class));
    }

    @Override
    public Alerte deciderAlerte(UUID id, DecisionAlerte decision, String commentaire) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("id", id);
        variables.put("decision", decision);
        variables.put("commentaire", commentaire);
        return obligatoire(executer("deciderAlerte",
                "mutation DeciderAlerte($id: ID!, $decision: DecisionAlerte!, $commentaire: String) { "
                        + "deciderAlerte(id: $id, decision: $decision, commentaire: $commentaire) { " + ALERTE + " } }",
                variables, Alerte.class));
    }

    @Override
    public Recommandation enregistrerRecommandation(RecommandationEntree entree) {
        return obligatoire(executer("enregistrerRecommandation",
                "mutation EnregistrerRecommandation($entree: RecommandationEntree!) { "
                        + "enregistrerRecommandation(entree: $entree) { " + RECOMMANDATION + " } }",
                Map.of("entree", entree), Recommandation.class));
    }

    @Override
    public Recommandation accepterRecommandation(UUID id, UUID rendezVousId) {
        return obligatoire(executer("accepterRecommandation",
                "mutation AccepterRecommandation($id: ID!, $rendezVousId: ID!) { "
                        + "accepterRecommandation(id: $id, rendezVousId: $rendezVousId) { " + RECOMMANDATION + " } }",
                Map.of("id", id, "rendezVousId", rendezVousId), Recommandation.class));
    }

    @Override
    public Recommandation refuserRecommandation(UUID id) {
        return obligatoire(executer("refuserRecommandation",
                "mutation RefuserRecommandation($id: ID!) { refuserRecommandation(id: $id) { " + RECOMMANDATION + " } }",
                Map.of("id", id), Recommandation.class));
    }

    @Override
    public Alerte suspendreEscalade(UUID id) {
        return obligatoire(executer("suspendreEscalade",
                "mutation SuspendreEscalade($id: ID!) { suspendreEscalade(id: $id) { " + ALERTE + " } }",
                Map.of("id", id), Alerte.class));
    }

    @Override
    public Alerte enregistrerCompteRendu(UUID id, boolean aucunChangement, String resume) {
        Map<String, Object> entree = new HashMap<>();
        entree.put("aucunChangement", aucunChangement);
        entree.put("resume", resume);
        return obligatoire(executer("enregistrerCompteRendu",
                "mutation EnregistrerCompteRendu($id: ID!, $entree: CompteRenduEntree!) { "
                        + "enregistrerCompteRendu(id: $id, entree: $entree) { " + ALERTE + " } }",
                Map.of("id", id, "entree", entree), Alerte.class));
    }

    @Override
    public Alerte cloturerAlerte(UUID id) {
        return obligatoire(executer("cloturerAlerte",
                "mutation CloturerAlerte($id: ID!) { cloturerAlerte(id: $id) { " + ALERTE + " } }",
                Map.of("id", id), Alerte.class));
    }

    @Override
    public Optional<Evaluation> derniereEvaluation(UUID patientId) {
        return AppelsInternes.lire(SERVICE, "evaluations", () -> traduire(() -> avecSuivi()
                .document("query DerniereEvaluation($patientId: ID!) { evaluations(patientId: $patientId, limite: 1) { "
                        + EVALUATION + " } }")
                .variables(Map.of("patientId", patientId))
                .retrieve("evaluations").toEntityList(Evaluation.class)
                .timeout(AppelsInternes.DELAI)
                .block()), AlertesGraphQlClient::panne).stream().findFirst();
    }

    @Override
    public Optional<Alerte> alerte(UUID id) {
        return lireUne("alerte", "query Alerte($id: ID!) { alerte(id: $id) { " + ALERTE + " } }", id, Alerte.class);
    }

    @Override
    public Optional<Recommandation> recommandation(UUID id) {
        return lireUne("recommandation", "query Recommandation($id: ID!) { recommandation(id: $id) { "
                + RECOMMANDATION + " } }", id, Recommandation.class);
    }

    /** Query d'un seul objet (lecture, réessayée une fois) ; null dans la réponse donne vide. */
    private <T> Optional<T> lireUne(String champ, String document, UUID id, Class<T> type) {
        return AppelsInternes.lire(SERVICE, champ, () -> traduire(() -> avecSuivi()
                .document(document)
                .variables(Map.of("id", id))
                .retrieve(champ).toEntity(type)
                .timeout(AppelsInternes.DELAI)
                .blockOptional()), AlertesGraphQlClient::panne);
    }

    @Override
    public boolean ambulanceDemandee(UUID alerteId) {
        return AppelsInternes.lire(SERVICE, "notifications", () -> traduire(() -> avecSuivi()
                .document("query Journal($id: ID!) { notifications(alerteId: $id) { " + NOTIFICATION + " } }")
                .variables(Map.of("id", alerteId))
                .retrieve("notifications").toEntityList(Notification.class)
                .timeout(AppelsInternes.DELAI)
                .block()), AlertesGraphQlClient::panne)
                .stream().anyMatch(n -> n.type() == tn.enicarthage.hopital.orchestrateur.domaine.TypeNotification.AMBULANCE
                        && n.statut() == tn.enicarthage.hopital.orchestrateur.domaine.StatutNotification.ENVOYE);
    }

    @Override
    public Notification enregistrerNotification(NotificationEntree entree) {
        return obligatoire(executer("enregistrerNotification",
                "mutation EnregistrerNotification($entree: NotificationEntree!) { "
                        + "enregistrerNotification(entree: $entree) { " + NOTIFICATION + " } }",
                Map.of("entree", entree), Notification.class));
    }

    @Override
    public List<Alerte> alertes(UUID medecinId, StatutAlerte statut) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("medecinId", medecinId);
        variables.put("statut", statut);
        return AppelsInternes.lire(SERVICE, "alertes", () -> traduire(() -> avecSuivi()
                .document("query Alertes($medecinId: ID, $statut: StatutAlerte) { "
                        + "alertes(medecinId: $medecinId, statut: $statut) { " + ALERTE + " } }")
                .variables(variables)
                .retrieve("alertes").toEntityList(Alerte.class)
                .timeout(AppelsInternes.DELAI)
                .block()), AlertesGraphQlClient::panne);
    }

    /**
     * Une mutation à champ unique, jamais rejouée ; null si le champ est null sans erreur (creerAlerte, ALE-03).
     */
    private <T> T executer(String champ, String document, Map<String, Object> variables, Class<T> type) {
        return AppelsInternes.ecrire(SERVICE, champ, () -> traduire(() -> avecSuivi()
                .document(document)
                .variables(variables)
                .retrieve(champ).toEntity(type)
                .timeout(AppelsInternes.DELAI)
                .block()), AlertesGraphQlClient::panne);
    }

    /** Le client avec l'en-tête X-Correlation-Id de l'appel en cours. */
    private HttpGraphQlClient avecSuivi() {
        return graphql.mutate().header(FiltreCorrelationId.EN_TETE, AppelsInternes.correlationId()).build();
    }

    private static <T> T traduire(java.util.function.Supplier<T> appel) {
        try {
            return appel.get();
        } catch (FieldAccessException e) {
            List<ResponseError> erreurs = e.getResponse().getErrors();
            if (erreurs.isEmpty()) {
                throw new MetierException("DONNEES_INVALIDES", e.getMessage());
            }
            ResponseError erreur = erreurs.get(0);
            Object code = erreur.getExtensions().get("code");
            throw new MetierException(code != null ? code.toString() : "DONNEES_INVALIDES", erreur.getMessage());
        }
    }

    private static <T> T obligatoire(T valeur) {
        if (valeur == null) {
            throw new MetierException("DONNEES_INVALIDES", "Réponse vide d'Alertes.");
        }
        return valeur;
    }

    /** Panne à réessayer : réseau, délai dépassé ou HTTP 5xx. Une erreur GraphQL n'en est pas une. */
    static boolean panne(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof WebClientResponseException r && r.getStatusCode().is5xxServerError()) {
                return true;
            }
        }
        return !(e instanceof MetierException) && AppelsInternes.causeReseau(e);
    }
}
