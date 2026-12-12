package tn.enicarthage.hopital.moteur;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;
import tn.enicarthage.hopital.moteur.config.ConfigurationMoteur;
import tn.enicarthage.hopital.moteur.domaine.Constante;
import tn.enicarthage.hopital.moteur.domaine.Evaluation;
import tn.enicarthage.hopital.moteur.domaine.Forme;
import tn.enicarthage.hopital.moteur.domaine.Mesure;
import tn.enicarthage.hopital.moteur.domaine.MoteurEvaluation;
import tn.enicarthage.hopital.moteur.domaine.Niveau;

/** Tests du moteur avec le vrai fichier seuils.yml (TRI-01 à TRI-04, TRI-06, TRI-07, TRI-09). */
class MoteurEvaluationTest {

    /** Mesure normale : 0 point partout. */
    private static final Mesure NORMALE = new Mesure(70, 98, 37.0, 120, 16);

    private static MoteurEvaluation moteur;

    @BeforeAll
    static void chargerSeuils() throws IOException {
        var sources = new YamlPropertySourceLoader().load("seuils", new ClassPathResource("seuils.yml"));
        var binder = new Binder(ConfigurationPropertySources.from(sources));
        moteur = new MoteurEvaluation(binder.bind("moteur", ConfigurationMoteur.class).get());
    }

    // --- TRI-01 : seuils de part et d'autre de chaque limite ---

    @ParameterizedTest(name = "FC {0} bpm -> {1} point(s)")
    @CsvSource({"0,3", "40,3", "41,1", "50,1", "51,0", "90,0", "91,1", "110,1", "111,2", "130,2", "131,3", "200,3"})
    void frequenceCardiaque(int valeur, int points) {
        assertThat(moteur.points(Constante.FREQUENCE_CARDIAQUE, valeur)).isEqualTo(points);
    }

    @ParameterizedTest(name = "SpO2 {0} % -> {1} point(s)")
    @CsvSource({"80,3", "91,3", "92,2", "93,2", "94,1", "95,1", "96,0", "100,0"})
    void saturation(int valeur, int points) {
        assertThat(moteur.points(Constante.SATURATION, valeur)).isEqualTo(points);
    }

    @ParameterizedTest(name = "T {0} °C -> {1} point(s)")
    @CsvSource({"35.0,3", "35.1,1", "36.0,1", "36.1,0", "38.0,0", "38.1,1", "39.0,1", "39.1,2"})
    void temperature(double valeur, int points) {
        assertThat(moteur.points(Constante.TEMPERATURE, valeur)).isEqualTo(points);
    }

    @ParameterizedTest(name = "TAS {0} mmHg -> {1} point(s)")
    @CsvSource({"90,3", "91,2", "100,2", "101,1", "110,1", "111,0", "219,0", "220,3"})
    void tensionSystolique(int valeur, int points) {
        assertThat(moteur.points(Constante.TENSION_SYSTOLIQUE, valeur)).isEqualTo(points);
    }

    @ParameterizedTest(name = "FR {0} /min -> {1} point(s)")
    @CsvSource({"8,3", "9,1", "11,1", "12,0", "20,0", "21,2", "24,2", "25,3"})
    void frequenceRespiratoire(int valeur, int points) {
        assertThat(moteur.points(Constante.FREQUENCE_RESPIRATOIRE, valeur)).isEqualTo(points);
    }

    // --- TRI-02 et TRI-06 : un test par niveau ---

    @Test
    @DisplayName("CRITIQUE : score >= 7, urgences sans délai")
    void niveauCritique() {
        Evaluation e = moteur.evaluer(new Mesure(118, 93, 38.6, 98, 22), null);

        assertThat(e.scoreTotal()).isEqualTo(9);
        assertThat(e.niveau()).isEqualTo(Niveau.CRITIQUE);
        assertThat(e.recommandation().forme()).isEqualTo(Forme.URGENCES);
        assertThat(e.recommandation().delaiMaxHeures()).isZero();
        assertThat(e.recommandation().motif()).isEqualTo("Contact immédiat ou ambulance");
    }

    @Test
    @DisplayName("URGENT : score de 5 ou 6, présentiel sous 24 h")
    void niveauUrgentParScore() {
        // FC 115 (2) + SpO2 94 (1) + FR 22 (2) = 5
        Evaluation e = moteur.evaluer(new Mesure(115, 94, 37.0, 120, 22), null);

        assertThat(e.scoreTotal()).isEqualTo(5);
        assertThat(e.niveau()).isEqualTo(Niveau.URGENT);
        assertThat(e.recommandation().forme()).isEqualTo(Forme.PRESENTIEL);
        assertThat(e.recommandation().delaiMaxHeures()).isEqualTo(24);
    }

    @Test
    @DisplayName("URGENT : une seule constante à 3 points, même avec un score total faible")
    void niveauUrgentParConstanteATrois() {
        Evaluation e = moteur.evaluer(new Mesure(70, 90, 37.0, 120, 16), null);

        assertThat(e.scoreTotal()).isEqualTo(3);
        assertThat(e.niveau()).isEqualTo(Niveau.URGENT);
    }

    @Test
    @DisplayName("A_SURVEILLER : score de 3 ou 4, téléconsultation sous 168 h")
    void niveauASurveiller() {
        // FC 95 (1) + T 38.5 (1) + TAS 105 (1) = 3
        Evaluation e = moteur.evaluer(new Mesure(95, 98, 38.5, 105, 16), null);

        assertThat(e.scoreTotal()).isEqualTo(3);
        assertThat(e.niveau()).isEqualTo(Niveau.A_SURVEILLER);
        assertThat(e.recommandation().forme()).isEqualTo(Forme.TELECONSULTATION);
        assertThat(e.recommandation().delaiMaxHeures()).isEqualTo(168);
    }

    @Test
    @DisplayName("STABLE : score de 0 à 2, aucune recommandation")
    void niveauStable() {
        Evaluation e = moteur.evaluer(NORMALE, null);

        assertThat(e.scoreTotal()).isZero();
        assertThat(e.niveau()).isEqualTo(Niveau.STABLE);
        assertThat(e.recommandation()).isNull();
        assertThat(e.explication()).isEqualTo("Score 0 (Stable) : aucune constante anormale.");
    }

    // --- TRI-03 : explication ---

    @Test
    void explicationListeLesConstantesQuiOntDesPoints() {
        Evaluation e = moteur.evaluer(new Mesure(118, 98, 38.6, 120, 16), null);

        assertThat(e.explication()).isEqualTo(
                "Score 3 (À surveiller) : fréquence cardiaque 118 bpm (2 points), température 38,6 °C (1 point).");
        assertThat(e.details()).hasSize(5);
        assertThat(e.details().get(0).constante()).isEqualTo("frequenceCardiaque");
    }

    // --- TRI-04 et TRI-07 : tendance ---

    @Test
    void aggravationQuandTroisScoresStrictementCroissants() {
        Evaluation e = moteur.evaluer(new Mesure(118, 93, 38.6, 98, 22), List.of(6, 7));

        assertThat(e.aggravation()).isTrue();
        assertThat(e.recommandation().motif()).isEqualTo("Contact immédiat ou ambulance ; score en hausse sur trois mesures");
    }

    @Test
    void pasDAggravationSiLaHausseNestPasStricte() {
        assertThat(moteur.evaluer(NORMALE, List.of(0, 0)).aggravation()).isFalse();
        assertThat(moteur.evaluer(NORMALE, List.of(1)).aggravation()).isFalse();
        assertThat(moteur.evaluer(NORMALE, List.of()).aggravation()).isFalse();
    }

    @Test
    @DisplayName("TRI-07 : l'aggravation relève la recommandation d'un cran sans changer le niveau")
    void aggravationReleveLaRecommandation() {
        // Score 2 (STABLE) après 0 puis 1
        Evaluation e = moteur.evaluer(new Mesure(115, 98, 37.0, 120, 16), List.of(0, 1));

        assertThat(e.niveau()).isEqualTo(Niveau.STABLE);
        assertThat(e.aggravation()).isTrue();
        assertThat(e.recommandation().forme()).isEqualTo(Forme.TELECONSULTATION);
        assertThat(e.recommandation().delaiMaxHeures()).isEqualTo(168);
    }
}
