package tn.enicarthage.hopital.alertes.domaine;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "recommandation")
public class Recommandation {
    @Id public UUID id;
    @Column(name = "patient_id") public UUID patientId;
    @Column(name = "medecin_id") public UUID medecinId;
    @Column(name = "evaluation_id") public UUID evaluationId;
    @Column(name = "delai_max_heures") public int delaiMaxHeures;
    @Enumerated(EnumType.STRING) public FormeRendezVous forme;
    public String motif;
    @Column(name = "creneau_propose_debut") public OffsetDateTime creneauProposeDebut;
    @Enumerated(EnumType.STRING) public StatutRecommandation statut;
    @Column(name = "decidee_le") public OffsetDateTime decideeLe;
    @Column(name = "rendez_vous_id") public UUID rendezVousId;
}
