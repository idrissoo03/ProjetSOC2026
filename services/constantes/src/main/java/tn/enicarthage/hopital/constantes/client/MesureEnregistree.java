package tn.enicarthage.hopital.constantes.client;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.Instant;
import tn.enicarthage.hopital.constantes.domaine.MesureVitale;

/** Corps de POST /interne/mesures (contracts/openapi/orchestrateur.yaml). */
public record MesureEnregistree(
        String mesureId,
        String capteurId,
        @JsonFormat(shape = JsonFormat.Shape.STRING) Instant horodatage,
        @JsonFormat(shape = JsonFormat.Shape.STRING) Instant recuLe,
        Valeurs mesure) {

    public record Valeurs(int frequenceCardiaque, int saturation, double temperature,
                          int tensionSystolique, int frequenceRespiratoire) {
    }

    public static MesureEnregistree depuis(MesureVitale m) {
        return new MesureEnregistree(m.id().toString(), m.capteurId(), m.horodatageEmission(),
                m.horodatageReception(), new Valeurs(m.frequenceCardiaque(), m.saturation(), m.temperature(),
                m.tensionSystolique(), m.frequenceRespiratoire()));
    }
}
