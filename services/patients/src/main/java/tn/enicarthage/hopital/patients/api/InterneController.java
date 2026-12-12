package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import tn.enicarthage.hopital.patients.domaine.Medecin;
import tn.enicarthage.hopital.patients.domaine.ReferentCapteur;
import tn.enicarthage.hopital.patients.domaine.ServiceMedecins;
import tn.enicarthage.hopital.patients.domaine.ServicePatients;

/** Appels de l'orchestrateur : sans X-Medecin-Id, et jamais routés par la Gateway. */
@RestController
@Tag(name = "Interne", description = "Appels de l'orchestrateur ; jamais routés par la Gateway.")
public class InterneController {

    private final ServicePatients patients;
    private final ServiceMedecins medecins;

    public InterneController(ServicePatients patients, ServiceMedecins medecins) {
        this.patients = patients;
        this.medecins = medecins;
    }

    @GetMapping("/patients/par-capteur/{capteurId}")
    @ApiResponse(responseCode = "200", description = "Patient et médecin référent", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Patient inexistant (PATIENT_INTROUVABLE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @Operation(operationId = "referentParCapteur",
            summary = "Patient actif et médecin référent d'un capteur, pour l'orchestrateur (PAT-07, PAT-10, PAT-12)")
    public ReferentCapteur referentParCapteur(@PathVariable String capteurId) {
        return patients.referentParCapteur(capteurId);
    }

    @GetMapping("/interne/medecins/garde")
    @ApiResponse(responseCode = "200", description = "Le médecin de garde", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Aucun médecin de garde (MEDECIN_INTROUVABLE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @Operation(operationId = "medecinDeGarde", summary = "Médecin de garde et son téléphone, pour l'orchestrateur (PAT-11, PAT-12)")
    public MedecinGarde medecinDeGarde() {
        Medecin garde = medecins.deGarde();
        return new MedecinGarde(garde.id(), garde.telephone());
    }
}
