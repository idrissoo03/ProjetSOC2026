package tn.enicarthage.hopital.moteur.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import tn.enicarthage.hopital.moteur.domaine.Mesure;

/** Corps de POST /evaluations (phase 2 section 6). */
public record EvaluationRequete(
        @Schema(example = "CAP-001")
        String capteurId,
        @Schema(example = "2026-11-29T10:15:00Z")
        Instant horodatage,
        @NotNull(message = "est obligatoire") @Valid
        Mesure mesure,
        @Size(max = 2, message = "contient au plus les deux derniers scores")
        @Schema(description = "Les deux derniers scores du patient, du plus ancien au plus récent (TRI-04).",
                example = "[6, 7]")
        List<@NotNull(message = "est obligatoire") @PositiveOrZero(message = "doit être positif") Integer> scoresPrecedents) {
}
