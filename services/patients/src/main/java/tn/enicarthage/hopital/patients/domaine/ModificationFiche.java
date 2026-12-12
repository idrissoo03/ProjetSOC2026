package tn.enicarthage.hopital.patients.domaine;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Une modification de la fiche médicale (PAT-14), jamais supprimée. */
public record ModificationFiche(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID patientId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID medecinId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant date,
        String resume,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean aucunChangement,
        UUID alerteId) {}
