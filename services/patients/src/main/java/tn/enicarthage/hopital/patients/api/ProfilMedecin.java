package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import tn.enicarthage.hopital.patients.domaine.Role;

/** Profil d'un médecin (GET /medecins/{id}) : jamais le login ni le mot de passe. */
public record ProfilMedecin(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String prenom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String telephone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Role role) {}
