package tn.enicarthage.hopital.alertes.domaine;

import java.util.UUID;

public record PatientSuivi(UUID patientId, Evaluation derniereEvaluation, int alertesOuvertes,
                           Recommandation recommandationEnCours) {}
