package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** Corps de PUT /patients/{id}/fiche-medicale (PAT-14). */
public record ModificationFicheEntree(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull Boolean aucunChangement,
        @Size(max = 2000) String resume,
        String antecedents,
        String allergies,
        List<@Valid TraitementEntree> traitements,
        UUID alerteId) {}
