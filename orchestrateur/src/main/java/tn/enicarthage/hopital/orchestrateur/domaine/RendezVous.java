package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.Instant;
import java.util.UUID;

/** Rendez-vous créé par Rendez-vous (CreerRendezVous, RDV-03). */
public record RendezVous(UUID id, UUID medecinId, UUID patientId, Instant debut, Instant fin, FormeRendezVous forme, String motif, boolean urgence, String statut) {}
