package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/** Corps de POST /medecins/connexion (PAT-08). */
public record Connexion(
        @NotBlank @Schema(example = "dr.referent") String login,
        @NotBlank @Schema(format = "password") String motDePasse) {

    @Override
    public String toString() {
        return "Connexion[login=" + login + "]"; // jamais le mot de passe
    }
}
