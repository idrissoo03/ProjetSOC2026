package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.Instant;
import java.util.UUID;

/** Alerte telle qu'Alertes la renvoie (champs utiles à l'orchestrateur). */
public record Alerte(UUID id, UUID patientId, Niveau niveau, StatutAlerte statut, Instant creeLe, DecisionAlerte decision, Instant decisionLe, int palier, Instant palierLe, Instant transmiseGardeLe, Instant pauseJusqua, UUID medecinId) {}
