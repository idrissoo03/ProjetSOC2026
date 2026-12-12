package tn.enicarthage.hopital.constantes.domaine;

import java.time.Instant;
import java.util.UUID;

/** Une mesure valide, telle qu'enregistrée dans la table {@code mesure}. */
public record MesureVitale(
        UUID id,
        String capteurId,
        Instant horodatageEmission,
        Instant horodatageReception,
        int frequenceCardiaque,
        int saturation,
        double temperature,
        int tensionSystolique,
        int frequenceRespiratoire) {
}
