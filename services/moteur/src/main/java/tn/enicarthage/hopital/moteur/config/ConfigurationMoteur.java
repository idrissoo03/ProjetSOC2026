package tn.enicarthage.hopital.moteur.config;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import tn.enicarthage.hopital.moteur.domaine.Constante;
import tn.enicarthage.hopital.moteur.domaine.Niveau;
import tn.enicarthage.hopital.moteur.domaine.Palier;
import tn.enicarthage.hopital.moteur.domaine.Recommandation;

/**
 * Seuils et recommandations lus dans {@code seuils.yml} (TRI-09).
 * Vérifiés au démarrage : un fichier incomplet empêche le service de démarrer.
 */
@ConfigurationProperties(prefix = "moteur")
@Schema(name = "Configuration")
public record ConfigurationMoteur(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        Map<String, List<Palier>> seuils,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        Map<Niveau, Recommandation> recommandations) {

    public ConfigurationMoteur {
        if (seuils == null || recommandations == null) {
            throw new IllegalStateException("Configuration du moteur absente (moteur.seuils, moteur.recommandations).");
        }
        for (Constante constante : Constante.values()) {
            List<Palier> paliers = seuils.get(constante.cle());
            if (paliers == null || paliers.isEmpty()) {
                throw new IllegalStateException("Aucun seuil pour " + constante.cle() + ".");
            }
            if (paliers.get(paliers.size() - 1).max() != null) {
                throw new IllegalStateException("Le dernier palier de " + constante.cle() + " ne doit pas avoir de max.");
            }
        }
        for (Niveau niveau : List.of(Niveau.CRITIQUE, Niveau.URGENT, Niveau.A_SURVEILLER)) {
            if (!recommandations.containsKey(niveau)) {
                throw new IllegalStateException("Aucune recommandation pour le niveau " + niveau + ".");
            }
        }
    }

    public List<Palier> paliers(Constante constante) {
        return seuils.get(constante.cle());
    }
}
