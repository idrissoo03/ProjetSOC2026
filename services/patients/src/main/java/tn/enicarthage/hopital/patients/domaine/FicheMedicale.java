package tn.enicarthage.hopital.patients.domaine;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/** Traitements, antécédents et allergies d'un patient (PAT-13). */
@Schema(description = "Informations saisies, pas des ordonnances (PAT-15).")
public record FicheMedicale(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<Traitement> traitements,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String antecedents,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String allergies,
        @Schema(nullable = true) Instant misAJourLe) {
}
