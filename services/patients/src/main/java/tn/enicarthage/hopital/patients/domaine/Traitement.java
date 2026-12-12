package tn.enicarthage.hopital.patients.domaine;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.UUID;

/** Traitement saisi par le médecin, pas une prescription (PAT-13, PAT-15). */
public record Traitement(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String medicament,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String dose,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String frequence,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate debut,
        @Schema(nullable = true) LocalDate fin) {
}
