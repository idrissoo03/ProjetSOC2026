package tn.enicarthage.hopital.rendezvous.domaine;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "rendez_vous")
public class RendezVousEntite {
    @Id public UUID id;
    @Column(name = "medecin_id") public UUID medecinId;
    @Column(name = "patient_id") public UUID patientId;
    public OffsetDateTime debut;
    public OffsetDateTime fin;
    public String forme;
    public String motif;
    public boolean urgence;
    public String statut;
    @Column(name = "cree_le") public OffsetDateTime creeLe;
    @Column(name = "motif_annulation") public String motifAnnulation;
    @Column(name = "annule_le") public OffsetDateTime annuleLe;
}
