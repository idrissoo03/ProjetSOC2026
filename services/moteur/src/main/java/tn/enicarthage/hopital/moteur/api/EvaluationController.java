package tn.enicarthage.hopital.moteur.api;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tn.enicarthage.hopital.moteur.domaine.Evaluation;
import tn.enicarthage.hopital.moteur.domaine.MoteurEvaluation;

@RestController
public class EvaluationController {

    private static final Logger LOG = LoggerFactory.getLogger(EvaluationController.class);

    private final MoteurEvaluation moteur;

    public EvaluationController(MoteurEvaluation moteur) {
        this.moteur = moteur;
    }

    @PostMapping("/evaluations")
    public Evaluation evaluer(@Valid @RequestBody EvaluationRequete requete) {
        Evaluation evaluation = moteur.evaluer(requete.mesure(), requete.scoresPrecedents());
        LOG.info("Évaluation du capteur {} : score {}, niveau {}, aggravation {}",
                requete.capteurId(), evaluation.scoreTotal(), evaluation.niveau(), evaluation.aggravation());
        return evaluation;
    }
}
