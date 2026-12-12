package tn.enicarthage.hopital.alertes.domaine;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "alerte")
public class Alerte {
    @Id public UUID id;
    @Column(name = "patient_id") public UUID patientId;
    @Column(name = "medecin_id") public UUID medecinId;
    @Column(name = "evaluation_id") public UUID evaluationId;
    @Enumerated(EnumType.STRING) public Niveau niveau;
    @Enumerated(EnumType.STRING) public StatutAlerte statut;
    @Column(name = "cree_le") public OffsetDateTime creeLe;
    @Enumerated(EnumType.STRING) public DecisionAlerte decision;
    @Column(name = "decision_le") public OffsetDateTime decisionLe;
    public String commentaire;
    public int palier;
    @Column(name = "palier_le") public OffsetDateTime palierLe;
    @Column(name = "transmise_garde_le") public OffsetDateTime transmiseGardeLe;
    @Column(name = "pause_jusqua") public OffsetDateTime pauseJusqua;
    @Column(name = "cloturee_le") public OffsetDateTime clotureeLe;
}
