package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import tn.enicarthage.hopital.patients.domaine.ServicePatients.NouveauPatientDonnees;

/** Corps de POST /patients (PAT-01). */
public record NouveauPatient(
        @NotBlank @Size(max = 100) String nom,
        @NotBlank @Size(max = 100) String prenom,
        @NotNull @Past @Schema(description = "Dans le passé.", example = "1950-04-12") LocalDate dateNaissance,
        @NotBlank @Size(max = 30) String telephone,
        @NotBlank @Size(max = 255) String adresse,
        @NotBlank @Size(max = 64) @Schema(example = "CAPT-006") String capteurId) {

    NouveauPatientDonnees donnees() {
        return new NouveauPatientDonnees(nom, prenom, dateNaissance, telephone, adresse, capteurId);
    }
}
