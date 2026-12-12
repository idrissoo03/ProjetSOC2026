package tn.enicarthage.hopital.rendezvous.domaine;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RendezVousRepository extends JpaRepository<RendezVousEntite, UUID> {
    List<RendezVousEntite> findByMedecinIdAndStatut(UUID medecinId, String statut);

    // ConsulterAgenda (RDV-06) : début dans [debut, fin), triés par début
    List<RendezVousEntite> findByMedecinIdAndDebutGreaterThanEqualAndDebutLessThanOrderByDebut(
            UUID medecinId, OffsetDateTime debut, OffsetDateTime fin);

    List<RendezVousEntite> findByPatientIdAndDebutGreaterThanEqualAndDebutLessThanOrderByDebut(
            UUID patientId, OffsetDateTime debut, OffsetDateTime fin);

    List<RendezVousEntite> findByMedecinIdAndPatientIdAndDebutGreaterThanEqualAndDebutLessThanOrderByDebut(
            UUID medecinId, UUID patientId, OffsetDateTime debut, OffsetDateTime fin);
}
