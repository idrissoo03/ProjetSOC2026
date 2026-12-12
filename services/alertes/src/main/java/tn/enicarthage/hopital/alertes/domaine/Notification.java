package tn.enicarthage.hopital.alertes.domaine;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "notification")
public class Notification {
    @Id public UUID id;
    @Column(name = "alerte_id") public UUID alerteId;
    @Column(name = "destinataire_type") @Enumerated(EnumType.STRING) public TypeDestinataire destinataire;
    public String telephone;
    @Enumerated(EnumType.STRING) public TypeNotification type;
    public String contenu;
    @Enumerated(EnumType.STRING) public StatutNotification statut;
    @Column(name = "envoye_le") public OffsetDateTime envoyeLe;
}
