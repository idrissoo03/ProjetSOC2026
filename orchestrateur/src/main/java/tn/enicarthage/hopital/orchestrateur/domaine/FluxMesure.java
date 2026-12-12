package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.enicarthage.hopital.orchestrateur.client.AlertesClient;
import tn.enicarthage.hopital.orchestrateur.client.MoteurClient;
import tn.enicarthage.hopital.orchestrateur.client.PasserelleSms;
import tn.enicarthage.hopital.orchestrateur.client.PatientsClient;
import tn.enicarthage.hopital.orchestrateur.client.RendezVousClient;

/**
 * Flux principal d'une mesure (phase 2 section 3) : ORC-01, ORC-02, ORC-03 (Urgent et À surveiller) et ORC-07.
 * Les étapes sont faites dans l'ordre et chacune après la réussite de la précédente : l'alerte n'est
 * jamais créée avant l'évaluation. Une panne remonte en ServiceIndisponibleException ; ce qui a déjà
 * été enregistré le reste.
 */
@Service
public class FluxMesure {
    private static final Logger LOG = LoggerFactory.getLogger(FluxMesure.class);

    /**
     * Recommandations de départ de la phase 2 section 6, utilisées seulement si le moteur n'en renvoie pas :
     * le moteur, dont les valeurs sont configurables, reste la référence.
     */
    static final RecommandationMoteur PAR_DEFAUT_URGENT =
            new RecommandationMoteur(24, FormeRendezVous.PRESENTIEL, "Niveau urgent");
    static final RecommandationMoteur PAR_DEFAUT_A_SURVEILLER =
            new RecommandationMoteur(168, FormeRendezVous.TELECONSULTATION, "Niveau à surveiller");

    static final String STATUT_PLANIFIE = "PLANIFIE";

    /** Résultat du traitement, pour le journal et les tests. */
    public enum Issue {
        CAPTEUR_INCONNU, EVALUATION_SEULE, RECOMMANDATION_A_SURVEILLER, ALERTE_DEJA_OUVERTE, ALERTE_CRITIQUE,
        ALERTE_URGENTE
    }

    private final PatientsClient patients;
    private final MoteurClient moteur;
    private final AlertesClient alertes;
    private final RendezVousClient rendezVous;
    private final PasserelleSms sms;

    public FluxMesure(PatientsClient patients, MoteurClient moteur, AlertesClient alertes,
                      RendezVousClient rendezVous, PasserelleSms sms) {
        this.patients = patients;
        this.moteur = moteur;
        this.alertes = alertes;
        this.rendezVous = rendezVous;
        this.sms = sms;
    }

    public Issue traiter(String capteurId, Instant horodatage, Mesure mesure) {
        // 1. Médecin référent (PAT-07)
        Optional<ReferentCapteur> trouve = patients.referentParCapteur(capteurId);
        if (trouve.isEmpty()) {
            LOG.warn("Capteur {} sans patient actif : mesure ignorée.", capteurId);
            return Issue.CAPTEUR_INCONNU;
        }
        ReferentCapteur referent = trouve.get();

        // 2. Évaluation par le moteur. Les deux derniers scores (étape 4 du schéma) ne sont pas encore
        //    lus dans Alertes : la tendance n'est pas calculée.
        EvaluationMoteur calcul = moteur.evaluer(capteurId, horodatage, mesure, List.of());

        // 3. Enregistrement de l'évaluation (ALE-01)
        Evaluation evaluation = alertes.enregistrerEvaluation(new EvaluationEntree(referent.patientId(),
                referent.medecinId(), horodatage, calcul.details(), calcul.scoreTotal(), calcul.niveau(),
                false, calcul.explication()));
        LOG.info("Évaluation {} enregistrée : patient {}, score {}, niveau {}.", evaluation.id(),
                referent.patientId(), calcul.scoreTotal(), calcul.niveau());

        if (calcul.niveau() == Niveau.STABLE) {
            return Issue.EVALUATION_SEULE;
        }
        if (calcul.niveau() == Niveau.A_SURVEILLER) {
            // Pas d'alerte : seulement un créneau ordinaire et la recommandation (ORC-03)
            recommander(referent, evaluation, calcul, PAR_DEFAUT_A_SURVEILLER, false);
            return Issue.RECOMMANDATION_A_SURVEILLER;
        }

        // 4. Alerte (ORC-02) ; null : alerte ouverte ou décision récente de niveau égal ou supérieur (ALE-03)
        Optional<Alerte> creee = alertes.creerAlerte(evaluation.id());
        if (creee.isEmpty()) {
            LOG.info("Alerte {} non créée pour le patient {} : une alerte ouverte ou une décision récente la couvre.",
                    calcul.niveau(), referent.patientId());
            return Issue.ALERTE_DEJA_OUVERTE;
        }
        Alerte alerte = creee.get();
        LOG.info("Alerte {} {} créée pour le patient {}.", alerte.id(), alerte.niveau(), referent.patientId());

        if (calcul.niveau() == Niveau.CRITIQUE) {
            // 5. SMS au médecin référent (ORC-07), sans valeur mesurée (NFR-11)
            sms.envoyer(alerte.id(), TypeDestinataire.MEDECIN, referent.telephoneMedecin(),
                    TypeNotification.ALERTE_MEDECIN, texteAlerteCritique(referent));
            // I5, TRI-06 : recommandation Critique sans créneau (aucun créneau n'est cherché)
            Recommandation contact = alertes.enregistrerRecommandation(new RecommandationEntree(
                    referent.patientId(), referent.medecinId(), evaluation.id(), 0, FormeRendezVous.URGENCES,
                    MOTIF_CRITIQUE, null));
            LOG.info("Recommandation {} « {} » enregistrée pour le patient {}.", contact.id(), MOTIF_CRITIQUE,
                    referent.patientId());
            return Issue.ALERTE_CRITIQUE;
        }

        // 6. Urgent : premier créneau d'urgence, puis recommandation (ORC-03)
        recommander(referent, evaluation, calcul, PAR_DEFAUT_URGENT, true);
        return Issue.ALERTE_URGENTE;
    }

    /**
     * TRI-08 : si le patient a déjà un rendez-vous planifié dans le délai (ConsulterAgenda), rien n'est
     * recommandé (phase 2 section 3, étapes 7 et 8). Sinon, premier créneau libre dans le délai
     * (ProposerPremierCreneau, créneaux d'urgence si {@code urgence}), puis recommandation, avec ce créneau
     * ou sans créneau s'il n'y en a pas.
     */
    private void recommander(ReferentCapteur referent, Evaluation evaluation, EvaluationMoteur calcul,
                             RecommandationMoteur parDefaut, boolean urgence) {
        RecommandationMoteur proposee = calcul.recommandation() != null ? calcul.recommandation() : parDefaut;
        Instant maintenant = Instant.now();
        Optional<RendezVous> existant = rendezVous.consulterAgenda(null, referent.patientId(), maintenant,
                        maintenant.plus(Duration.ofHours(proposee.delaiMaxHeures()))).stream()
                .filter(r -> STATUT_PLANIFIE.equals(r.statut()))
                .findFirst();
        if (existant.isPresent()) {
            LOG.info("Pas de recommandation pour le patient {} : rendez-vous {} déjà planifié le {} (TRI-08).",
                    referent.patientId(), existant.get().id(), existant.get().debut());
            return;
        }
        Optional<Creneau> creneau = rendezVous.proposerPremierCreneau(referent.medecinId(), proposee.delaiMaxHeures(),
                urgence);
        Recommandation recommandation = alertes.enregistrerRecommandation(new RecommandationEntree(
                referent.patientId(), referent.medecinId(), evaluation.id(), proposee.delaiMaxHeures(),
                proposee.forme(), proposee.motif(), creneau.map(Creneau::debut).orElse(null)));
        LOG.info("Recommandation {} ({}, {} h) enregistrée pour le patient {} : {}.", recommandation.id(),
                proposee.forme(), proposee.delaiMaxHeures(), referent.patientId(),
                creneau.map(c -> "créneau " + c.debut()).orElse("aucun créneau libre dans le délai"));
    }

    static final String MOTIF_CRITIQUE = "Contact immédiat ou ambulance";

    /** Texte de la phase 1 section 10 : ni diagnostic ni valeur (NFR-11). */
    static String texteAlerteCritique(ReferentCapteur referent) {
        return TextesSms.alerteCritique(referent.prenomPatient(), referent.nomPatient());
    }
}
