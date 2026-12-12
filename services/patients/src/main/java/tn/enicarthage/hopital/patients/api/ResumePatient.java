package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.UUID;
import tn.enicarthage.hopital.patients.domaine.Patient;

/** Ligne de la liste des patients (PAT-03). */
public record ResumePatient(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String prenom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate dateNaissance,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String telephone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String capteurId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID medecinId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean actif) {

    static ResumePatient de(Patient p) {
        return new ResumePatient(p.id(), p.nom(), p.prenom(), p.dateNaissance(), p.telephone(), p.capteurId(),
                p.medecinId(), p.actif());
    }
}
