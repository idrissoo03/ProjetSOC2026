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
public class EvaluationController {
    private final EvaluationRepository evaluations;
    private final AlerteRepository alertes;
    private final RecommandationRepository recommandations;
    private final Droits droits;

    public EvaluationController(EvaluationRepository evaluations, AlerteRepository alertes,
                                RecommandationRepository recommandations, Droits droits) {
        this.evaluations = evaluations;
        this.alertes = alertes;
        this.recommandations = recommandations;
        this.droits = droits;
    }

    @MutationMapping // ALE-01
    public Evaluation enregistrerEvaluation(@Argument EvaluationEntree entree, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.interne(demandeur);
        droits.medecin(demandeur, entree.medecinId());
        Evaluation e = new Evaluation();
        e.id = UUID.randomUUID();
        e.patientId = entree.patientId();
        e.medecinId = entree.medecinId();
        e.horodatage = entree.horodatage();
        e.details = entree.details();
        e.scoreTotal = entree.scoreTotal();
        e.niveau = entree.niveau();
        e.aggravation = entree.aggravation();
        e.explication = entree.explication();
        return evaluations.save(e);
    }

    @QueryMapping(name = "evaluations")
    public List<Evaluation> historique(@Argument UUID patientId, @Argument Integer limite, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.patient(demandeur, patientId);
        return evaluations.findByPatientIdOrderByHorodatageDesc(patientId,
                org.springframework.data.domain.Limit.of(limite == null ? 20 : Math.max(1, limite)));
    }

    @QueryMapping // ALE-04
    public List<PatientSuivi> patientsParPriorite(@Argument UUID medecinId, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.medecin(demandeur, medecinId);
        record Ligne(PatientSuivi suivi, OffsetDateTime plusAncienne) {}
        Comparator<Ligne> ordre = Comparator
                .<Ligne, Niveau>comparing(l -> l.suivi().derniereEvaluation().niveau, Comparator.reverseOrder())
                .thenComparing(l -> l.suivi().derniereEvaluation().scoreTotal, Comparator.reverseOrder())
                .thenComparing(l -> l.suivi().derniereEvaluation().aggravation, Comparator.reverseOrder())
                .thenComparing(Ligne::plusAncienne, Comparator.nullsLast(Comparator.naturalOrder()));
        return evaluations.dernieresParPatient(medecinId).stream()
                .map(e -> {
                    var ouvertes = alertes.findByPatientIdAndStatut(e.patientId, StatutAlerte.OUVERTE);
                    var plusAncienne = ouvertes.stream().map(x -> x.creeLe).min(Comparator.naturalOrder()).orElse(null);
                    return new Ligne(suivi(e, ouvertes.size()), plusAncienne);
                })
                .sorted(ordre)
                .map(Ligne::suivi)
                .toList();
    }

    @QueryMapping // ALE-05
    public PatientSuivi patient(@Argument UUID patientId, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        return historique(patientId, 1, demandeur).stream()
                .map(e -> suivi(e, alertes.findByPatientIdAndStatut(patientId, StatutAlerte.OUVERTE).size()))
                .findFirst().orElse(null);
    }

    private PatientSuivi suivi(Evaluation e, int ouvertes) {
        var enCours = recommandations.findByPatientIdAndStatut(e.patientId, StatutRecommandation.PROPOSEE)
                .stream().findFirst().orElse(null);
        return new PatientSuivi(e.patientId, e, ouvertes, enCours);
    }
}
