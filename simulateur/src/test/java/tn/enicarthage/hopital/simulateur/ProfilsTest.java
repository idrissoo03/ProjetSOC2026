package tn.enicarthage.hopital.simulateur;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.DoubleToIntFunction;
import org.junit.jupiter.api.Test;
import tn.enicarthage.hopital.simulateur.domaine.Capteur;
import tn.enicarthage.hopital.simulateur.domaine.ChargeurConfiguration;
import tn.enicarthage.hopital.simulateur.domaine.MesureSimulee;
import tn.enicarthage.hopital.simulateur.domaine.Plage;
import tn.enicarthage.hopital.simulateur.domaine.Profil;

/**
 * Les profils réels de simulateur/profils/ produisent le score attendu pour
 * toute valeur de leurs plages (tableau de la phase 1 section 7) et restent
 * dans les bornes acceptées par Constantes (phase 2 section 5).
 */
class ProfilsTest {

    private static final Map<String, Profil> PROFILS = chargerProfils();

    // Tableau de la phase 1 section 7 (le moteur en a sa propre copie configurable).
    static int pointsFc(double v) { return v <= 40 ? 3 : v <= 50 ? 1 : v <= 90 ? 0 : v <= 110 ? 1 : v <= 130 ? 2 : 3; }
    static int pointsSpo2(double v) { return v <= 91 ? 3 : v <= 93 ? 2 : v <= 95 ? 1 : 0; }
    static int pointsT(double v) { return v <= 35.0 ? 3 : v <= 36.0 ? 1 : v <= 38.0 ? 0 : v <= 39.0 ? 1 : 2; }
    static int pointsTas(double v) { return v <= 90 ? 3 : v <= 100 ? 2 : v <= 110 ? 1 : v <= 219 ? 0 : 3; }
    static int pointsFr(double v) { return v <= 8 ? 3 : v <= 11 ? 1 : v <= 20 ? 0 : v <= 24 ? 2 : 3; }

    @Test
    void stableDonneUnScoreDe0A2() {
        Profil p = PROFILS.get("stable");
        assertThat(scoreMax(p)).isLessThanOrEqualTo(2);
    }

    @Test
    void criseCommenceNormaleEtDonneUnScoreDe7OuPlus() {
        for (String nom : new String[] {"crise", "crise-tardive"}) {
            Profil p = PROFILS.get(nom);
            assertThat(scoreMax(p)).as(nom).isLessThanOrEqualTo(2);
            assertThat(scoreMin(vise(p))).as(nom).isGreaterThanOrEqualTo(7);
            assertThat(p.evolution().dureeSecondes()).as("chute brutale").isZero();
        }
    }

    @Test
    void degradationMonteProgressivementDe0A8() {
        for (String nom : new String[] {"degradation-respiratoire", "degradation-infectieuse", "degradation-cardiaque"}) {
            Profil p = PROFILS.get(nom);
            assertThat(scoreMax(p)).as(nom).isLessThanOrEqualTo(2);
            assertThat(scoreMin(vise(p))).as(nom).isEqualTo(8);
            assertThat(scoreMax(vise(p))).as(nom).isEqualTo(8);
            assertThat(p.evolution().dureeSecondes()).as(nom).isPositive();
        }
    }

    @Test
    void unCapteurSuitSonProfilDansLeTemps() {
        Instant debut = Instant.parse("2026-12-10T10:00:00Z");
        Capteur crise = new Capteur("CAPT-003", PROFILS.get("crise"));
        assertThat(crise.mesurer(debut).orElseThrow().saturation()).isGreaterThanOrEqualTo(96);
        assertThat(crise.mesurer(debut.plusSeconds(35)).orElseThrow().saturation()).isLessThanOrEqualTo(90);

        Capteur silence = new Capteur("CAPT-010", PROFILS.get("silence"));
        assertThat(silence.mesurer(debut)).isPresent();
        assertThat(silence.mesurer(debut.plusSeconds(119))).isPresent();
        assertThat(silence.mesurer(debut.plusSeconds(120))).isEmpty();
    }

    @Test
    void lesValeursSeDeplacentParPetitsPas() {
        Capteur capteur = new Capteur("CAPT-001", PROFILS.get("stable"));
        Instant t = Instant.parse("2026-12-10T10:00:00Z");
        int precedente = capteur.mesurer(t).orElseThrow().frequenceCardiaque();
        for (int i = 1; i < 200; i++) {
            int actuelle = capteur.mesurer(t.plusSeconds(5L * i)).orElseThrow().frequenceCardiaque();
            assertThat(Math.abs(actuelle - precedente)).isLessThanOrEqualTo(4);
            precedente = actuelle;
        }
    }

    /** Les plages atteintes à la fin de l'évolution, présentées comme un profil. */
    private static Profil vise(Profil p) {
        var v = p.evolution();
        return new Profil(p.nom(), p.description(), v.frequenceCardiaque(), v.saturation(), v.temperature(),
                v.tensionSystolique(), v.frequenceRespiratoire(), null, 0);
    }

    @Test
    void lesValeursGenereesRestentDansLesPlagesEtLesBornesDeConstantes() {
        SplittableRandom aleatoire = new SplittableRandom(42);
        for (Profil p : PROFILS.values().stream().filter(x -> !x.nom().equals("invalide")).flatMap(
                x -> x.evolution() == null ? java.util.stream.Stream.of(x) : java.util.stream.Stream.of(x, vise(x))).toList()) {
            for (int i = 0; i < 2000; i++) {
                MesureSimulee m = p.generer("CAPT-X", Instant.now(), aleatoire);
                assertThat(m.frequenceCardiaque()).isBetween((int) p.frequenceCardiaque().min(), (int) p.frequenceCardiaque().max()).isBetween(20, 250);
                assertThat(m.saturation()).isBetween((int) p.saturation().min(), (int) p.saturation().max()).isBetween(50, 100);
                assertThat(m.temperature()).isBetween(p.temperature().min(), p.temperature().max()).isBetween(30.0, 45.0);
                assertThat(m.tensionSystolique()).isBetween((int) p.tensionSystolique().min(), (int) p.tensionSystolique().max()).isBetween(50, 260);
                assertThat(m.frequenceRespiratoire()).isBetween((int) p.frequenceRespiratoire().min(), (int) p.frequenceRespiratoire().max()).isBetween(4, 60);
                assertThat(m.temperature() * 10).isEqualTo(Math.rint(m.temperature() * 10));
            }
        }
    }

    private static int scoreMax(Profil p) {
        return extreme(p.frequenceCardiaque(), 1, ProfilsTest::pointsFc, true)
                + extreme(p.saturation(), 1, ProfilsTest::pointsSpo2, true)
                + extreme(p.temperature(), 0.1, ProfilsTest::pointsT, true)
                + extreme(p.tensionSystolique(), 1, ProfilsTest::pointsTas, true)
                + extreme(p.frequenceRespiratoire(), 1, ProfilsTest::pointsFr, true);
    }

    private static int scoreMin(Profil p) {
        return extreme(p.frequenceCardiaque(), 1, ProfilsTest::pointsFc, false)
                + extreme(p.saturation(), 1, ProfilsTest::pointsSpo2, false)
                + extreme(p.temperature(), 0.1, ProfilsTest::pointsT, false)
                + extreme(p.tensionSystolique(), 1, ProfilsTest::pointsTas, false)
                + extreme(p.frequenceRespiratoire(), 1, ProfilsTest::pointsFr, false);
    }

    /** Points maximum (ou minimum) sur toutes les valeurs de la plage, au pas donné. */
    private static int extreme(Plage plage, double pas, DoubleToIntFunction points, boolean max) {
        int resultat = max ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        for (double v = plage.min(); v <= plage.max() + 1e-9; v = Math.round((v + pas) * 10) / 10.0) {
            int p = points.applyAsInt(v);
            resultat = max ? Math.max(resultat, p) : Math.min(resultat, p);
        }
        return resultat;
    }

    private static Map<String, Profil> chargerProfils() {
        Map<String, Profil> profils = ChargeurConfiguration.chargerProfils(Path.of("profils"));
        assertThat(profils).containsKeys("stable", "crise", "silence", "invalide");
        return profils;
    }
}
