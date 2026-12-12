package tn.enicarthage.hopital.moteur.domaine;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Résultat d'une évaluation (phase 2 section 6). */
public record Evaluation(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "9")
        int scoreTotal,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        Niveau niveau,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                description = "Vrai si les deux scores précédents et le score actuel augmentent strictement (TRI-04).")
        boolean aggravation,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        List<DetailConstante> details,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        String explication,
        Recommandation recommandation) {
}
