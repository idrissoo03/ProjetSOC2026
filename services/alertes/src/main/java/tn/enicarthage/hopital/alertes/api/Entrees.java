package tn.enicarthage.hopital.alertes.api;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import tn.enicarthage.hopital.alertes.domaine.*;

public final class Entrees {
    private Entrees() {}

    public record EvaluationEntree(UUID patientId, UUID medecinId, OffsetDateTime horodatage,
                                   List<PointsConstante> details, int scoreTotal, Niveau niveau,
                                   boolean aggravation, String explication) {}

    public record RecommandationEntree(UUID patientId, UUID medecinId, UUID evaluationId, int delaiMaxHeures,
                                       FormeRendezVous forme, String motif, OffsetDateTime creneauProposeDebut) {}

    public record NotificationEntree(UUID alerteId, TypeDestinataire destinataire, String telephone,
                                     TypeNotification type, String contenu, StatutNotification statut) {}

    public record ActionAutomatiqueEntree(String action, boolean reussie, String detail) {}

    public record CompteRenduEntree(boolean aucunChangement, String resume) {}
}
