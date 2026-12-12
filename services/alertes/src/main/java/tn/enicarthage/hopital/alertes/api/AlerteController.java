package tn.enicarthage.hopital.alertes.api;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.graphql.data.method.annotation.*;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import tn.enicarthage.hopital.alertes.api.Entrees.*;
import tn.enicarthage.hopital.alertes.domaine.*;

@Controller
public class AlerteController {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(AlerteController.class);
    private final AlerteRepository alertes;
    private final EvaluationRepository evaluations;
    private final NotificationRepository notifications;
    private final ActionAutomatiqueRepository actions;
    private final Droits droits;
    private final CompteRenduRepository comptesRendus;
    private final long pauseMinutes;
    private final long silenceMinutes;

    public AlerteController(AlerteRepository alertes, EvaluationRepository evaluations,
                            NotificationRepository notifications, ActionAutomatiqueRepository actions,
                            Droits droits, CompteRenduRepository comptesRendus,
                            @Value("${alertes.pause-appel-minutes}") long pauseMinutes,
                            @Value("${alertes.silence-decision-minutes}") long silenceMinutes) {
        this.alertes = alertes;
        this.evaluations = evaluations;
        this.notifications = notifications;
        this.actions = actions;
        this.droits = droits;
        this.comptesRendus = comptesRendus;
        this.pauseMinutes = pauseMinutes;
        this.silenceMinutes = silenceMinutes;
    }

    @MutationMapping // ALE-02, ALE-03
    @Transactional
    public Alerte creerAlerte(@Argument UUID evaluationId, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.interne(demandeur);
        Evaluation e = evaluations.findById(evaluationId)
                .orElseThrow(() -> new MetierException("DONNEES_INVALIDES", "Évaluation introuvable."));
        droits.medecin(demandeur, e.medecinId);
        alertes.verrouillerPatient(e.patientId);
        boolean dejaCouverte = alertes.findByPatientIdAndStatut(e.patientId, StatutAlerte.OUVERTE).stream()
                .anyMatch(a -> a.niveau.compareTo(e.niveau) >= 0)
                // Le médecin vient de décider : pas de nouvelle alerte tant que le délai de silence court.
                || alertes.findByPatientIdAndDecisionLeAfter(e.patientId, maintenant().minusMinutes(silenceMinutes))
                        .stream().anyMatch(a -> a.niveau.compareTo(e.niveau) >= 0);
        if (dejaCouverte) {
            return null;
        }
        Alerte a = new Alerte();
        a.id = UUID.randomUUID();
        a.patientId = e.patientId;
        a.medecinId = e.medecinId;
        a.evaluationId = e.id;
        a.niveau = e.niveau;
        a.statut = StatutAlerte.OUVERTE;
        a.creeLe = maintenant();
        LOG.info("Alerte {} {} créée pour le patient {}.", a.id, a.niveau, a.patientId);
        return alertes.save(a);
    }

    /** Une alerte ; null si elle n'existe pas, ACCES_REFUSE pour un patient d'un autre médecin (ALE-11). */
    @QueryMapping(name = "alerte")
    public Alerte lireUne(@Argument UUID id, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        Alerte a = alertes.findById(id).orElse(null);
        if (a != null) {
            droits.alerte(demandeur, a);
        }
        return a;
    }

    @QueryMapping(name = "alertes") // ALE-06
    public List<Alerte> rechercher(@Argument UUID medecinId, @Argument StatutAlerte statut, @Argument Niveau niveau,
                                   @Argument UUID patientId, @Argument OffsetDateTime depuis,
                                   @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        // ALE-11 : la garde voit les alertes transmises (toutes si medecinId est le sien) ;
        // un référent ne voit que les siennes.
        boolean garde = demandeur != null && demandeur.garde();
        if (!garde) {
            droits.medecin(demandeur, medecinId);
        }
        // Sans medecinId : appel interne de l'orchestrateur (escalade, phase 2 section 3), ou la garde.
        boolean tousLesReferents = garde && (medecinId == null || medecinId.equals(demandeur.id()));
        return alertes.findAll((racine, requete, cb) -> {
            var filtres = new ArrayList<jakarta.persistence.criteria.Predicate>();
            if (!tousLesReferents && medecinId != null) filtres.add(cb.equal(racine.get("medecinId"), medecinId));
            if (garde) filtres.add(cb.isNotNull(racine.get("transmiseGardeLe")));
            if (statut != null) filtres.add(cb.equal(racine.get("statut"), statut));
            if (niveau != null) filtres.add(cb.equal(racine.get("niveau"), niveau));
            if (patientId != null) filtres.add(cb.equal(racine.get("patientId"), patientId));
            if (depuis != null) filtres.add(cb.greaterThanOrEqualTo(racine.<OffsetDateTime>get("creeLe"), depuis));
            return cb.and(filtres.toArray(jakarta.persistence.criteria.Predicate[]::new));
        }, org.springframework.data.domain.Sort.by("creeLe").descending());
    }

    @MutationMapping // ALE-13
    @Transactional
    public Alerte escaladerAlerte(@Argument UUID id, @Argument int palier, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.interne(demandeur);
        droits.alerte(demandeur, lire(id));
        if (alertes.monterPalier(id, palier) == 0) {
            Alerte actuelle = lire(id);
            if (actuelle.statut != StatutAlerte.OUVERTE) {
                throw new MetierException("DONNEES_INVALIDES", "L'alerte n'est plus ouverte.");
            }
            throw new MetierException("PALIER_DEJA_ATTEINT", "Ce palier est déjà atteint.");
        }
        Alerte a = lire(id);
        if (a.transmiseGardeLe == null && palier >= (a.niveau == Niveau.URGENT ? 2 : 1)) {
            a.transmiseGardeLe = maintenant();
        }
        return a;
    }

    @MutationMapping // ALE-07
    @Transactional
    public Alerte deciderAlerte(@Argument UUID id, @Argument DecisionAlerte decision, @Argument String commentaire,
                                @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.interne(demandeur);
        Alerte a = lire(id);
        droits.alerte(demandeur, a);
        if (a.statut != StatutAlerte.OUVERTE) {
            throw new MetierException("DONNEES_INVALIDES", "Cette alerte a déjà été traitée.");
        }
        a.statut = StatutAlerte.DECIDEE;
        a.decision = decision;
        a.decisionLe = maintenant();
        a.commentaire = commentaire;
        String suite = switch (decision) {
            case AMBULANCE_DEMANDEE -> "ambulance demandée";
            case RENDEZ_VOUS_PLANIFIE -> "rendez-vous planifié";
            case FAUSSE_ALERTE -> "fausse alerte";
        };
        journaliser(a, demandeur, TypeNotification.DECISION, "Suite choisie : " + suite + "."
                + (commentaire == null || commentaire.isBlank() ? "" : " " + commentaire));
        return a;
    }

    @MutationMapping // ALE-14 : ajout seulement, jamais de modification
    public Notification enregistrerNotification(@Argument NotificationEntree entree, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.interne(demandeur);
        droits.alerte(demandeur, lire(entree.alerteId()));
        Notification n = new Notification();
        n.id = UUID.randomUUID();
        n.alerteId = entree.alerteId();
        n.destinataire = entree.destinataire();
        n.telephone = entree.telephone();
        n.type = entree.type();
        n.contenu = entree.contenu();
        n.statut = entree.statut();
        n.envoyeLe = maintenant();
        return notifications.save(n);
    }

    @QueryMapping(name = "notifications")
    public List<Notification> journal(@Argument UUID alerteId, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.alerte(demandeur, lire(alerteId));
        return notifications.findByAlerteIdOrderByEnvoyeLe(alerteId);
    }

    @MutationMapping // ALE-13
    public Alerte enregistrerActionAutomatique(@Argument UUID alerteId, @Argument ActionAutomatiqueEntree entree,
                                              @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.interne(demandeur);
        Alerte a = lire(alerteId);
        droits.alerte(demandeur, a);
        ActionAutomatique x = new ActionAutomatique();
        x.id = UUID.randomUUID();
        x.alerteId = alerteId;
        x.action = entree.action();
        x.reussie = entree.reussie();
        x.detail = entree.detail();
        x.date = maintenant();
        actions.save(x);
        return a;
    }

    @SchemaMapping(typeName = "Alerte")
    public Evaluation evaluation(Alerte alerte) {
        return evaluations.findById(alerte.evaluationId).orElseThrow();
    }

    @SchemaMapping(typeName = "Alerte")
    public Niveau niveauActuel(Alerte alerte) {
        return evaluations.findByPatientIdOrderByHorodatageDesc(alerte.patientId,
                org.springframework.data.domain.Limit.of(1)).get(0).niveau;
    }

    @SchemaMapping(typeName = "Alerte")
    public boolean etatAmeliore(Alerte alerte) {
        return niveauActuel(alerte).compareTo(alerte.niveau) < 0;
    }

    @SchemaMapping(typeName = "Alerte")
    public List<ActionAutomatique> actionsAutomatiques(Alerte alerte) {
        return actions.findByAlerteIdOrderByDate(alerte.id);
    }

    @SchemaMapping(typeName = "Alerte")
    public CompteRendu compteRendu(Alerte alerte) {
        return comptesRendus.findByAlerteId(alerte.id).orElse(null);
    }

    /** Clic sur Appeler : la chaîne d'escalade est suspendue jusqu'à pauseJusqua (phase 2 section 3, point 8). */
    @MutationMapping
    @Transactional
    public Alerte suspendreEscalade(@Argument UUID id, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.interne(demandeur);
        Alerte a = lire(id);
        droits.alerte(demandeur, a);
        exigerStatut(a, StatutAlerte.OUVERTE, "Seule une alerte ouverte peut être suspendue.");
        a.pauseJusqua = maintenant().plusMinutes(pauseMinutes);
        journaliser(a, demandeur, TypeNotification.APPEL_LANCE,
                "Appel lancé ; escalade suspendue jusqu'à " + a.pauseJusqua.truncatedTo(ChronoUnit.SECONDS) + ".");
        return a;
    }

    /** Palier de 240 minutes d'une alerte Urgent : elle devient Critique et sa chaîne repart du palier 0 (ALE-13). */
    @MutationMapping
    @Transactional
    public Alerte requalifierAlerte(@Argument UUID id, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.interne(demandeur);
        Alerte a = lire(id);
        droits.alerte(demandeur, a);
        exigerStatut(a, StatutAlerte.OUVERTE, "Seule une alerte ouverte peut être requalifiée.");
        if (a.niveau != Niveau.URGENT) {
            throw new MetierException("DONNEES_INVALIDES", "Seule une alerte Urgent peut être requalifiée en Critique.");
        }
        a.niveau = Niveau.CRITIQUE;
        a.palier = 0;
        a.palierLe = null;
        return a;
    }

    /** Compte rendu de l'alerte décidée, puis clôture (phase 2 section 3, flux de suite, point 5). */
    @MutationMapping
    @Transactional
    public Alerte enregistrerCompteRendu(@Argument UUID id, @Argument CompteRenduEntree entree, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.interne(demandeur);
        Alerte a = lire(id);
        droits.alerte(demandeur, a);
        exigerStatut(a, StatutAlerte.DECIDEE, "Le compte rendu se remplit après la décision, une seule fois.");
        String resume = entree.resume() == null || entree.resume().isBlank() ? null : entree.resume().strip();
        if (!entree.aucunChangement() && resume == null) {
            throw new MetierException("DONNEES_INVALIDES",
                    "Indiquez « aucun changement » ou résumez les modifications de la fiche médicale.");
        }
        if (comptesRendus.existsByAlerteId(id)) {
            throw new MetierException("DONNEES_INVALIDES", "Cette alerte a déjà un compte rendu.");
        }
        CompteRendu c = new CompteRendu();
        c.id = UUID.randomUUID();
        c.alerteId = id;
        // Le médecin connecté ; pour un appel de l'orchestrateur, le référent de l'alerte.
        c.medecinId = demandeur != null ? demandeur.id() : a.medecinId;
        c.date = maintenant();
        c.aucunChangement = entree.aucunChangement();
        c.resume = resume;
        try {
            comptesRendus.saveAndFlush(c);
        } catch (DataIntegrityViolationException doublon) { // deux envois simultanés
            throw new MetierException("DONNEES_INVALIDES", "Cette alerte a déjà un compte rendu.");
        }
        journaliser(a, demandeur, TypeNotification.COMPTE_RENDU,
                c.aucunChangement ? "Compte rendu : aucun changement." : "Compte rendu : " + resume);
        return cloturer(a, demandeur);
    }

    /** Une alerte ne passe à CLOTUREE que si un compte rendu existe (phase 2 section 4). */
    @MutationMapping // ALE-08
    @Transactional
    public Alerte cloturerAlerte(@Argument UUID id, @ContextValue(name = Demandeur.CLE, required = false) Demandeur demandeur) {
        droits.interne(demandeur);
        Alerte a = lire(id);
        droits.alerte(demandeur, a);
        if (a.statut == StatutAlerte.CLOTUREE) {
            throw new MetierException("DONNEES_INVALIDES", "Cette alerte est déjà clôturée.");
        }
        if (!comptesRendus.existsByAlerteId(id)) {
            throw new MetierException("COMPTE_RENDU_REQUIS",
                    "Impossible de clôturer : remplissez d'abord le compte rendu de cette alerte.");
        }
        return cloturer(a, demandeur);
    }

    private Alerte cloturer(Alerte a, Demandeur demandeur) {
        a.statut = StatutAlerte.CLOTUREE;
        a.clotureeLe = maintenant();
        journaliser(a, demandeur, TypeNotification.CLOTURE, "Alerte clôturée.");
        return a;
    }

    private static void exigerStatut(Alerte a, StatutAlerte attendu, String message) {
        if (a.statut != attendu) {
            throw new MetierException("DONNEES_INVALIDES", message);
        }
    }

    /** Ligne du journal d'intervention pour une action d'un médecin (pas un SMS : aucun téléphone). */
    private void journaliser(Alerte a, Demandeur demandeur, TypeNotification type, String contenu) {
        Notification n = new Notification();
        n.id = UUID.randomUUID();
        n.alerteId = a.id;
        n.destinataire = demandeur != null && demandeur.garde() ? TypeDestinataire.GARDE : TypeDestinataire.MEDECIN;
        n.telephone = "";
        n.type = type;
        n.contenu = contenu;
        n.statut = StatutNotification.ENVOYE;
        n.envoyeLe = maintenant();
        notifications.save(n);
    }

    private Alerte lire(UUID id) {
        return alertes.findById(id)
                .orElseThrow(() -> new MetierException("DONNEES_INVALIDES", "Alerte introuvable."));
    }

    private static OffsetDateTime maintenant() {
        return OffsetDateTime.now(ZoneOffset.UTC);
    }
}
