package tn.enicarthage.hopital.alertes.domaine;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Compte rendu d'une alerte décidée, obligatoire pour la clôturer (phase 2 section 4). */
@Entity
@Table(name = "compte_rendu")
public class CompteRendu {
    @Id public UUID id;
    @Column(name = "alerte_id") public UUID alerteId;
    @Column(name = "medecin_id") public UUID medecinId;
    public OffsetDateTime date;
    @Column(name = "aucun_changement") public boolean aucunChangement;
    public String resume;
}
