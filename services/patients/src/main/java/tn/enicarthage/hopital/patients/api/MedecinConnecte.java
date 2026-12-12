package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import tn.enicarthage.hopital.patients.domaine.Medecin;
import tn.enicarthage.hopital.patients.domaine.Role;

/** Réponse de connexion, sans le hash du mot de passe (PAT-08, PAT-11). */
public record MedecinConnecte(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String prenom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Role role) {

    static MedecinConnecte de(Medecin m) {
        return new MedecinConnecte(m.id(), m.nom(), m.prenom(), m.role());
    }
}
