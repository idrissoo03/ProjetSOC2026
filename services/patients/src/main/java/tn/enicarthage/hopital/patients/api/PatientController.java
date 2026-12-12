package tn.enicarthage.hopital.patients.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.enicarthage.hopital.patients.domaine.FicheMedicale;
import tn.enicarthage.hopital.patients.domaine.Patient;
import tn.enicarthage.hopital.patients.domaine.ServicePatients;

/** Appels du navigateur, reçus via la Gateway qui ajoute X-Medecin-Id. */
@RestController
@RequestMapping("/patients")
@Tag(name = "Patients")
public class PatientController {

    public static final String EN_TETE_MEDECIN = "X-Medecin-Id";

    private final ServicePatients service;

    public PatientController(ServicePatients service) {
        this.service = service;
    }

    @GetMapping
    @ApiResponse(responseCode = "200", description = "Une page de patients, triés par nom puis prénom", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Champ manquant ou valeur impossible (DONNEES_INVALIDES)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "401", description = "En-tête X-Medecin-Id absent (NON_AUTHENTIFIE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "403", description = "Patient d'un autre médecin (ACCES_REFUSE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @Operation(operationId = "listerPatients", summary = "Patients actifs d'un médecin, recherche par nom, pagination (PAT-03)")
    public PagePatients lister(@RequestHeader(EN_TETE_MEDECIN) UUID medecinConnecte,
                               @RequestParam(required = false) UUID medecinId,
                               @RequestParam(required = false) String q,
                               @RequestParam(defaultValue = "0") int page,
                               @RequestParam(defaultValue = "20") int taille) {
        return PagePatients.de(service.lister(medecinConnecte, medecinId, q, page, taille));
    }

    @PostMapping
    @ApiResponse(responseCode = "201", description = "Patient créé", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Champ manquant ou valeur impossible (DONNEES_INVALIDES)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "401", description = "En-tête X-Medecin-Id absent (NON_AUTHENTIFIE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "403", description = "Patient d'un autre médecin (ACCES_REFUSE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "409", description = "Capteur déjà attribué à un autre patient (CAPTEUR_DEJA_UTILISE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @Operation(operationId = "creerPatient", summary = "Créer un patient suivi par le médecin de X-Medecin-Id (PAT-01)")
    public ResponseEntity<PatientReponse> creer(@RequestHeader(EN_TETE_MEDECIN) UUID medecinConnecte,
                                                @Valid @RequestBody NouveauPatient nouveau) {
        Patient patient = service.creer(medecinConnecte, nouveau.donnees());
        return ResponseEntity.created(URI.create("/patients/" + patient.id()))
                .body(PatientReponse.de(patient, service.ficheMedicale(patient)));
    }

    @GetMapping("/{id}")
    @ApiResponse(responseCode = "200", description = "Le patient", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "En-tête X-Medecin-Id absent (NON_AUTHENTIFIE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "403", description = "Patient d'un autre médecin (ACCES_REFUSE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "404", description = "Patient inexistant (PATIENT_INTROUVABLE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "503", description = "Droit du médecin de garde invérifiable (SERVICE_INDISPONIBLE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @Operation(operationId = "consulterPatient", summary = "Fiche d'un patient, avec sa fiche médicale (PAT-02, PAT-13)")
    public PatientReponse consulter(@RequestHeader(EN_TETE_MEDECIN) UUID medecinConnecte, @PathVariable UUID id) {
        Patient patient = service.consulter(medecinConnecte, id);
        return PatientReponse.de(patient, service.ficheMedicale(patient));
    }

    @GetMapping("/{id}/fiche-medicale")
    @ApiResponse(responseCode = "200", description = "La fiche médicale", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "En-tête X-Medecin-Id absent (NON_AUTHENTIFIE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "403", description = "Patient d'un autre médecin (ACCES_REFUSE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "404", description = "Patient inexistant (PATIENT_INTROUVABLE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "503", description = "Droit du médecin de garde invérifiable (SERVICE_INDISPONIBLE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @Operation(operationId = "consulterFicheMedicale", summary = "Fiche médicale seule (traitements, antécédents, allergies) (PAT-13)")
    public FicheMedicale ficheMedicale(@RequestHeader(EN_TETE_MEDECIN) UUID medecinConnecte, @PathVariable UUID id) {
        return service.ficheMedicale(medecinConnecte, id);
    }

    @org.springframework.web.bind.annotation.PutMapping("/{id}")
    @ApiResponse(responseCode = "200", description = "Le patient modifié", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Champ manquant ou valeur impossible (DONNEES_INVALIDES)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "401", description = "En-tête X-Medecin-Id absent (NON_AUTHENTIFIE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "403", description = "Patient d'un autre médecin (ACCES_REFUSE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "404", description = "Patient inexistant (PATIENT_INTROUVABLE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "409", description = "Capteur déjà utilisé par un autre patient (CAPTEUR_DEJA_UTILISE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @Operation(operationId = "modifierPatient", summary = "Modifier les informations d'un patient (PAT-04) ; référent seulement")
    public PatientReponse modifier(@RequestHeader(EN_TETE_MEDECIN) UUID medecinConnecte, @PathVariable UUID id,
                                   @Valid @RequestBody NouveauPatient modifie) {
        Patient patient = service.modifier(medecinConnecte, id, modifie.donnees());
        return PatientReponse.de(patient, service.ficheMedicale(patient));
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/{id}")
    @ApiResponse(responseCode = "204", description = "Patient désactivé ; sa fiche, ses mesures et ses alertes restent consultables")
    @ApiResponse(responseCode = "401", description = "En-tête X-Medecin-Id absent (NON_AUTHENTIFIE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "403", description = "Patient d'un autre médecin (ACCES_REFUSE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "404", description = "Patient inexistant (PATIENT_INTROUVABLE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @Operation(operationId = "retirerPatient", summary = "Retirer un patient du suivi (PAT-06) - désactivé (actif faux), jamais supprimé ; référent seulement")
    public ResponseEntity<Void> retirer(@RequestHeader(EN_TETE_MEDECIN) UUID medecinConnecte, @PathVariable UUID id) {
        service.retirer(medecinConnecte, id);
        return ResponseEntity.noContent().build();
    }

    @org.springframework.web.bind.annotation.PutMapping("/{id}/medecin")
    @ApiResponse(responseCode = "200", description = "Le patient avec son nouveau référent", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Champ manquant ou valeur impossible (DONNEES_INVALIDES)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "401", description = "En-tête X-Medecin-Id absent (NON_AUTHENTIFIE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "403", description = "Patient d'un autre médecin (ACCES_REFUSE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "404", description = "Patient inexistant (PATIENT_INTROUVABLE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @Operation(operationId = "affecterMedecin", summary = "Affecter le patient à un autre médecin référent (PAT-05) ; référent actuel seulement")
    public PatientReponse affecter(@RequestHeader(EN_TETE_MEDECIN) UUID medecinConnecte, @PathVariable UUID id,
                                   @Valid @RequestBody Affectation affectation) {
        Patient patient = service.affecter(medecinConnecte, id, affectation.medecinId());
        return PatientReponse.de(patient, service.ficheMedicale(patient));
    }

    @org.springframework.web.bind.annotation.PutMapping("/{id}/fiche-medicale")
    @ApiResponse(responseCode = "200", description = "La fiche médicale à jour", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Champ manquant ou valeur impossible (DONNEES_INVALIDES)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "401", description = "En-tête X-Medecin-Id absent (NON_AUTHENTIFIE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "403", description = "Patient d'un autre médecin (ACCES_REFUSE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "404", description = "Patient inexistant (PATIENT_INTROUVABLE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @Operation(operationId = "modifierFicheMedicale", summary = "Mettre à jour la fiche ou déclarer « aucun changement » (PAT-14)")
    public FicheMedicale modifierFiche(@RequestHeader(EN_TETE_MEDECIN) UUID medecinConnecte,
                                       @Parameter(hidden = true) @RequestHeader(value = "X-Medecin-Role", required = false) String role,
                                       @PathVariable UUID id, @Valid @RequestBody ModificationFicheEntree entree) {
        return service.modifierFiche(medecinConnecte, role == null, id, entree.aucunChangement(), entree.resume(),
                entree.antecedents(), entree.allergies(), traitements(entree), entree.alerteId());
    }

    private static java.util.List<tn.enicarthage.hopital.patients.domaine.Traitement> traitements(ModificationFicheEntree entree) {
        if (entree.traitements() == null) {
            return java.util.List.of();
        }
        return entree.traitements().stream()
                .map(t -> new tn.enicarthage.hopital.patients.domaine.Traitement(t.id(), t.medicament().strip(),
                        t.dose().strip(), t.frequence().strip(), t.debut(), t.fin()))
                .toList();
    }

    @GetMapping("/{id}/fiche-medicale/historique")
    @ApiResponse(responseCode = "200", description = "Les modifications", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "En-tête X-Medecin-Id absent (NON_AUTHENTIFIE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "403", description = "Patient d'un autre médecin (ACCES_REFUSE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "404", description = "Patient inexistant (PATIENT_INTROUVABLE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @ApiResponse(responseCode = "503", description = "Droit du médecin de garde invérifiable (SERVICE_INDISPONIBLE)", content = @Content(schema = @Schema(implementation = Erreur.class)))
    @Operation(operationId = "historiqueFicheMedicale", summary = "Historique des modifications de la fiche, de la plus récente à la plus ancienne (PAT-14)")
    public java.util.List<tn.enicarthage.hopital.patients.domaine.ModificationFiche> historique(
            @RequestHeader(EN_TETE_MEDECIN) UUID medecinConnecte, @PathVariable UUID id) {
        return service.historique(medecinConnecte, id);
    }
}
