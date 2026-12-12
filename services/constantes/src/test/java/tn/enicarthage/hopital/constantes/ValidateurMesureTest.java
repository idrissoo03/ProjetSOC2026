package tn.enicarthage.hopital.constantes;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tn.enicarthage.hopital.constantes.domaine.MesureInvalideException;
import tn.enicarthage.hopital.constantes.domaine.ValidateurMesure;

/** CON-03 : bornes de la phase 2 section 5, de part et d'autre de chaque limite. */
class ValidateurMesureTest {

    private static final Instant T = Instant.parse("2026-11-29T10:15:00Z");

    @ParameterizedTest(name = "FC={0} SpO2={1} T={2} TAS={3} FR={4} acceptée")
    @CsvSource({
            "70, 98, 37.0, 120, 16",
            "20, 50, 30.0, 50, 4",       // minimums inclus
            "250, 100, 45.0, 260, 60"    // maximums inclus
    })
    void valeursAcceptees(int fc, int spo2, double t, int tas, int fr) {
        assertThatCode(() -> ValidateurMesure.valider("CAP-1", T, fc, spo2, t, tas, fr)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{5}")
    @CsvSource(delimiter = ';', value = {
            "19; 98; 37.0; 120; 16; fréquence cardiaque 19 bpm",
            "251; 98; 37.0; 120; 16; fréquence cardiaque 251 bpm",
            "0; 98; 37.0; 120; 16; fréquence cardiaque 0 bpm",
            "70; 49; 37.0; 120; 16; saturation 49 %",
            "70; 101; 37.0; 120; 16; saturation 101 %",
            "70; 98; 29.9; 120; 16; température 29,9 °C",
            "70; 98; 45.1; 120; 16; température 45,1 °C",
            "70; 98; 37.0; 49; 16; tension systolique 49 mmHg",
            "70; 98; 37.0; 261; 16; tension systolique 261 mmHg",
            "70; 98; 37.0; 120; 3; fréquence respiratoire 3 resp/min",
            "70; 98; 37.0; 120; 61; fréquence respiratoire 61 resp/min"
    })
    void valeursRejetees(int fc, int spo2, double t, int tas, int fr, String attendu) {
        assertThatThrownBy(() -> ValidateurMesure.valider("CAP-1", T, fc, spo2, t, tas, fr))
                .isInstanceOf(MesureInvalideException.class)
                .hasMessageContaining(attendu)
                .hasMessageContaining("hors des valeurs acceptées");
    }

    @Test
    void capteurEtHorodatageObligatoires() {
        assertThatThrownBy(() -> ValidateurMesure.valider(" ", null, 70, 98, 37.0, 120, 16))
                .hasMessage("Mesure rejetée : capteur_id est obligatoire ; horodatage est obligatoire.");
    }

    @Test
    void plusieursErreursSontToutesListees() {
        assertThatThrownBy(() -> ValidateurMesure.valider("CAP-1", T, 0, 120, 37.0, 120, 16))
                .hasMessageContaining("fréquence cardiaque 0 bpm")
                .hasMessageContaining("saturation 120 %");
    }
}
