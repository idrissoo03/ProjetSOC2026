package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import tn.enicarthage.hopital.patients.domaine.ServicePatients;

/** Une page de la liste des patients (PAT-03). */
public record PagePatients(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ResumePatient> elements,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int page,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int taille,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                description = "Nombre total de patients correspondant à la recherche.") long total) {

    static PagePatients de(ServicePatients.Page p) {
        return new PagePatients(p.elements().stream().map(ResumePatient::de).toList(), p.page(), p.taille(), p.total());
    }
}
