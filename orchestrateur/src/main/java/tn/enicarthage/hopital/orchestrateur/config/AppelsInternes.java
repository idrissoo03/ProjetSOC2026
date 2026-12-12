package tn.enicarthage.hopital.orchestrateur.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.client.RestClient;
import tn.enicarthage.hopital.orchestrateur.domaine.ServiceIndisponibleException;

/**
 * Règle des appels internes (phase 2 section 11, ORC-05 et ORC-06) : 2 secondes au plus, X-Correlation-Id
 * transmis à chaque appel, SERVICE_INDISPONIBLE quand le service ne répond pas. Le nouvel essai unique est
 * réservé aux lectures ({@link #lire}) ; une écriture ({@link #ecrire}) n'est jamais rejouée, car une
 * écriture réussie dont seule la réponse s'est perdue serait mal interprétée au second essai
 * (voir « Choix techniques » dans le README).
 */
public final class AppelsInternes {

    public static final Duration DELAI = Duration.ofSeconds(2);
    /** Essais d'une lecture : le premier et un seul nouvel essai. */
    public static final int ESSAIS_LECTURE = 2;

    private static final Logger LOG = LoggerFactory.getLogger(AppelsInternes.class);

    private AppelsInternes() {
    }

    /**
     * Lecture sans effet (requête, GET, calcul du moteur, ProposerPremierCreneau) : exécutée une seconde
     * fois si elle a échoué sur une panne (réseau, délai dépassé, 5xx), jamais sur un refus métier.
     */
    public static <T> T lire(String service, String operation, Supplier<T> appel, Predicate<Throwable> panne) {
        return executer(service, operation, appel, panne, ESSAIS_LECTURE);
    }

    /** Écriture (mutation GraphQL, CreerRendezVous, POST) : un seul essai, jamais rejouée. */
    public static <T> T ecrire(String service, String operation, Supplier<T> appel, Predicate<Throwable> panne) {
        return executer(service, operation, appel, panne, 1);
    }

    /**
     * Hors requête entrante (tâche planifiée), un identifiant de suivi est créé pour la durée de l'appel :
     * les essais et leurs lignes de journal portent le même.
     */
    private static <T> T executer(String service, String operation, Supplier<T> appel, Predicate<Throwable> panne,
                                  int essais) {
        boolean cree = MDC.get(FiltreCorrelationId.CLE_MDC) == null;
        if (cree) {
            MDC.put(FiltreCorrelationId.CLE_MDC, UUID.randomUUID().toString());
        }
        try {
            RuntimeException derniere = null;
            for (int essai = 1; essai <= essais; essai++) {
                try {
                    return appel.get();
                } catch (RuntimeException e) {
                    if (!panne.test(e)) {
                        throw e;
                    }
                    derniere = e;
                    LOG.warn("{} : {} a échoué (essai {}/{}) : {}", service, operation, essai, essais, cause(e));
                }
            }
            if (essais == 1) {
                LOG.error("{} indisponible : écriture {} non rejouée (correlationId {}).", service, operation,
                        MDC.get(FiltreCorrelationId.CLE_MDC));
            } else {
                LOG.error("{} indisponible : {} abandonné après {} essais.", service, operation, essais);
            }
            throw new ServiceIndisponibleException(service, derniere);
        } finally {
            if (cree) {
                MDC.remove(FiltreCorrelationId.CLE_MDC);
            }
        }
    }

    /** Identifiant de suivi de l'appel en cours (posé par FiltreCorrelationId, lire ou ecrire). */
    public static String correlationId() {
        String id = MDC.get(FiltreCorrelationId.CLE_MDC);
        return id != null ? id : UUID.randomUUID().toString();
    }

    /** Vrai si une cause de la chaîne est une erreur d'entrée-sortie ou un délai dépassé. */
    public static boolean causeReseau(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof IOException || t instanceof TimeoutException) {
                return true;
            }
        }
        return false;
    }

    /** Client REST : 2 s pour se connecter et 2 s pour la réponse, X-Correlation-Id ajouté. */
    public static RestClient restClient(RestClient.Builder builder, String url) {
        JdkClientHttpRequestFactory fabrique = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(DELAI).build());
        fabrique.setReadTimeout(DELAI);
        return builder.baseUrl(url).requestFactory(fabrique)
                .messageConverters(convertisseurs -> convertisseurs.replaceAll(c -> c instanceof MappingJackson2HttpMessageConverter j
                        ? new MappingJackson2HttpMessageConverter(datesIso(j.getObjectMapper().copy())) : c))
                .requestInterceptor((requete, corps, execution) -> {
                    requete.getHeaders().set(FiltreCorrelationId.EN_TETE, correlationId());
                    return execution.execute(requete, corps);
                })
                .build();
    }

    /** Dates en ISO 8601 (phase 2 section 11), quelle que soit la configuration Jackson reçue. */
    public static ObjectMapper datesIso(ObjectMapper json) {
        return json.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    /** ObjectMapper des appels internes : modules connus (dates Java) et dates en ISO 8601. */
    public static ObjectMapper json() {
        return datesIso(Jackson2ObjectMapperBuilder.json().build());
    }

    private static String cause(Throwable e) {
        Throwable c = e;
        while (c.getCause() != null && c.getCause() != c) {
            c = c.getCause();
        }
        return c.getClass().getSimpleName() + (c.getMessage() == null ? "" : " : " + c.getMessage());
    }
}
