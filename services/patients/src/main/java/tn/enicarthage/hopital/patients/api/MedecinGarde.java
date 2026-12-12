package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** Médecin de garde pour l'orchestrateur (PAT-11, PAT-12). */
public record MedecinGarde(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String telephone) {
}
