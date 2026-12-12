package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.Instant;

/** Créneau libre proposé par Rendez-vous (ProposerPremierCreneau, RDV-02). */
public record Creneau(Instant debut, Instant fin, boolean urgence) {}
