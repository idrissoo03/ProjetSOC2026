package tn.enicarthage.hopital.alertes.domaine;

import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

/**
 * Contrôle d'accès ALE-11 (phase 2 section 10, point 3). Un référent n'accède qu'à ses
 * patients ; un médecin de garde n'accède qu'aux alertes transmises ({@code transmiseGardeLe}
 * renseignée) et aux patients concernés. Sans demandeur (orchestrateur), tout est permis.
 */
@Component
public class Droits {
    private final EvaluationRepository evaluations;
    private final AlerteRepository alertes;

    public Droits(EvaluationRepository evaluations, AlerteRepository alertes) {
        this.evaluations = evaluations;
        this.alertes = alertes;
    }

    /** Liste ou écriture au nom d'un médecin : seulement le sien. */
    public void medecin(Demandeur d, UUID medecinId) {
        if (verifier(d) && !d.id().equals(medecinId)) {
            throw refus();
        }
    }

    public void alerte(Demandeur d, Alerte a) {
        if (!verifier(d)) {
            return;
        }
        boolean permis = d.garde() ? a.transmiseGardeLe != null : d.id().equals(a.medecinId);
        if (!permis) {
            throw refus();
        }
    }

    public void recommandation(Demandeur d, Recommandation r) {
        medecin(d, r.medecinId);
    }

    /** Patient : son référent est celui de sa dernière évaluation. */
    public void patient(Demandeur d, UUID patientId) {
        if (!verifier(d)) {
            return;
        }
        boolean permis;
        if (d.garde()) {
            permis = alertes.existsByPatientIdAndTransmiseGardeLeIsNotNull(patientId);
        } else {
            permis = evaluations.findByPatientIdOrderByHorodatageDesc(patientId, Limit.of(1)).stream()
                    .allMatch(e -> d.id().equals(e.medecinId)); // aucune évaluation : rien à montrer
        }
        if (!permis) {
            throw refus();
        }
    }

    /** Vrai si un médecin appelle ; faux pour l'orchestrateur. */
    /**
     * I1 : mutation interne, réservée à l'orchestrateur (appel sans X-Medecin-Id). Depuis le navigateur,
     * la Gateway ajoute toujours X-Medecin-Id : le médecin passe par les appels /api de l'orchestrateur.
     */
    public void interne(Demandeur d) {
        if (d != null) {
            throw new MetierException("ACCES_REFUSE",
                    "Opération réservée à l'orchestrateur : passez par l'application.");
        }
    }

    private static boolean verifier(Demandeur d) {
        if (d == null) {
            return false;
        }
        if (d.id() == null) {
            throw new MetierException("NON_AUTHENTIFIE", "Médecin non identifié : en-tête X-Medecin-Id invalide.");
        }
        return true;
    }

    private static MetierException refus() {
        return new MetierException("ACCES_REFUSE", "Ce patient n'est pas suivi par ce médecin.");
    }
}
