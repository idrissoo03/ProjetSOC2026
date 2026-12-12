package tn.enicarthage.hopital.simulateur.domaine;

import java.time.Instant;
import java.util.Locale;

/** Une mesure produite par le simulateur, avant conversion en message gRPC. */
public record MesureSimulee(
        String capteurId,
        Instant horodatage,
        int frequenceCardiaque,
        int saturation,
        double temperature,
        int tensionSystolique,
        int frequenceRespiratoire) {

    /** Exemple : « FC 135 bpm, SpO2 89 %, T 39,4 °C, TAS 88 mmHg, FR 26 resp/min ». */
    public String resume() {
        return String.format(Locale.FRANCE, "FC %d bpm, SpO2 %d %%, T %.1f °C, TAS %d mmHg, FR %d resp/min",
                frequenceCardiaque, saturation, temperature, tensionSystolique, frequenceRespiratoire);
    }
}
