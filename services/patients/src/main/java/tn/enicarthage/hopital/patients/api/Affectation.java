package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Corps de PUT /patients/{id}/medecin (PAT-05). */
public record Affectation(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull UUID medecinId) {}
