package tn.enicarthage.hopital.moteur.domaine;

import io.swagger.v3.oas.annotations.media.Schema;

/** Palier de score : la valeur vaut {@code points} si elle est inférieure ou égale à {@code max}. */
public record Palier(
        @Schema(description = "Valeur maximale incluse ; absente pour le dernier palier.")
        Double max,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        int points) {

    public boolean contient(double valeur) {
        return max == null || valeur <= max;
    }
}
