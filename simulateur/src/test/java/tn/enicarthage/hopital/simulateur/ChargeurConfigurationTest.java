package tn.enicarthage.hopital.simulateur;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tn.enicarthage.hopital.simulateur.domaine.Capteur;
import tn.enicarthage.hopital.simulateur.domaine.ChargeurConfiguration;

class ChargeurConfigurationTest {

    private static final Path REPERTOIRE = Path.of(".");

    @Test
    void capteursYmlDuDepot() {
        Map<String, String> profils = profils(ChargeurConfiguration.charger(REPERTOIRE, null));

        assertThat(profils).hasSize(10);
        assertThat(profils.values().stream().filter("stable"::equals)).hasSize(4);
        assertThat(profils.values().stream().filter(p -> p.startsWith("degradation"))).hasSize(3);
        assertThat(profils.values().stream().filter(p -> p.startsWith("crise"))).hasSize(2);
        assertThat(profils.values().stream().filter("silence"::equals)).hasSize(1);
    }

    @Test
    void criseCapteurPasseUnCapteurSurLeProfilCrise() {
        Map<String, String> profils = profils(ChargeurConfiguration.charger(REPERTOIRE, " CAPT-001 "));

        assertThat(profils.get("CAPT-001")).isEqualTo("crise");
        assertThat(profils.get("CAPT-003")).isEqualTo("crise");
        assertThat(profils.get("CAPT-002")).isEqualTo("stable");
    }

    @Test
    void criseCapteurVideNeChangeRien() {
        assertThat(profils(ChargeurConfiguration.charger(REPERTOIRE, "")).get("CAPT-001")).isEqualTo("stable");
    }

    @Test
    void criseCapteurInconnuArreteLeDemarrage() {
        assertThatThrownBy(() -> ChargeurConfiguration.charger(REPERTOIRE, "CAPT-999"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("CRISE_CAPTEUR=CAPT-999 : capteur absent de capteurs.yml");
    }

    @Test
    void profilInconnuArreteLeDemarrage(@TempDir Path dossier) throws IOException {
        copierProfils(dossier);
        Files.writeString(dossier.resolve("capteurs.yml"), "capteurs:\n  CAPT-001: inconnu\n");

        assertThatThrownBy(() -> ChargeurConfiguration.charger(dossier, null))
                .hasMessageContaining("Capteur CAPT-001 : profil « inconnu » introuvable");
    }

    @Test
    void plageInverseeRefusee(@TempDir Path dossier) throws IOException {
        copierProfils(dossier);
        Files.writeString(dossier.resolve("capteurs.yml"), "capteurs:\n  CAPT-001: stable\n");
        Files.writeString(dossier.resolve("profils/stable.yml"), Files.readString(dossier.resolve("profils/stable.yml"))
                .replace("{ min: 96, max: 99 }", "{ min: 99, max: 96 }"));

        assertThatThrownBy(() -> ChargeurConfiguration.charger(dossier, null))
                .hasMessageContaining("Profil stable.yml invalide : saturation : min (99.0) supérieur à max (96.0)");
    }

    @Test
    void unMemeCapteurRejoueLaMemeSuiteDeValeurs() {
        Capteur a = ChargeurConfiguration.charger(REPERTOIRE, null).get(0);
        Capteur b = ChargeurConfiguration.charger(REPERTOIRE, null).get(0);
        Instant t = Instant.parse("2026-12-04T10:00:00Z");

        for (int i = 0; i < 20; i++) {
            assertThat(a.mesurer(t)).isEqualTo(b.mesurer(t));
        }
    }

    private static Map<String, String> profils(List<Capteur> capteurs) {
        Map<String, String> resultat = new LinkedHashMap<>();
        capteurs.forEach(c -> resultat.put(c.id(), c.profil().nom()));
        return resultat;
    }

    private static void copierProfils(Path dossier) throws IOException {
        Files.createDirectories(dossier.resolve("profils"));
        for (String nom : List.of("stable.yml", "crise.yml")) {
            Files.copy(REPERTOIRE.resolve("profils").resolve(nom), dossier.resolve("profils").resolve(nom));
        }
    }
}
