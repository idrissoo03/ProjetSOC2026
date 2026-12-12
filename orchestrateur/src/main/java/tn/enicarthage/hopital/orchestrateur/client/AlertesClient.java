package tn.enicarthage.hopital.orchestrateur.client;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import tn.enicarthage.hopital.orchestrateur.domaine.*;

/**
 * Service Alertes et suivi (contrat GraphQL, phase 2 section 7). Les noms reprennent exactement
 * ceux des mutations et de la requête. Implémentations : {@link AlertesGraphQlClient} (vrai service)
 * et {@link AlertesClientMemoire} (profil « mock »).
 */
public interface AlertesClient {

    /** ALE-01. */
    Evaluation enregistrerEvaluation(EvaluationEntree entree);

    /** ALE-02, ALE-03 : vide (sans erreur) si une alerte ouverte de niveau égal ou supérieur existe déjà. */
    Optional<Alerte> creerAlerte(UUID evaluationId);

    /** Verrou d'escalade (NFR-13) : MetierException PALIER_DEJA_ATTEINT si ce palier existe déjà. */
    Alerte escaladerAlerte(UUID id, int palier);

    /** ALE-07 ; {@code commentaire} peut être null. */
    Alerte deciderAlerte(UUID id, DecisionAlerte decision, String commentaire);

    /** ALE-09. */
    Recommandation enregistrerRecommandation(RecommandationEntree entree);

    Recommandation accepterRecommandation(UUID id, UUID rendezVousId);

    /** Vrai si le journal de l'alerte porte déjà une ambulance demandée avec succès (ALE-14, lecture). */
    boolean ambulanceDemandee(UUID alerteId);

    /** ALE-14. */
    Notification enregistrerNotification(NotificationEntree entree);

    /** Mutation refuserRecommandation (écriture). */
    Recommandation refuserRecommandation(UUID id);

    /** Mutation suspendreEscalade (écriture) : pause après un appel, journalisée APPEL_LANCE par Alertes. */
    Alerte suspendreEscalade(UUID id);

    /** Mutation enregistrerCompteRendu (écriture) : Alertes clôture l'alerte dans la même opération. */
    Alerte enregistrerCompteRendu(UUID id, boolean aucunChangement, String resume);

    /** Mutation cloturerAlerte (écriture) : refusée (COMPTE_RENDU_REQUIS) sans compte rendu. */
    Alerte cloturerAlerte(UUID id);

    /** Query evaluations(patientId, limite: 1) (lecture) : dernière évaluation du patient. */
    Optional<Evaluation> derniereEvaluation(UUID patientId);

    /** Query alerte(id) (lecture) ; vide si elle n'existe pas. */
    Optional<Alerte> alerte(UUID id);

    /** Query recommandation(id) (lecture) ; vide si elle n'existe pas. */
    Optional<Recommandation> recommandation(UUID id);

    /** ALE-06 : alertes d'un médecin, filtrées par statut si {@code statut} n'est pas null. */
    List<Alerte> alertes(UUID medecinId, StatutAlerte statut);
}
