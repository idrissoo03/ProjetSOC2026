package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.enicarthage.hopital.orchestrateur.client.AlertesClient;
import tn.enicarthage.hopital.orchestrateur.client.ConstantesClient;
import tn.enicarthage.hopital.orchestrateur.client.PatientsClient;
import tn.enicarthage.hopital.orchestrateur.client.RendezVousClient;
import tn.enicarthage.hopital.orchestrateur.client.ServiceAmbulance;

/**
 * Actions du médecin reçues du navigateur (phase 2 section 9). Chacune vérifie d'abord auprès de Patients
 * que le patient concerné est suivi par le médecin connecté (X-Medecin-Id) : sinon ACCES_REFUSE.
 */
@Service
public class ActionsMedecin {
    private static final Logger LOG = LoggerFactory.getLogger(ActionsMedecin.class);

    private final PatientsClient patients;
    private final ConstantesClient constantes;
    private final AlertesClient alertes;
    private final RendezVousClient rendezVous;
    private final ServiceAmbulance ambulance;

    public ActionsMedecin(PatientsClient patients, ConstantesClient constantes, AlertesClient alertes,
                          RendezVousClient rendezVous, ServiceAmbulance ambulance) {
        this.patients = patients;
        this.constantes = constantes;
        this.alertes = alertes;
        this.rendezVous = rendezVous;
        this.ambulance = ambulance;
    }

    /** Courbes (CON-07, WEB-05) : Historique du capteur du patient (gRPC). */
    public List<MesureDatee> mesures(UUID medecinId, UUID patientId, Instant debut, Instant fin) {
        if (!fin.isAfter(debut)) {
            throw new MetierException("DONNEES_INVALIDES", "La fin de la période doit être après son début.");
        }
        PatientSuivi patient = patients.patientDuMedecin(medecinId, patientId);
        return constantes.historique(patient.capteurId(), debut, fin);
    }

    /** ALE-07 : suite choisie ; pour AMBULANCE_DEMANDEE, l'ambulance simulée est aussitôt demandée (ORC-12, ORC-13). */
    public Alerte deciderAlerte(UUID medecinId, UUID alerteId, DecisionAlerte decision, String commentaire) {
        Alerte alerte = alertes.alerte(alerteId)
                .orElseThrow(() -> new MetierException("DONNEES_INVALIDES", "Alerte introuvable."));
        PatientSuivi patient = patientPourAlerte(medecinId, alerte);
        Alerte decidee = alertes.deciderAlerte(alerteId, decision, commentaire);
        if (decision == DecisionAlerte.AMBULANCE_DEMANDEE && !ambulanceDejaDemandee(alerteId)) {
            String reference = ambulance.demander(decidee, patient, patients.telephoneMedecin(medecinId));
            LOG.info("Ambulance {} demandée par le médecin {} pour l'alerte {}.", reference, medecinId, alerteId);
        }
        return decidee;
    }

    public tn.enicarthage.hopital.orchestrateur.api.NavigateurController.IdentiteMedecin identiteMedecin(UUID id) {
        ProfilMedecin m = patients.medecin(id)
                .orElseThrow(() -> new MetierException("DONNEES_INVALIDES", "Médecin introuvable."));
        return new tn.enicarthage.hopital.orchestrateur.api.NavigateurController.IdentiteMedecin(m.id(), m.nom(), m.prenom());
    }

    /** Pas de seconde ambulance après celle de l'escalade (ORC-09). Journal illisible : on la demande quand même. */
    private boolean ambulanceDejaDemandee(UUID alerteId) {
        try {
            return alertes.ambulanceDemandee(alerteId);
        } catch (RuntimeException e) {
            LOG.warn("Journal de l'alerte {} illisible, ambulance demandée par précaution : {}", alerteId, e.getMessage());
            return false;
        }
    }

    /** Appeler (phase 2 section 3, étape 8) : suspendreEscalade ; Alertes journalise APPEL_LANCE et fixe la pause. */
    public Alerte appeler(UUID medecinId, UUID alerteId) {
        alerteDuMedecin(medecinId, alerteId);
        return alertes.suspendreEscalade(alerteId);
    }

    /**
     * Compte rendu puis clôture (ALE-08). Sans « aucun changement » ni résumé, refusé avant tout appel :
     * pas de clôture sans compte rendu. Alertes clôture dans enregistrerCompteRendu ; cloturerAlerte n'est
     * appelé que si l'alerte renvoyée n'est pas encore clôturée.
     * ORC-16 : la fiche médicale est mise à jour d'abord (Patients, PUT fiche-medicale, inscrit dans
     * l'historique PAT-14 avec l'alerte), puis le compte rendu est enregistré et l'alerte clôturée (Alertes).
     */
    public Alerte compteRendu(UUID medecinId, UUID alerteId, Boolean aucunChangement, String resume,
                              String antecedents, String allergies, java.util.List<TraitementSaisi> traitements) {
        boolean sansChangement = Boolean.TRUE.equals(aucunChangement);
        if (aucunChangement == null || (!sansChangement && (resume == null || resume.isBlank()))) {
            throw new MetierException("DONNEES_INVALIDES",
                    "Indiquez « aucun changement » ou résumez les modifications de la fiche médicale avant de clôturer.");
        }
        Alerte alerte = alerteDuMedecin(medecinId, alerteId);
        if (alerte.statut() != StatutAlerte.DECIDEE) {
            // Vérifié avant d'écrire la fiche : sinon l'historique garderait une modification sans compte rendu.
            throw new MetierException("DONNEES_INVALIDES", "Le compte rendu se remplit après la décision, une seule fois.");
        }
        patients.modifierFiche(medecinId, alerte.patientId(), sansChangement, sansChangement ? null : resume.strip(),
                antecedents, allergies, traitements, alerteId);
        Alerte apres;
        try {
            apres = alertes.enregistrerCompteRendu(alerteId, sansChangement, resume);
        } catch (RuntimeException e) {
            LOG.error("Fiche médicale de {} mise à jour, mais compte rendu de l'alerte {} non enregistré : {}",
                    alerte.patientId(), alerteId, e.getMessage());
            throw e;
        }
        return apres.statut() == StatutAlerte.CLOTUREE ? apres : alertes.cloturerAlerte(alerteId);
    }

    private Alerte alerteDuMedecin(UUID medecinId, UUID alerteId) {
        Alerte alerte = alertes.alerte(alerteId)
                .orElseThrow(() -> new MetierException("DONNEES_INVALIDES", "Alerte introuvable."));
        patientPourAlerte(medecinId, alerte);
        return alerte;
    }

    /**
     * B2, ALE-11 : le référent agit sur les alertes de ses patients ; le médecin de garde (rôle GARDE lu dans
     * Patients) seulement sur les alertes qui lui ont été transmises (transmiseGardeLe renseigné). Le
     * patient est alors lu au nom du référent de l'alerte. Tout le reste : ACCES_REFUSE.
     */
    private PatientSuivi patientPourAlerte(UUID medecinId, Alerte alerte) {
        if (alerte.medecinId() != null && !alerte.medecinId().equals(medecinId) && alerte.transmiseGardeLe() != null
                && patients.medecin(medecinId).map(ProfilMedecin::garde).orElse(false)) {
            return patients.patientDuMedecin(alerte.medecinId(), alerte.patientId());
        }
        return patients.patientDuMedecin(medecinId, alerte.patientId());
    }

    /** Premier créneau libre du référent pour cette alerte (RDV-02), selon le niveau de l'alerte. */
    public Optional<Creneau> creneauPourAlerte(UUID medecinId, UUID alerteId) {
        Alerte alerte = alerteDuMedecin(medecinId, alerteId);
        int delai = switch (alerte.niveau()) {
            case CRITIQUE -> heuresJusquaMinuit();
            case URGENT -> 24;
            default -> 168;
        };
        boolean urgence = alerte.niveau() == Niveau.CRITIQUE || alerte.niveau() == Niveau.URGENT;
        return rendezVous.proposerPremierCreneau(referentDe(alerte, medecinId), delai, urgence);
    }

    /** « Le jour même » : heures restantes avant minuit à Tunis ; l'agenda ferme à 17:00. */
    private int heuresJusquaMinuit() {
        ZonedDateTime maintenant = ZonedDateTime.now(TUNIS);
        Duration reste = Duration.between(maintenant, maintenant.toLocalDate().plusDays(1).atStartOfDay(TUNIS));
        return (int) Math.max(1, Math.ceil(reste.toSeconds() / 3600.0));
    }

    private static UUID referentDe(Alerte alerte, UUID medecinId) {
        return alerte.medecinId() != null ? alerte.medecinId() : medecinId;
    }

    /**
     * Phase 1 scénario 1 étape 8 : le médecin choisit le créneau. CreerRendezVous d'abord ; la décision n'est
     * enregistrée que si le rendez-vous existe. La date et la forme vont en commentaire (carte et journal).
     */
    public Alerte planifierRendezVous(UUID medecinId, UUID alerteId, Instant debut, FormeRendezVous forme, String motif) {
        if (debut == null || forme == null || motif == null || motif.isBlank()) {
            throw new MetierException("DONNEES_INVALIDES", "Indiquez le début, la forme et le motif du rendez-vous.");
        }
        Alerte alerte = alerteDuMedecin(medecinId, alerteId);
        if (alerte.statut() != StatutAlerte.OUVERTE) {
            throw new MetierException("DONNEES_INVALIDES", "Cette alerte a déjà été traitée.");
        }
        RendezVous rdv = rendezVous.creerRendezVous(referentDe(alerte, medecinId), alerte.patientId(), debut, forme,
                motif.strip());
        String libelle = switch (rdv.forme()) {
            case URGENCES -> "Urgences";
            case PRESENTIEL -> "Présentiel";
            case TELECONSULTATION -> "Téléconsultation";
        };
        try {
            return alertes.deciderAlerte(alerteId, DecisionAlerte.RENDEZ_VOUS_PLANIFIE,
                    "Rendez-vous le " + JOUR_ET_HEURE.format(rdv.debut()) + ", " + libelle);
        } catch (RuntimeException e) {
            LOG.error("Rendez-vous {} créé mais décision de l'alerte {} non enregistrée : {}", rdv.id(), alerteId,
                    e.getMessage());
            throw e;
        }
    }

    /** Prise de rendez-vous depuis l'agenda (CreerRendezVous, RDV-03) ; référent du patient seulement. */
    public RendezVous prendreRendezVous(UUID medecinId, UUID patientId, Instant debut, FormeRendezVous forme, String motif) {
        if (patientId == null || debut == null || forme == null || motif == null || motif.isBlank()) {
            throw new MetierException("DONNEES_INVALIDES", "Indiquez le patient, le début, la forme et le motif du rendez-vous.");
        }
        patients.patientDuMedecin(medecinId, patientId);
        return rendezVous.creerRendezVous(medecinId, patientId, debut, forme, motif.strip());
    }

    /** RDV-04 : Rendez-vous vérifie que le rendez-vous est bien dans l'agenda de ce médecin. */
    public RendezVous deplacerRendezVous(UUID medecinId, UUID rendezVousId, Instant debut) {
        if (debut == null) {
            throw new MetierException("DONNEES_INVALIDES", "Choisissez la nouvelle date.");
        }
        return rendezVous.deplacerRendezVous(medecinId, rendezVousId, debut);
    }

    /** RDV-05 : annulation avec motif. */
    public RendezVous annulerRendezVous(UUID medecinId, UUID rendezVousId, String motif) {
        if (motif == null || motif.isBlank()) {
            throw new MetierException("DONNEES_INVALIDES", "Indiquez le motif de l'annulation.");
        }
        return rendezVous.annulerRendezVous(medecinId, rendezVousId, motif.strip());
    }

    /** Agenda du médecin connecté (ConsulterAgenda, RDV-06). */
    public java.util.List<RendezVous> agenda(UUID medecinId, Instant debut, Instant fin) {
        if (!fin.isAfter(debut)) {
            throw new MetierException("DONNEES_INVALIDES", "La fin de la période doit être après son début.");
        }
        return rendezVous.consulterAgenda(medecinId, null, debut, fin);
    }

    /** État du capteur d'un patient (StatutCapteur en gRPC, CON-08). */
    public StatutCapteur capteur(UUID medecinId, UUID patientId) {
        return constantes.statutCapteur(patients.patientDuMedecin(medecinId, patientId).capteurId());
    }

    /**
     * ORC-04 : crée le rendez-vous (CreerRendezVous) puis marque la recommandation acceptée. Si la création
     * échoue (CRENEAU_OCCUPE, service indisponible…), rien n'est modifié : la recommandation reste PROPOSEE.
     */
    public Recommandation accepter(UUID medecinId, UUID recommandationId, Instant debut, FormeRendezVous forme) {
        Recommandation r = recommandationDuMedecin(medecinId, recommandationId);
        if (r.statut() != StatutRecommandation.PROPOSEE) {
            throw new MetierException("DONNEES_INVALIDES", "Cette recommandation a déjà été traitée.");
        }
        Instant creneau = debut != null ? debut : r.creneauProposeDebut();
        if (creneau == null) {
            throw new MetierException("DONNEES_INVALIDES", "Aucun créneau proposé : choisissez un créneau.");
        }
        refuserSiDejaPrevu(r);
        RendezVous rdv = rendezVous.creerRendezVous(medecinId, r.patientId(), creneau,
                forme != null ? forme : r.forme(), r.motif());
        try {
            return alertes.accepterRecommandation(recommandationId, rdv.id());
        } catch (RuntimeException e) {
            LOG.error("Rendez-vous {} créé mais recommandation {} non marquée acceptée : {}",
                    rdv.id(), recommandationId, e.getMessage());
            throw e;
        }
    }

    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");
    private static final DateTimeFormatter JOUR_ET_HEURE = DateTimeFormatter
            .ofPattern("EEEE d MMMM 'à' HH:mm", Locale.FRANCE).withZone(TUNIS);

    /**
     * TRI-08 à l'acceptation : la recommandation a pu être faite avant la prise d'un autre rendez-vous.
     * Délai nul (cas Critique) : aucun délai à contrôler.
     */
    private void refuserSiDejaPrevu(Recommandation r) {
        if (r.delaiMaxHeures() <= 0) {
            return;
        }
        Instant maintenant = Instant.now();
        rendezVous.consulterAgenda(null, r.patientId(), maintenant, maintenant.plus(Duration.ofHours(r.delaiMaxHeures())))
                .stream().filter(rdv -> "PLANIFIE".equals(rdv.statut())).findFirst().ifPresent(existant -> {
                    throw new MetierException("DONNEES_INVALIDES", "Aucun rendez-vous créé : ce patient en a déjà un "
                            + JOUR_ET_HEURE.format(existant.debut()) + ", dans le délai recommandé. "
                            + "Refusez la recommandation si ce rendez-vous suffit.");
                });
    }

    public Recommandation refuser(UUID medecinId, UUID recommandationId) {
        recommandationDuMedecin(medecinId, recommandationId);
        return alertes.refuserRecommandation(recommandationId);
    }

    private Recommandation recommandationDuMedecin(UUID medecinId, UUID recommandationId) {
        Recommandation r = alertes.recommandation(recommandationId)
                .orElseThrow(() -> new MetierException("DONNEES_INVALIDES", "Recommandation introuvable."));
        patients.patientDuMedecin(medecinId, r.patientId());
        return r;
    }
}
