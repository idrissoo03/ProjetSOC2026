package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/** Traitement ajouté (sans id) ou modifié (avec id) par une mise à jour de la fiche (WEB-16, PAT-13). */
public record TraitementEntree(
        UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 100) String medicament,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 100) String dose,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 100) String frequence,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull LocalDate debut,
        @Schema(nullable = true) LocalDate fin) {}
