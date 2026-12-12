package tn.enicarthage.hopital.orchestrateur.client;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tn.enicarthage.hopital.orchestrateur.domaine.*;

/**
 * Doublure en mémoire d'Alertes (profil « mock », phase 2 section 12 règle 6). Journalise chaque appel
 * reçu et applique les mêmes règles que le vrai service : anti-doublon de creerAlerte (ALE-03),
 * verrou PALIER_DEJA_ATTEINT (NFR-13), transmission à la garde au palier 1 (Critique) ou 2 (Urgent).
 */
@Component
@Profile("mock")
public class AlertesClientMemoire implements AlertesClient {
    private static final Logger LOG = LoggerFactory.getLogger(AlertesClientMemoire.class);

    private record EvaluationStockee(Evaluation evaluation, UUID medecinId) {}

    private record AlerteStockee(Alerte alerte, UUID medecinId) {}

    private final Map<UUID, EvaluationStockee> evaluations = new LinkedHashMap<>();
    private final Map<UUID, AlerteStockee> alertes = new LinkedHashMap<>();
    private final Map<UUID, Recommandation> recommandations = new LinkedHashMap<>();
    private final List<Notification> notifications = new ArrayList<>();

    @Override
    public synchronized Evaluation enregistrerEvaluation(EvaluationEntree entree) {
        LOG.info("[mock Alertes] enregistrerEvaluation reçu : {}", entree);
        Evaluation e = new Evaluation(UUID.randomUUID(), entree.patientId(), entree.horodatage(), entree.details(),
                entree.scoreTotal(), entree.niveau(), entree.aggravation(), entree.explication());
        evaluations.put(e.id(), new EvaluationStockee(e, entree.medecinId()));
        return e;
    }

    @Override
    public synchronized Optional<Alerte> creerAlerte(UUID evaluationId) {
        LOG.info("[mock Alertes] creerAlerte reçu : evaluationId={}", evaluationId);
        EvaluationStockee stockee = evaluations.get(evaluationId);
        if (stockee == null) {
            throw new MetierException("DONNEES_INVALIDES", "Évaluation introuvable.");
        }
        Evaluation e = stockee.evaluation();
        boolean dejaCouverte = alertes.values().stream().map(AlerteStockee::alerte)
                .anyMatch(a -> a.patientId().equals(e.patientId()) && a.statut() == StatutAlerte.OUVERTE
                        && a.niveau().compareTo(e.niveau()) >= 0);
        if (dejaCouverte) {
            LOG.info("[mock Alertes] creerAlerte : alerte ouverte de niveau égal ou supérieur déjà présente, null renvoyé");
            return Optional.empty();
        }
        Alerte a = new Alerte(UUID.randomUUID(), e.patientId(), e.niveau(), StatutAlerte.OUVERTE, maintenant(),
                null, null, 0, null, null, null, stockee.medecinId());
        alertes.put(a.id(), new AlerteStockee(a, stockee.medecinId()));
        return Optional.of(a);
    }

    @Override
    public synchronized Alerte escaladerAlerte(UUID id, int palier) {
        LOG.info("[mock Alertes] escaladerAlerte reçu : id={}, palier={}", id, palier);
        AlerteStockee s = lire(id);
        Alerte a = s.alerte();
        if (a.statut() != StatutAlerte.OUVERTE) {
            throw new MetierException("DONNEES_INVALIDES", "L'alerte n'est plus ouverte.");
        }
        if (palier <= a.palier()) {
            throw new MetierException("PALIER_DEJA_ATTEINT", "Ce palier a déjà été exécuté.");
        }
        Instant garde = a.transmiseGardeLe() == null && palier >= (a.niveau() == Niveau.URGENT ? 2 : 1)
                ? maintenant() : a.transmiseGardeLe();
        return remplacer(s, new Alerte(a.id(), a.patientId(), a.niveau(), a.statut(), a.creeLe(), a.decision(),
                a.decisionLe(), palier, maintenant(), garde, a.pauseJusqua(), a.medecinId()));
    }

    @Override
    public synchronized Alerte deciderAlerte(UUID id, DecisionAlerte decision, String commentaire) {
        LOG.info("[mock Alertes] deciderAlerte reçu : id={}, decision={}, commentaire={}", id, decision, commentaire);
        AlerteStockee s = lire(id);
        Alerte a = s.alerte();
        if (a.statut() != StatutAlerte.OUVERTE) {
            throw new MetierException("DONNEES_INVALIDES", "Cette alerte a déjà été décidée.");
        }
        return remplacer(s, new Alerte(a.id(), a.patientId(), a.niveau(), StatutAlerte.DECIDEE, a.creeLe(), decision,
                maintenant(), a.palier(), a.palierLe(), a.transmiseGardeLe(), a.pauseJusqua(), a.medecinId()));
    }

    @Override
    public synchronized Recommandation enregistrerRecommandation(RecommandationEntree entree) {
        LOG.info("[mock Alertes] enregistrerRecommandation reçu : {}", entree);
        Recommandation r = new Recommandation(UUID.randomUUID(), entree.patientId(), entree.delaiMaxHeures(),
                entree.forme(), entree.motif(), entree.creneauProposeDebut(), StatutRecommandation.PROPOSEE, null);
        recommandations.put(r.id(), r);
        return r;
    }

    @Override
    public synchronized Recommandation refuserRecommandation(UUID id) {
        LOG.info("[mock Alertes] refuserRecommandation reçu : id={}", id);
        Recommandation r = recommandations.get(id);
        if (r == null) {
            throw new MetierException("DONNEES_INVALIDES", "Recommandation introuvable.");
        }
        if (r.statut() != StatutRecommandation.PROPOSEE) {
            throw new MetierException("DONNEES_INVALIDES", "Cette recommandation a déjà été traitée.");
        }
        Recommandation refusee = new Recommandation(r.id(), r.patientId(), r.delaiMaxHeures(), r.forme(), r.motif(),
                r.creneauProposeDebut(), StatutRecommandation.REFUSEE, null);
        recommandations.put(id, refusee);
        return refusee;
    }

    private final java.util.Set<UUID> comptesRendus = new java.util.HashSet<>();

    @Override
    public synchronized Alerte suspendreEscalade(UUID id) {
        LOG.info("[mock Alertes] suspendreEscalade reçu : id={}", id);
        AlerteStockee s = stockee(id);
        Alerte a = s.alerte();
        if (a.statut() != StatutAlerte.OUVERTE) {
            throw new MetierException("DONNEES_INVALIDES", "Seule une alerte ouverte peut être suspendue.");
        }
        return remplacer(s, avecStatut(a, a.statut(), maintenant().plus(java.time.Duration.ofMinutes(5))));
    }

    @Override
    public synchronized Alerte enregistrerCompteRendu(UUID id, boolean aucunChangement, String resume) {
        LOG.info("[mock Alertes] enregistrerCompteRendu reçu : id={}, aucunChangement={}", id, aucunChangement);
        AlerteStockee s = stockee(id);
        if (s.alerte().statut() != StatutAlerte.DECIDEE) {
            throw new MetierException("DONNEES_INVALIDES", "Le compte rendu se remplit après la décision, une seule fois.");
        }
        if (!aucunChangement && (resume == null || resume.isBlank())) {
            throw new MetierException("DONNEES_INVALIDES",
                    "Indiquez « aucun changement » ou résumez les modifications de la fiche médicale.");
        }
        comptesRendus.add(id);
        return remplacer(s, avecStatut(s.alerte(), StatutAlerte.CLOTUREE, s.alerte().pauseJusqua()));
    }

    @Override
    public synchronized Alerte cloturerAlerte(UUID id) {
        LOG.info("[mock Alertes] cloturerAlerte reçu : id={}", id);
        AlerteStockee s = stockee(id);
        if (s.alerte().statut() == StatutAlerte.CLOTUREE) {
            throw new MetierException("DONNEES_INVALIDES", "Cette alerte est déjà clôturée.");
        }
        if (!comptesRendus.contains(id)) {
            throw new MetierException("COMPTE_RENDU_REQUIS",
                    "Impossible de clôturer : remplissez d'abord le compte rendu de cette alerte.");
        }
        return remplacer(s, avecStatut(s.alerte(), StatutAlerte.CLOTUREE, s.alerte().pauseJusqua()));
    }

    private AlerteStockee stockee(UUID id) {
        AlerteStockee s = alertes.get(id);
        if (s == null) {
            throw new MetierException("DONNEES_INVALIDES", "Alerte introuvable.");
        }
        return s;
    }

    private static Alerte avecStatut(Alerte a, StatutAlerte statut, Instant pause) {
        return new Alerte(a.id(), a.patientId(), a.niveau(), statut, a.creeLe(), a.decision(), a.decisionLe(),
                a.palier(), a.palierLe(), a.transmiseGardeLe(), pause, a.medecinId());
    }

    @Override
    public synchronized Optional<Alerte> alerte(UUID id) {
        return Optional.ofNullable(alertes.get(id)).map(AlerteStockee::alerte);
    }

    @Override
    public synchronized Optional<Recommandation> recommandation(UUID id) {
        return Optional.ofNullable(recommandations.get(id));
    }

    @Override
    public synchronized Recommandation accepterRecommandation(UUID id, UUID rendezVousId) {
        LOG.info("[mock Alertes] accepterRecommandation reçu : id={}, rendezVousId={}", id, rendezVousId);
        Recommandation r = recommandations.get(id);
        if (r == null) {
            throw new MetierException("DONNEES_INVALIDES", "Recommandation introuvable.");
        }
        if (r.statut() != StatutRecommandation.PROPOSEE) {
            throw new MetierException("DONNEES_INVALIDES", "Cette recommandation a déjà été traitée.");
        }
        Recommandation acceptee = new Recommandation(r.id(), r.patientId(), r.delaiMaxHeures(), r.forme(), r.motif(),
                r.creneauProposeDebut(), StatutRecommandation.ACCEPTEE, rendezVousId);
        recommandations.put(id, acceptee);
        return acceptee;
    }

    @Override
    public synchronized boolean ambulanceDemandee(UUID alerteId) {
        return notifications.stream().anyMatch(n -> n.alerteId().equals(alerteId)
                && n.type() == tn.enicarthage.hopital.orchestrateur.domaine.TypeNotification.AMBULANCE
                && n.statut() == tn.enicarthage.hopital.orchestrateur.domaine.StatutNotification.ENVOYE);
    }

    @Override
    public synchronized Notification enregistrerNotification(NotificationEntree entree) {
        LOG.info("[mock Alertes] enregistrerNotification reçu : {}", entree);
        lire(entree.alerteId());
        Notification n = new Notification(UUID.randomUUID(), entree.alerteId(), entree.destinataire(),
                entree.telephone(), entree.type(), entree.contenu(), entree.statut(), maintenant());
        notifications.add(n);
        return n;
    }

    @Override
    public synchronized List<Alerte> alertes(UUID medecinId, StatutAlerte statut) {
        LOG.info("[mock Alertes] alertes reçu : medecinId={}, statut={}", medecinId, statut);
        return alertes.values().stream()
                .filter(s -> medecinId == null || s.medecinId().equals(medecinId))
                .map(AlerteStockee::alerte)
                .filter(a -> statut == null || a.statut() == statut)
                .toList();
    }

    @Override
    public synchronized Optional<Evaluation> derniereEvaluation(UUID patientId) {
        return evaluations.values().stream().map(EvaluationStockee::evaluation)
                .filter(e -> e.patientId().equals(patientId))
                .max(java.util.Comparator.comparing(Evaluation::horodatage));
    }

    /** Évaluations enregistrées d'un patient, pour les tests et le débogage. */
    public synchronized List<Evaluation> evaluations(UUID patientId) {
        return evaluations.values().stream().map(EvaluationStockee::evaluation)
                .filter(e -> e.patientId().equals(patientId)).toList();
    }

    /** Recommandations enregistrées d'un patient, pour les tests et le débogage. */
    public synchronized List<Recommandation> recommandations(UUID patientId) {
        return recommandations.values().stream().filter(r -> r.patientId().equals(patientId)).toList();
    }

    /** Journal enregistré, pour les tests et le débogage. */
    public synchronized List<Notification> notifications(UUID alerteId) {
        return notifications.stream().filter(n -> n.alerteId().equals(alerteId)).toList();
    }

    private AlerteStockee lire(UUID id) {
        AlerteStockee s = alertes.get(id);
        if (s == null) {
            throw new MetierException("DONNEES_INVALIDES", "Alerte introuvable.");
        }
        return s;
    }

    private Alerte remplacer(AlerteStockee s, Alerte nouvelle) {
        alertes.put(nouvelle.id(), new AlerteStockee(nouvelle, s.medecinId()));
        return nouvelle;
    }

    private static Instant maintenant() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }
}
