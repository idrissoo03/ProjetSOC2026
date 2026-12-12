package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import tn.enicarthage.hopital.patients.domaine.FicheMedicale;
import tn.enicarthage.hopital.patients.domaine.Patient;

/** Fiche d'un patient avec sa fiche médicale (PAT-02, PAT-13). */
@Schema(name = "Patient")
public record PatientReponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String prenom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate dateNaissance,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String telephone,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String adresse,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String capteurId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID medecinId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean actif,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant creeLe,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) FicheMedicale ficheMedicale) {

    static PatientReponse de(Patient p, FicheMedicale fiche) {
        return new PatientReponse(p.id(), p.nom(), p.prenom(), p.dateNaissance(), p.telephone(), p.adresse(),
                p.capteurId(), p.medecinId(), p.actif(), p.creeLe(), fiche);
    }
}
