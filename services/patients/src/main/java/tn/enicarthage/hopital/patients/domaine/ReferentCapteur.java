package tn.enicarthage.hopital.patients.domaine;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** Patient actif d'un capteur et son médecin référent, pour l'orchestrateur (PAT-07, PAT-10, PAT-12). */
public record ReferentCapteur(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID patientId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID medecinId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String telephoneMedecin,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nomPatient,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String prenomPatient,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String adresse) {
}
