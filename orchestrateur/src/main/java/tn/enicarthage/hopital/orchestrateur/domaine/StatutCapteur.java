package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.Instant;

/** État d'un capteur (Constantes, StatutCapteur en gRPC). */
public record StatutCapteur(String capteurId, boolean silencieux, Instant derniereMesure) {}
