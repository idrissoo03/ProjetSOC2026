package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Évaluation enregistrée dans Alertes. */
public record Evaluation(UUID id, UUID patientId, Instant horodatage, List<PointsConstante> details, int scoreTotal, Niveau niveau, boolean aggravation, String explication) {}
