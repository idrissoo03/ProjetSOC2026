package tn.enicarthage.hopital.alertes.config;

import java.util.UUID;
import org.springframework.graphql.server.WebGraphQlInterceptor;
import org.springframework.graphql.server.WebGraphQlRequest;
import org.springframework.graphql.server.WebGraphQlResponse;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tn.enicarthage.hopital.alertes.domaine.Demandeur;

/**
 * Place le médecin appelant (X-Medecin-Id, X-Medecin-Role) dans le contexte GraphQL (ALE-11).
 * Sans X-Medecin-Id, l'appel vient de l'orchestrateur : aucun demandeur n'est placé.
 */
@Component
public class IntercepteurMedecin implements WebGraphQlInterceptor {
    static final String EN_TETE_ID = "X-Medecin-Id";
    static final String EN_TETE_ROLE = "X-Medecin-Role";

    @Override
    public Mono<WebGraphQlResponse> intercept(WebGraphQlRequest requete, Chain chaine) {
        String id = requete.getHeaders().getFirst(EN_TETE_ID);
        if (id != null && !id.isBlank()) {
            // Tout rôle autre que GARDE est traité comme référent : le moins de droits.
            Demandeur demandeur = new Demandeur(uuid(id), "GARDE".equals(requete.getHeaders().getFirst(EN_TETE_ROLE)));
            requete.configureExecutionInput((entree, constructeur) ->
                    constructeur.graphQLContext(contexte -> contexte.put(Demandeur.CLE, demandeur)).build());
        }
        return chaine.next(requete);
    }

    private static UUID uuid(String texte) {
        try {
            return UUID.fromString(texte.strip());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
