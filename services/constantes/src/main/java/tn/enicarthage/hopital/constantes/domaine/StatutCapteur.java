package tn.enicarthage.hopital.constantes.domaine;

import java.time.Instant;

/** État d'un capteur (CON-08). */
public record StatutCapteur(String capteurId, boolean silencieux, Instant derniereMesure) {
}
