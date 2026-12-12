package tn.enicarthage.hopital.moteur.domaine;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import tn.enicarthage.hopital.moteur.config.ConfigurationMoteur;

/**
 * Calcul du score, du niveau, de la tendance, de l'explication et de la
 * recommandation d'une mesure. Sans état : à mesure identique, résultat identique.
 */
@Service
public class MoteurEvaluation {

    static final String MENTION_AGGRAVATION = "score en hausse sur trois mesures";

    private final ConfigurationMoteur configuration;

    public MoteurEvaluation(ConfigurationMoteur configuration) {
        this.configuration = configuration;
    }

    public Evaluation evaluer(Mesure mesure, List<Integer> scoresPrecedents) {
        List<DetailConstante> details = new ArrayList<>();
        for (Constante constante : Constante.values()) {
            double valeur = mesure.valeur(constante);
            details.add(new DetailConstante(constante.cle(), valeur, points(constante, valeur)));
        }
        int scoreTotal = details.stream().mapToInt(DetailConstante::points).sum();
        Niveau niveau = niveau(scoreTotal, details);
        boolean aggravation = aggravation(scoresPrecedents, scoreTotal);
        return new Evaluation(scoreTotal, niveau, aggravation, details,
                explication(scoreTotal, niveau, aggravation, mesure, details),
                recommandation(niveau, aggravation));
    }

    /** TRI-01 : points d'une constante, d'après le premier palier qui contient la valeur. */
    public int points(Constante constante, double valeur) {
        return configuration.paliers(constante).stream()
                .filter(palier -> palier.contient(valeur))
                .findFirst()
                .orElseThrow()
                .points();
    }

    /** TRI-02 : niveau de gravité. */
    static Niveau niveau(int scoreTotal, List<DetailConstante> details) {
        if (scoreTotal >= 7) {
            return Niveau.CRITIQUE;
        }
        boolean uneConstanteATrois = details.stream().anyMatch(d -> d.points() >= 3);
        if (scoreTotal >= 5 || uneConstanteATrois) {
            return Niveau.URGENT;
        }
        if (scoreTotal >= 3) {
            return Niveau.A_SURVEILLER;
        }
        return Niveau.STABLE;
    }

    /** TRI-04 : aggravation si les deux scores précédents et le score actuel augmentent strictement. */
    static boolean aggravation(List<Integer> scoresPrecedents, int scoreTotal) {
        if (scoresPrecedents == null || scoresPrecedents.size() < 2) {
            return false;
        }
        int avantDernier = scoresPrecedents.get(scoresPrecedents.size() - 2);
        int dernier = scoresPrecedents.get(scoresPrecedents.size() - 1);
        return avantDernier < dernier && dernier < scoreTotal;
    }

    /** TRI-03 : phrase lisible listant les constantes qui ont des points. */
    static String explication(int scoreTotal, Niveau niveau, boolean aggravation,
                              Mesure mesure, List<DetailConstante> details) {
        List<String> parties = new ArrayList<>();
        for (Constante constante : Constante.values()) {
            DetailConstante detail = details.get(constante.ordinal());
            if (detail.points() > 0) {
                String points = detail.points() == 1 ? "1 point" : detail.points() + " points";
                parties.add(constante.decrire(mesure.valeur(constante)) + " (" + points + ")");
            }
        }
        StringBuilder texte = new StringBuilder("Score ").append(scoreTotal)
                .append(" (").append(niveau.libelle()).append(") : ");
        texte.append(parties.isEmpty() ? "aucune constante anormale" : String.join(", ", parties)).append('.');
        if (aggravation) {
            texte.append(" Aggravation : ").append(MENTION_AGGRAVATION).append('.');
        }
        return texte.toString();
    }

    /** TRI-06 et TRI-07 : recommandation du niveau, relevée d'un cran en cas d'aggravation. */
    Recommandation recommandation(Niveau niveau, boolean aggravation) {
        Niveau niveauRecommande = aggravation ? niveau.relever() : niveau;
        Recommandation base = configuration.recommandations().get(niveauRecommande);
        if (base == null) {
            return null;
        }
        String motif = aggravation ? base.motif() + " ; " + MENTION_AGGRAVATION : base.motif();
        return new Recommandation(base.delaiMaxHeures(), base.forme(), motif);
    }
}
