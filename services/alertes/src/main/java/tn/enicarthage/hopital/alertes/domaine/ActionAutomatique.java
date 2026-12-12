package tn.enicarthage.hopital.alertes.domaine;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "action_automatique")
public class ActionAutomatique {
    @Id public UUID id;
    @Column(name = "alerte_id") public UUID alerteId;
    public String action;
    public boolean reussie;
    public String detail;
    public OffsetDateTime date;
}
