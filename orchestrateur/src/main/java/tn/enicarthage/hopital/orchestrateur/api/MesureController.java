package tn.enicarthage.hopital.orchestrateur.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tn.enicarthage.hopital.orchestrateur.domaine.FluxMesure;
import tn.enicarthage.hopital.orchestrateur.domaine.Mesure;

/** POST /interne/mesures, appelé par Constantes (CON-05, ORC-01 ; contracts/openapi/orchestrateur.yaml). */
@RestController
public class MesureController {
    private static final Logger LOG = LoggerFactory.getLogger(MesureController.class);

    /** Corps MesureEnregistree du contrat. */
    public record MesureEnregistree(@NotNull UUID mesureId, @NotBlank String capteurId, @NotNull Instant horodatage,
                                    @NotNull Instant recuLe, @NotNull Mesure mesure) {}

    private final FluxMesure flux;

    public MesureController(FluxMesure flux) {
        this.flux = flux;
    }

    @PostMapping("/interne/mesures")
    public ResponseEntity<Void> recevoir(@Valid @RequestBody MesureEnregistree m) {
        FluxMesure.Issue issue = flux.traiter(m.capteurId(), m.horodatage(), m.mesure());
        LOG.info("Mesure {} du capteur {} traitée : {}.", m.mesureId(), m.capteurId(), issue);
        return ResponseEntity.accepted().build();
    }
}
