package tn.enicarthage.hopital.orchestrateur.domaine;

import java.util.List;

/** Réponse du moteur à POST /evaluations. */
public record EvaluationMoteur(int scoreTotal, Niveau niveau, boolean aggravation, List<PointsConstante> details, String explication, RecommandationMoteur recommandation) {}
