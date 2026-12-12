package tn.enicarthage.hopital.patients.domaine;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.enicarthage.hopital.patients.client.ClientAlertes;

/**
 * Règles du service Patients. Les droits reposent sur X-Medecin-Id, transmis par
 * la Gateway (phase 2 section 10, point 3) : un référent ne voit que ses patients ;
 * un médecin de garde ne lit que les patients dont une alerte lui a été transmise (GAT-07).
 */
@Service
public class ServicePatients {

    private static final Logger LOG = LoggerFactory.getLogger(ServicePatients.class);
    public static final int TAILLE_MAX = 100;

    private final PatientRepository patients;
    private final MedecinRepository medecins;
    private final Clock horloge;
    private final ClientAlertes alertes;

    public ServicePatients(PatientRepository patients, MedecinRepository medecins, Clock horloge, ClientAlertes alertes) {
        this.patients = patients;
        this.medecins = medecins;
        this.horloge = horloge;
        this.alertes = alertes;
    }

    public record Page(List<Patient> elements, int page, int taille, long total) {
    }

    /** PAT-03, GAT-03 : les patients du demandeur ; ceux d'un autre médecin sont refusés, même à la garde. */
    public Page lister(UUID demandeurId, UUID medecinId, String recherche, int page, int taille) {
        if (page < 0 || taille < 1 || taille > TAILLE_MAX) {
            throw new ErreurMetier(ErreurMetier.DONNEES_INVALIDES,
                    "Pagination invalide : page doit être ≥ 0 et taille entre 1 et " + TAILLE_MAX + ".");
        }
        demandeur(demandeurId);
        UUID cible = medecinId == null ? demandeurId : medecinId;
        if (!cible.equals(demandeurId)) {
            throw new ErreurMetier(ErreurMetier.ACCES_REFUSE, "Ce médecin ne peut pas consulter les patients d'un autre médecin.");
        }
        return new Page(patients.lister(cible, recherche, page, taille), page, taille, patients.compter(cible, recherche));
    }

    /** PAT-02 : le patient, même désactivé (son historique reste lisible, PAT-06). */
    public Patient consulter(UUID demandeurId, UUID patientId) {
        Medecin demandeur = demandeur(demandeurId);
        Patient patient = patients.parId(patientId).orElseThrow(() -> ErreurMetier.patientIntrouvable(patientId));
        boolean permis = patient.medecinId().equals(demandeurId)
                || (demandeur.role() == Role.GARDE && alertes.alerteTransmise(patientId)); // GAT-07
        if (!permis) {
            LOG.warn("Accès refusé : le médecin {} ne suit pas le patient {}.", demandeurId, patientId);
            throw ErreurMetier.accesRefuse();
        }
        return patient;
    }

    /** PAT-13 : mêmes droits que la fiche du patient. */
    public FicheMedicale ficheMedicale(UUID demandeurId, UUID patientId) {
        consulter(demandeurId, patientId);
        return patients.ficheMedicale(patientId);
    }

    public FicheMedicale ficheMedicale(Patient patient) {
        return patients.ficheMedicale(patient.id());
    }

    /** PAT-01 : le patient est suivi par le médecin qui le crée ; un capteur n'appartient qu'à un patient. */
    public Patient creer(UUID demandeurId, NouveauPatientDonnees d) {
        demandeur(demandeurId);
        String capteurId = d.capteurId().strip();
        if (patients.capteurUtilise(capteurId)) {
            throw ErreurMetier.capteurDejaUtilise(capteurId);
        }
        Patient patient = new Patient(UUID.randomUUID(), d.nom().strip(), d.prenom().strip(), d.dateNaissance(),
                d.telephone().strip(), d.adresse().strip(), capteurId, demandeurId, true,
                Instant.now(horloge).truncatedTo(ChronoUnit.SECONDS));
        try {
            patients.inserer(patient);
        } catch (DuplicateKeyException course) { // deux créations simultanées avec le même capteur
            throw ErreurMetier.capteurDejaUtilise(capteurId);
        }
        LOG.info("Patient {} créé avec le capteur {} pour le médecin {}.", patient.id(), capteurId, demandeurId);
        return patient;
    }

    /** PAT-04 : référent seulement ; le capteur reste unique. */
    public Patient modifier(UUID demandeurId, UUID patientId, NouveauPatientDonnees d) {
        Patient p = duReferent(demandeurId, patientId);
        String capteurId = d.capteurId().strip();
        if (patients.capteurUtiliseParUnAutre(capteurId, patientId)) {
            throw ErreurMetier.capteurDejaUtilise(capteurId);
        }
        Patient modifie = new Patient(p.id(), d.nom().strip(), d.prenom().strip(), d.dateNaissance(), d.telephone().strip(),
                d.adresse().strip(), capteurId, p.medecinId(), p.actif(), p.creeLe());
        try {
            patients.modifier(modifie);
        } catch (DuplicateKeyException course) {
            throw ErreurMetier.capteurDejaUtilise(capteurId);
        }
        LOG.info("Patient {} modifié par le médecin {}.", patientId, demandeurId);
        return modifie;
    }

    /** PAT-05 : le référent actuel confie le patient à un autre médecin référent. */
    public Patient affecter(UUID demandeurId, UUID patientId, UUID nouveauReferent) {
        Patient p = duReferent(demandeurId, patientId);
        Medecin cible = medecins.parId(nouveauReferent).orElseThrow(() ->
                new ErreurMetier(ErreurMetier.MEDECIN_INTROUVABLE, "Médecin introuvable."));
        if (cible.role() != Role.REFERENT) {
            throw new ErreurMetier(ErreurMetier.DONNEES_INVALIDES, "Un patient ne peut être confié qu'à un médecin référent.");
        }
        patients.affecter(patientId, nouveauReferent);
        LOG.info("Patient {} confié au médecin {} par le médecin {}.", patientId, nouveauReferent, demandeurId);
        return patients.parId(patientId).orElseThrow();
    }

    /** PAT-06 : désactivé (actif faux), jamais supprimé ; ses données restent consultables. */
    public void retirer(UUID demandeurId, UUID patientId) {
        duReferent(demandeurId, patientId);
        patients.desactiver(patientId);
        LOG.info("Patient {} retiré du suivi par le médecin {}.", patientId, demandeurId);
    }

    /**
     * PAT-14, ORC-16 : mise à jour de la fiche ou « aucun changement », toujours inscrite dans l'historique.
     * Le référent écrit ; le médecin de garde seulement par un appel interne de l'orchestrateur (sans
     * X-Medecin-Role, que la Gateway ajoute toujours) portant l'alerte transmise qui l'a produit.
     */
    @Transactional
    public FicheMedicale modifierFiche(UUID demandeurId, boolean appelInterne, UUID patientId, boolean aucunChangement,
                                       String resume, String antecedents, String allergies,
                                       List<Traitement> traitements, UUID alerteId) {
        Medecin demandeur = demandeur(demandeurId);
        Patient p = patients.parId(patientId).orElseThrow(() -> ErreurMetier.patientIntrouvable(patientId));
        boolean garde = demandeur.role() == Role.GARDE && appelInterne && alerteId != null;
        if (!p.medecinId().equals(demandeurId) && !garde) {
            LOG.warn("Fiche de {} non modifiable par le médecin {}.", patientId, demandeurId);
            throw ErreurMetier.accesRefuse();
        }
        String texte = resume == null || resume.isBlank() ? null : resume.strip();
        if (!aucunChangement && texte == null) {
            throw new ErreurMetier(ErreurMetier.DONNEES_INVALIDES,
                    "Indiquez « aucun changement » ou résumez les modifications de la fiche médicale.");
        }
        Instant maintenant = Instant.now(horloge).truncatedTo(ChronoUnit.MILLIS);
        if (!aucunChangement && (antecedents != null || allergies != null)) {
            patients.majInformations(patientId, antecedents, allergies, maintenant);
        }
        if (!aucunChangement) {
            enregistrerTraitements(patientId, traitements);
        }
        patients.insererModification(new ModificationFiche(UUID.randomUUID(), patientId, demandeurId, maintenant,
                texte, aucunChangement, alerteId));
        LOG.info("Fiche médicale de {} : {} par le médecin {}{}.", patientId,
                aucunChangement ? "aucun changement" : "modification", demandeurId, alerteId == null ? "" : " (alerte " + alerteId + ")");
        return patients.ficheMedicale(patientId);
    }

    /** Ajoute ou modifie des traitements ; aucun n'est supprimé, un arrêt est une date de fin. */
    private void enregistrerTraitements(UUID patientId, List<Traitement> traitements) {
        for (Traitement t : traitements) {
            if (t.fin() != null && t.fin().isBefore(t.debut())) {
                throw new ErreurMetier(ErreurMetier.DONNEES_INVALIDES,
                        "La fin du traitement " + t.medicament() + " précède son début.");
            }
            if (t.id() == null) {
                patients.insererTraitement(patientId, new Traitement(UUID.randomUUID(), t.medicament(), t.dose(),
                        t.frequence(), t.debut(), t.fin()));
            } else if (!patients.modifierTraitement(patientId, t)) {
                throw new ErreurMetier(ErreurMetier.DONNEES_INVALIDES, "Ce traitement n'est pas dans la fiche du patient.");
            }
        }
    }

    /** PAT-14 : mêmes droits que la fiche. */
    public List<ModificationFiche> historique(UUID demandeurId, UUID patientId) {
        consulter(demandeurId, patientId);
        return patients.historique(patientId);
    }

    private Patient duReferent(UUID demandeurId, UUID patientId) {
        demandeur(demandeurId);
        Patient p = patients.parId(patientId).orElseThrow(() -> ErreurMetier.patientIntrouvable(patientId));
        if (!p.medecinId().equals(demandeurId)) {
            LOG.warn("Écriture refusée : le médecin {} n'est pas le référent du patient {}.", demandeurId, patientId);
            throw ErreurMetier.accesRefuse();
        }
        return p;
    }

    /** PAT-07 : appelé par l'orchestrateur à chaque mesure ; seuls les patients actifs. */
    public ReferentCapteur referentParCapteur(String capteurId) {
        return patients.referentParCapteur(capteurId)
                .orElseThrow(() -> ErreurMetier.aucunPatientPourCapteur(capteurId));
    }

    private Medecin demandeur(UUID demandeurId) {
        if (demandeurId == null) {
            throw ErreurMetier.medecinNonIdentifie();
        }
        return medecins.parId(demandeurId).orElseThrow(() -> {
            LOG.warn("X-Medecin-Id {} ne correspond à aucun médecin.", demandeurId);
            return new ErreurMetier(ErreurMetier.ACCES_REFUSE, "Médecin inconnu.");
        });
    }

    /** Données de création déjà validées par l'API. */
    public record NouveauPatientDonnees(String nom, String prenom, java.time.LocalDate dateNaissance,
                                        String telephone, String adresse, String capteurId) {
    }
}
