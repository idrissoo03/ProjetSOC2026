package tn.enicarthage.hopital.orchestrateur.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import tn.enicarthage.hopital.orchestrateur.domaine.*;

/** API du navigateur (phase 2 section 9), reçue de la Gateway qui ajoute X-Medecin-Id. */
@RestController
@RequestMapping("/api")
public class NavigateurController {
    private final ActionsMedecin actions;
    private final Escalade escalade;

    public NavigateurController(ActionsMedecin actions, Escalade escalade) {
        this.actions = actions;
        this.escalade = escalade;
    }

    public record ParametresEscalade(List<Long> critiqueMinutes) {}

    /** WEB-14 : délais des paliers, pour afficher « Prochaine étape dans … ». */
    @GetMapping("/escalade")
    public ParametresEscalade parametresEscalade(@RequestHeader("X-Medecin-Id") UUID medecinId) {
        return new ParametresEscalade(escalade.paliersCritiqueMinutes());
    }

    public record DecisionCorps(DecisionAlerte decision, String commentaire) {}

    public record CompteRenduCorps(Boolean aucunChangement, String resume, String antecedents, String allergies,
                                   java.util.List<tn.enicarthage.hopital.orchestrateur.domaine.TraitementSaisi> traitements) {}

    public record RendezVousCorps(UUID patientId, Instant debut, FormeRendezVous forme, String motif) {}

    @PostMapping("/rendez-vous")
    public org.springframework.http.ResponseEntity<RendezVous> prendreRendezVous(@RequestHeader("X-Medecin-Id") UUID medecinId,
                                                                              @RequestBody RendezVousCorps corps) {
        RendezVous rdv = actions.prendreRendezVous(medecinId, corps.patientId(), corps.debut(), corps.forme(), corps.motif());
        return org.springframework.http.ResponseEntity.status(201).body(rdv);
    }

    @PostMapping("/alertes/{id}/appel")
    public Alerte appel(@RequestHeader("X-Medecin-Id") UUID medecinId, @PathVariable UUID id) {
        return actions.appeler(medecinId, id);
    }

    @PostMapping("/alertes/{id}/compte-rendu")
    public Alerte compteRendu(@RequestHeader("X-Medecin-Id") UUID medecinId, @PathVariable UUID id,
                              @RequestBody CompteRenduCorps corps) {
        return actions.compteRendu(medecinId, id, corps.aucunChangement(), corps.resume(), corps.antecedents(), corps.allergies(),
                corps.traitements());
    }

    public record DeplacementCorps(Instant debut) {}

    public record AnnulationCorps(String motif) {}

    @PostMapping("/rendez-vous/{id}/deplacement")
    public RendezVous deplacement(@RequestHeader("X-Medecin-Id") UUID medecinId, @PathVariable UUID id,
                                  @RequestBody DeplacementCorps corps) {
        return actions.deplacerRendezVous(medecinId, id, corps.debut());
    }

    @PostMapping("/rendez-vous/{id}/annulation")
    public RendezVous annulation(@RequestHeader("X-Medecin-Id") UUID medecinId, @PathVariable UUID id,
                                 @RequestBody AnnulationCorps corps) {
        return actions.annulerRendezVous(medecinId, id, corps.motif());
    }

    public record IdentiteMedecin(UUID id, String nom, String prenom) {}

    /** WEB-13 : nom du médecin référent d'une alerte transmise ; ni téléphone ni rôle. */
    @GetMapping("/medecins/{id}")
    public IdentiteMedecin medecin(@RequestHeader("X-Medecin-Id") UUID demandeur, @PathVariable UUID id) {
        return actions.identiteMedecin(id);
    }

    public record Proposition(Creneau creneau) {}

    public record RendezVousAlerteCorps(Instant debut, FormeRendezVous forme, String motif) {}

    @GetMapping("/alertes/{id}/creneau")
    public Proposition creneau(@RequestHeader("X-Medecin-Id") UUID medecinId, @PathVariable UUID id) {
        return new Proposition(actions.creneauPourAlerte(medecinId, id).orElse(null));
    }

    @PostMapping("/alertes/{id}/rendez-vous")
    public Alerte rendezVousAlerte(@RequestHeader("X-Medecin-Id") UUID medecinId, @PathVariable UUID id,
                                   @RequestBody RendezVousAlerteCorps corps) {
        return actions.planifierRendezVous(medecinId, id, corps.debut(), corps.forme(), corps.motif());
    }

    public record AcceptationCorps(Instant debut, FormeRendezVous forme) {}

    @GetMapping("/patients/{id}/mesures")
    public List<MesureDatee> mesures(@RequestHeader("X-Medecin-Id") UUID medecinId, @PathVariable UUID id,
                                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant debut,
                                     @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fin) {
        return actions.mesures(medecinId, id, debut, fin);
    }

    @GetMapping("/patients/{id}/capteur")
    public StatutCapteur capteur(@RequestHeader("X-Medecin-Id") UUID medecinId, @PathVariable UUID id) {
        return actions.capteur(medecinId, id);
    }

    @GetMapping("/rendez-vous")
    public List<RendezVous> agenda(@RequestHeader("X-Medecin-Id") UUID medecinId,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant debut,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fin) {
        return actions.agenda(medecinId, debut, fin);
    }

    @PostMapping("/alertes/{id}/decision")
    public Alerte decision(@RequestHeader("X-Medecin-Id") UUID medecinId, @PathVariable UUID id,
                           @RequestBody DecisionCorps corps) {
        if (corps.decision() == null) {
            throw new MetierException("DONNEES_INVALIDES", "Choisissez une décision.");
        }
        return actions.deciderAlerte(medecinId, id, corps.decision(), corps.commentaire());
    }

    @PostMapping("/recommandations/{id}/acceptation")
    public Recommandation acceptation(@RequestHeader("X-Medecin-Id") UUID medecinId, @PathVariable UUID id,
                                      @RequestBody(required = false) AcceptationCorps corps) {
        return actions.accepter(medecinId, id, corps == null ? null : corps.debut(), corps == null ? null : corps.forme());
    }

    @PostMapping("/recommandations/{id}/refus")
    public Recommandation refus(@RequestHeader("X-Medecin-Id") UUID medecinId, @PathVariable UUID id) {
        return actions.refuser(medecinId, id);
    }
}
