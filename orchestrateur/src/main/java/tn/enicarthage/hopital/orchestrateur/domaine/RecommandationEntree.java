package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.Instant;
import java.util.UUID;

/** Entrée de enregistrerRecommandation (RecommandationEntree). */
public record RecommandationEntree(UUID patientId, UUID medecinId, UUID evaluationId, int delaiMaxHeures, FormeRendezVous forme, String motif, Instant creneauProposeDebut) {}
