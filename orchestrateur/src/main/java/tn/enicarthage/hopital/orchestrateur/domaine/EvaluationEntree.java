package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Entrée de enregistrerEvaluation (EvaluationEntree, phase 2 section 7). */
public record EvaluationEntree(UUID patientId, UUID medecinId, Instant horodatage, List<PointsConstante> details, int scoreTotal, Niveau niveau, boolean aggravation, String explication) {}
