package tn.enicarthage.hopital.orchestrateur.domaine;


/** Recommandation calculée par le moteur ; absente pour STABLE. */
public record RecommandationMoteur(int delaiMaxHeures, FormeRendezVous forme, String motif) {}
