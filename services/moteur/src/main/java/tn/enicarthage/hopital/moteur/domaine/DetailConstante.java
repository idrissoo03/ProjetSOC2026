package tn.enicarthage.hopital.moteur.domaine;

import io.swagger.v3.oas.annotations.media.Schema;

/** Points attribués à une constante (TRI-01, TRI-03). */
public record DetailConstante(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                allowableValues = {"frequenceCardiaque", "saturation", "temperature",
                        "tensionSystolique", "frequenceRespiratoire"})
        String constante,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        double valeur,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "3")
        int points) {
}
