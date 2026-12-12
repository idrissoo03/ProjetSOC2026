package tn.enicarthage.hopital.moteur.domaine;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Une mesure des cinq constantes vitales (unités de la phase 2 section 11). */
public record Mesure(
        @NotNull(message = "est obligatoire") @PositiveOrZero(message = "doit être positive")
        @Schema(description = "bpm", example = "118")
        Integer frequenceCardiaque,

        @NotNull(message = "est obligatoire") @PositiveOrZero(message = "doit être positive")
        @Max(value = 100, message = "ne peut pas dépasser 100")
        @Schema(description = "%", example = "93")
        Integer saturation,

        @NotNull(message = "est obligatoire") @PositiveOrZero(message = "doit être positive")
        @Schema(description = "°C, une décimale", example = "38.6")
        Double temperature,

        @NotNull(message = "est obligatoire") @PositiveOrZero(message = "doit être positive")
        @Schema(description = "mmHg", example = "98")
        Integer tensionSystolique,

        @NotNull(message = "est obligatoire") @PositiveOrZero(message = "doit être positive")
        @Schema(description = "resp/min", example = "22")
        Integer frequenceRespiratoire) {

    public double valeur(Constante constante) {
        return switch (constante) {
            case FREQUENCE_CARDIAQUE -> frequenceCardiaque;
            case SATURATION -> saturation;
            case TEMPERATURE -> temperature;
            case TENSION_SYSTOLIQUE -> tensionSystolique;
            case FREQUENCE_RESPIRATOIRE -> frequenceRespiratoire;
        };
    }
}
