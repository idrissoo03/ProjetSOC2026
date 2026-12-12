package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.Instant;

/** Mesure de l'historique (GET /api/patients/{id}/mesures), pour les courbes du navigateur. */
public record MesureDatee(Instant horodatage, int frequenceCardiaque, int saturation, double temperature,
                          int tensionSystolique, int frequenceRespiratoire) {}
