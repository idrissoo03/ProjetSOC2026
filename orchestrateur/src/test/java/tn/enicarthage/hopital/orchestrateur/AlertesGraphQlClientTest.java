package tn.enicarthage.hopital.orchestrateur;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import graphql.ExecutionInput;
import graphql.GraphQL;
import graphql.GraphqlErrorBuilder;
import graphql.execution.DataFetcherResult;
import graphql.schema.Coercing;
import graphql.schema.DataFetcher;
import graphql.schema.GraphQLScalarType;
import graphql.schema.idl.RuntimeWiring;
import graphql.schema.idl.SchemaGenerator;
import graphql.schema.idl.SchemaParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.web.reactive.function.client.WebClient;
import tn.enicarthage.hopital.orchestrateur.FauxServeur.Reponse;
import tn.enicarthage.hopital.orchestrateur.client.AlertesGraphQlClient;
import tn.enicarthage.hopital.orchestrateur.domaine.*;

/**
 * Contrat GraphQL d'Alertes (phase 2 section 7). Le faux service exécute le vrai schéma
 * contracts/graphql/alertes.graphqls avec graphql-java : un nom d'opération, un argument ou un champ
 * d'entrée qui s'écarte du contrat revient en erreur de validation et fait échouer le test.
 */
class AlertesGraphQlClientTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final UUID PATIENT = UUID.fromString("a0000000-0000-4000-8000-000000000001");
    private static final UUID MEDECIN = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID ALERTE = UUID.fromString("b0000000-0000-4000-8000-000000000001");

    private final FauxServeur serveur = new FauxServeur();
    private final AlertesGraphQlClient client = new AlertesGraphQlClient(WebClient.builder(), serveur.url() + "/graphql");
    /** Champs reçus par le faux service : nom du champ racine vers ses arguments. */
    private final Map<String, Map<String, Object>> arguments = new HashMap<>();
    /** Ce que renvoie le faux service pour creerAlerte et escaladerAlerte. */
    private volatile boolean creerAlerteNull;
    private volatile boolean palierDejaAtteint;

    private final GraphQL alertes = construireAlertes();

    AlertesGraphQlClientTest() {
        serveur.reponse = this::executer;
    }

    @AfterEach
    void fermer() {
        serveur.close();
        MDC.clear();
    }

    @Test
    void enregistrerEvaluationEnvoieUneEvaluationEntreeConformeAuContrat() {
        MDC.put("correlationId", "corr-gql-1");
        Evaluation e = client.enregistrerEvaluation(new EvaluationEntree(PATIENT, MEDECIN, Instant.parse("2026-11-29T10:15:00Z"),
                List.of(new PointsConstante("saturation", 93, 2)), 9, Niveau.CRITIQUE, true, "Score 9"));

        assertThat(e.niveau()).isEqualTo(Niveau.CRITIQUE);
        assertThat(e.details()).singleElement().satisfies(p -> assertThat(p.points()).isEqualTo(2));
        assertThat(arguments.get("enregistrerEvaluation")).extractingByKey("entree").asInstanceOf(
                org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .containsEntry("patientId", PATIENT.toString())
                .containsEntry("horodatage", "2026-11-29T10:15:00Z")
                .containsEntry("niveau", "CRITIQUE");
        assertThat(serveur.recues).singleElement().satisfies(r -> {
            assertThat(r.chemin()).isEqualTo("/graphql");
            assertThat(r.correlationId()).isEqualTo("corr-gql-1");
        });
    }

    @Test
    void creerAlerteRenvoieLAlerteOuVideQuandAlertesRenvoieNull() {
        UUID evaluation = UUID.randomUUID();
        assertThat(client.creerAlerte(evaluation)).hasValueSatisfying(a -> {
            assertThat(a.id()).isEqualTo(ALERTE);
            assertThat(a.statut()).isEqualTo(StatutAlerte.OUVERTE);
        });
        assertThat(arguments.get("creerAlerte")).containsEntry("evaluationId", evaluation.toString());

        creerAlerteNull = true;
        assertThat(client.creerAlerte(evaluation)).isEmpty();
        assertThat(serveur.recues).hasSize(2);
    }

    @Test
    void escaladerAlerteTraduitPalierDejaAtteintSansNouvelEssai() {
        assertThat(client.escaladerAlerte(ALERTE, 1).palier()).isEqualTo(1);
        assertThat(arguments.get("escaladerAlerte")).containsEntry("id", ALERTE.toString()).containsEntry("palier", 1);

        palierDejaAtteint = true;
        assertThatThrownBy(() -> client.escaladerAlerte(ALERTE, 1))
                .isInstanceOf(MetierException.class)
                .hasMessage("Ce palier a déjà été exécuté.")
                .extracting(e -> ((MetierException) e).code()).isEqualTo("PALIER_DEJA_ATTEINT");
        assertThat(serveur.recues).hasSize(2);
    }

    @Test
    void deciderAlerteAvecEtSansCommentaire() {
        client.deciderAlerte(ALERTE, DecisionAlerte.AMBULANCE_DEMANDEE, "Ambulance envoyée");
        assertThat(arguments.get("deciderAlerte")).containsEntry("decision", "AMBULANCE_DEMANDEE")
                .containsEntry("commentaire", "Ambulance envoyée");
        assertThat(client.deciderAlerte(ALERTE, DecisionAlerte.FAUSSE_ALERTE, null).statut()).isEqualTo(StatutAlerte.DECIDEE);
    }

    @Test
    void recommandationEnregistreeEtAcceptee() {
        Recommandation r = client.enregistrerRecommandation(new RecommandationEntree(PATIENT, MEDECIN, UUID.randomUUID(),
                24, FormeRendezVous.PRESENTIEL, "Niveau urgent", Instant.parse("2026-12-07T08:00:00Z")));
        assertThat(r.statut()).isEqualTo(StatutRecommandation.PROPOSEE);
        assertThat(arguments.get("enregistrerRecommandation")).extractingByKey("entree").asInstanceOf(
                org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .containsEntry("forme", "PRESENTIEL").containsEntry("creneauProposeDebut", "2026-12-07T08:00:00Z");

        UUID rdv = UUID.randomUUID();
        assertThat(client.accepterRecommandation(r.id(), rdv).statut()).isEqualTo(StatutRecommandation.ACCEPTEE);
        assertThat(arguments.get("accepterRecommandation")).containsEntry("rendezVousId", rdv.toString());
    }

    @Test
    void enregistrerNotificationEtRequeteAlertes() {
        Notification n = client.enregistrerNotification(new NotificationEntree(ALERTE, TypeDestinataire.MEDECIN,
                "+21620000001", TypeNotification.ALERTE_MEDECIN, "Alerte critique", StatutNotification.ENVOYE));
        assertThat(n.type()).isEqualTo(TypeNotification.ALERTE_MEDECIN);

        assertThat(client.alertes(MEDECIN, StatutAlerte.OUVERTE)).singleElement()
                .satisfies(a -> assertThat(a.niveau()).isEqualTo(Niveau.CRITIQUE));
        assertThat(arguments.get("alertes")).containsEntry("medecinId", MEDECIN.toString()).containsEntry("statut", "OUVERTE");

        assertThat(client.alertes(MEDECIN, null)).hasSize(1);
        assertThat(arguments.get("alertes").get("statut")).isNull();
    }

    // --- Choix technique : une écriture n'est jamais rejouée, une lecture l'est une fois ---

    @Test
    void uneMutationEnEchecNEstPasRejoueeEtEstJournaliseeAvecLIdentifiant() {
        var journal = new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>();
        var logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(
                tn.enicarthage.hopital.orchestrateur.config.AppelsInternes.class);
        journal.start();
        logger.addAppender(journal);
        try {
            MDC.put("correlationId", "corr-ecriture-5");
            serveur.reponse = r -> Reponse.json(503, "{}");

            assertThatThrownBy(() -> client.creerAlerte(UUID.randomUUID()))
                    .isInstanceOf(ServiceIndisponibleException.class)
                    .hasMessageContaining("Alertes")
                    .extracting(e -> ((MetierException) e).code()).isEqualTo("SERVICE_INDISPONIBLE");

            assertThat(serveur.recues).singleElement()
                    .satisfies(r -> assertThat(r.correlationId()).isEqualTo("corr-ecriture-5"));
            assertThat(journal.list).filteredOn(e -> e.getLevel() == ch.qos.logback.classic.Level.ERROR).singleElement()
                    .satisfies(e -> {
                        assertThat(e.getFormattedMessage()).contains("creerAlerte non rejouée", "corr-ecriture-5");
                        assertThat(e.getMDCPropertyMap()).containsEntry("correlationId", "corr-ecriture-5");
                    });
        } finally {
            logger.detachAppender(journal);
        }
    }

    @Test
    void uneMutationTropLenteNEstPasRejouee() {
        serveur.reponse = r -> Reponse.lente(3_000);
        long debut = System.nanoTime();
        assertThatThrownBy(() -> client.escaladerAlerte(ALERTE, 1)).isInstanceOf(ServiceIndisponibleException.class);
        assertThat(System.nanoTime() - debut).isLessThan(2_900_000_000L);
        assertThat(serveur.recues).hasSize(1);
    }

    @Test
    void laRequeteAlertesEn503EstReessayeeUneFois() {
        serveur.reponse = r -> Reponse.json(503, "{}");
        assertThatThrownBy(() -> client.alertes(MEDECIN, StatutAlerte.OUVERTE))
                .isInstanceOf(ServiceIndisponibleException.class);
        assertThat(serveur.recues).hasSize(2);
    }

    @Test
    void alertesTropLentInterrompuApresDeuxSecondes() {
        serveur.reponse = r -> Reponse.lente(3_000);
        long debut = System.nanoTime();
        assertThatThrownBy(() -> client.alertes(MEDECIN, null)).isInstanceOf(ServiceIndisponibleException.class);
        assertThat(System.nanoTime() - debut).isLessThan(5_900_000_000L);
        assertThat(serveur.recues).hasSize(2);
    }

    // --- Faux service Alertes : le schéma du contrat exécuté par graphql-java ---

    private Reponse executer(FauxServeur.Requete requete) {
        try {
            Map<String, Object> corps = JSON.readValue(requete.corps(), new TypeReference<>() {});
            @SuppressWarnings("unchecked")
            Map<String, Object> variables = corps.get("variables") == null ? Map.of() : (Map<String, Object>) corps.get("variables");
            var resultat = alertes.execute(ExecutionInput.newExecutionInput()
                    .query((String) corps.get("query")).variables(variables).build());
            return Reponse.json(200, JSON.writeValueAsString(resultat.toSpecification()));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private GraphQL construireAlertes() {
        try {
            var registre = new SchemaParser().parse(Files.readString(Path.of("../contracts/graphql/alertes.graphqls")));
            Coercing<Object, Object> texte = new Coercing<>() {
                @Override
                public Object serialize(Object valeur) {
                    return valeur.toString();
                }

                @Override
                public Object parseValue(Object valeur) {
                    Instant.parse(valeur.toString()); // refuse une date hors ISO 8601
                    return valeur.toString();
                }

                @Override
                public Object parseLiteral(Object valeur) {
                    return ((graphql.language.StringValue) valeur).getValue();
                }
            };
            RuntimeWiring cablage = RuntimeWiring.newRuntimeWiring()
                    .scalar(GraphQLScalarType.newScalar().name("DateTime").coercing(texte).build())
                    .type("Mutation", t -> t
                            .dataFetcher("enregistrerEvaluation", enregistrer("enregistrerEvaluation", evaluation()))
                            .dataFetcher("creerAlerte", env -> {
                                arguments.put("creerAlerte", env.getArguments());
                                return creerAlerteNull ? null : alerte(0, "OUVERTE");
                            })
                            .dataFetcher("escaladerAlerte", env -> {
                                arguments.put("escaladerAlerte", env.getArguments());
                                if (palierDejaAtteint) {
                                    return DataFetcherResult.newResult().error(GraphqlErrorBuilder.newError(env)
                                            .message("Ce palier a déjà été exécuté.")
                                            .extensions(Map.of("code", "PALIER_DEJA_ATTEINT")).build()).build();
                                }
                                return alerte((Integer) env.getArgument("palier"), "OUVERTE");
                            })
                            .dataFetcher("deciderAlerte", enregistrer("deciderAlerte", alerte(0, "DECIDEE")))
                            .dataFetcher("enregistrerRecommandation", enregistrer("enregistrerRecommandation", recommandation("PROPOSEE")))
                            .dataFetcher("accepterRecommandation", enregistrer("accepterRecommandation", recommandation("ACCEPTEE")))
                            .dataFetcher("enregistrerNotification", enregistrer("enregistrerNotification", Map.of(
                                    "id", UUID.randomUUID().toString(), "alerteId", ALERTE.toString(), "destinataire", "MEDECIN",
                                    "telephone", "+21620000001", "type", "ALERTE_MEDECIN", "contenu", "Alerte critique",
                                    "statut", "ENVOYE", "envoyeLe", "2026-11-29T10:15:03Z"))))
                    .type("Query", t -> t.dataFetcher("alertes", enregistrer("alertes", List.of(alerte(0, "OUVERTE")))))
                    .build();
            return GraphQL.newGraphQL(new SchemaGenerator().makeExecutableSchema(registre, cablage)).build();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private DataFetcher<Object> enregistrer(String champ, Object resultat) {
        return env -> {
            arguments.put(champ, env.getArguments());
            return resultat;
        };
    }

    private static Map<String, Object> evaluation() {
        return Map.of("id", UUID.randomUUID().toString(), "patientId", PATIENT.toString(), "horodatage", "2026-11-29T10:15:00Z",
                "details", List.of(Map.of("constante", "saturation", "valeur", 93.0, "points", 2)),
                "scoreTotal", 9, "niveau", "CRITIQUE", "aggravation", true, "explication", "Score 9");
    }

    private static Map<String, Object> alerte(int palier, String statut) {
        Map<String, Object> a = new HashMap<>(Map.of("id", ALERTE.toString(), "patientId", PATIENT.toString(),
                "medecinId", MEDECIN.toString(),
                "niveau", "CRITIQUE", "statut", statut, "creeLe", "2026-11-29T10:15:01Z", "palier", palier));
        if (palier > 0) {
            a.put("palierLe", "2026-11-29T10:20:01Z");
            a.put("transmiseGardeLe", "2026-11-29T10:20:01Z");
        }
        return a;
    }

    private static Map<String, Object> recommandation(String statut) {
        return Map.of("id", "c0000000-0000-4000-8000-000000000001", "patientId", PATIENT.toString(), "delaiMaxHeures", 24,
                "forme", "PRESENTIEL", "motif", "Niveau urgent", "statut", statut);
    }
}
