package tn.enicarthage.hopital.alertes.api;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import org.springframework.graphql.data.method.annotation.*;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import tn.enicarthage.hopital.alertes.api.Entrees.*;
import tn.enicarthage.hopital.alertes.domaine.*;

@Controller
public class RecommandationController {
    private final RecommandationRepository recommandations;
    private final EvaluationRepository evaluations;
    private final Droits droits;

    public RecommandationController(RecommandationRepository recommandations, EvaluationRepository evaluations, Droits droits) {
        this.recommandations = recommandations;
        this.evaluations = evaluations;
        this.droits = droits;
    }

    @MutationMapping // ALE-09
    public Recommandation enregistrerRecommandation(@Argument RecommandationEntree entree, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.interne(demandeur);
        droits.medecin(demandeur, entree.medecinId());
        if (!evaluations.existsById(entree.evaluationId())) {
            throw new MetierException("DONNEES_INVALIDES", "Évaluation introuvable.");
        }
        // TRI-08 : tant qu'une recommandation de même délai et de même forme attend une réponse, elle est
        // actualisée au lieu d'être doublée (deux acceptations donneraient deux rendez-vous).
        Recommandation r = recommandations.findByPatientIdAndStatut(entree.patientId(), StatutRecommandation.PROPOSEE)
                .stream()
                .filter(x -> x.medecinId.equals(entree.medecinId()) && x.forme == entree.forme()
                        && x.delaiMaxHeures == entree.delaiMaxHeures())
                .findFirst().orElseGet(() -> {
                    Recommandation nouvelle = new Recommandation();
                    nouvelle.id = UUID.randomUUID();
                    return nouvelle;
                });
        r.patientId = entree.patientId();
        r.medecinId = entree.medecinId();
        r.evaluationId = entree.evaluationId();
        r.delaiMaxHeures = entree.delaiMaxHeures();
        r.forme = entree.forme();
        r.motif = entree.motif();
        r.creneauProposeDebut = entree.creneauProposeDebut();
        r.statut = StatutRecommandation.PROPOSEE;
        return recommandations.save(r);
    }

    @MutationMapping
    @Transactional
    public Recommandation accepterRecommandation(@Argument UUID id, @Argument UUID rendezVousId, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.interne(demandeur);
        Recommandation r = decider(id, StatutRecommandation.ACCEPTEE, demandeur);
        r.rendezVousId = rendezVousId;
        return r;
    }

    @MutationMapping
    @Transactional
    public Recommandation refuserRecommandation(@Argument UUID id, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.interne(demandeur);
        return decider(id, StatutRecommandation.REFUSEE, demandeur);
    }

    /** Une recommandation ; null si elle n'existe pas, ACCES_REFUSE pour un patient d'un autre médecin (ALE-11). */
    @QueryMapping
    public Recommandation recommandation(@Argument UUID id, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        Recommandation r = recommandations.findById(id).orElse(null);
        if (r != null) {
            droits.recommandation(demandeur, r);
        }
        return r;
    }

    @QueryMapping // ALE-10
    public List<Recommandation> recommandationsEnAttente(@Argument UUID medecinId, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.medecin(demandeur, medecinId);
        return recommandations.findByMedecinIdAndStatut(medecinId, StatutRecommandation.PROPOSEE);
    }

    @SchemaMapping(typeName = "Recommandation")
    public Evaluation evaluation(Recommandation r) {
        return evaluations.findById(r.evaluationId).orElseThrow();
    }

    private Recommandation decider(UUID id, StatutRecommandation statut, Demandeur demandeur) {
        Recommandation r = recommandations.findById(id)
                .orElseThrow(() -> new MetierException("DONNEES_INVALIDES", "Recommandation introuvable."));
        droits.recommandation(demandeur, r);
        if (r.statut != StatutRecommandation.PROPOSEE) {
            throw new MetierException("DONNEES_INVALIDES", "Cette recommandation a déjà été traitée.");
        }
        r.statut = statut;
        r.decideeLe = OffsetDateTime.now(ZoneOffset.UTC);
        return r;
    }
}
