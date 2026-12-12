package tn.enicarthage.hopital.alertes.domaine;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "evaluation")
public class Evaluation {
    @Id public UUID id;
    @Column(name = "patient_id") public UUID patientId;
    @Column(name = "medecin_id") public UUID medecinId;
    public OffsetDateTime horodatage;
    @JdbcTypeCode(SqlTypes.JSON) public List<PointsConstante> details;
    @Column(name = "score_total") public int scoreTotal;
    @Enumerated(EnumType.STRING) public Niveau niveau;
    public boolean aggravation;
    public String explication;
}
