package tn.enicarthage.hopital.moteur.domaine;

import io.swagger.v3.oas.annotations.media.Schema;

/** Recommandation de prise en charge (TRI-06) ; absente pour un patient stable. */
@Schema(nullable = true, description = "null pour le niveau STABLE sans aggravation.")
public record Recommandation(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "0")
        int delaiMaxHeures,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        Forme forme,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Contact immédiat ou ambulance")
        String motif) {
}
