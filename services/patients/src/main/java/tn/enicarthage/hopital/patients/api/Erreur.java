package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** Format d'erreur commun (phase 2 section 11). */
public record Erreur(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "DONNEES_INVALIDES")
        String code,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        String message,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        List<String> details,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        String correlationId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        Instant horodatage) {
}
