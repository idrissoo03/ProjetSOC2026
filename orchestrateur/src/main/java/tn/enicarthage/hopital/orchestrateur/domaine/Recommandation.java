package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.Instant;
import java.util.UUID;

/** Recommandation enregistrée dans Alertes. */
public record Recommandation(UUID id, UUID patientId, int delaiMaxHeures, FormeRendezVous forme, String motif, Instant creneauProposeDebut, StatutRecommandation statut, UUID rendezVousId) {}
