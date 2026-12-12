package tn.enicarthage.hopital.alertes.domaine;

import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface AlerteRepository extends JpaRepository<Alerte, UUID>, JpaSpecificationExecutor<Alerte> {
    List<Alerte> findByPatientIdAndStatut(UUID patientId, StatutAlerte statut);

    /** Alertes du patient décidées après cet instant (ALE-03, délai de silence). */
    List<Alerte> findByPatientIdAndDecisionLeAfter(UUID patientId, java.time.OffsetDateTime instant);

    /** Le médecin de garde ne voit un patient que s'il a reçu une de ses alertes (ALE-11). */
    boolean existsByPatientIdAndTransmiseGardeLeIsNotNull(UUID patientId);

    /** Verrou d'escalade : une seule exécution par palier (NFR-13). */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Alerte a SET a.palier = :palier, a.palierLe = CURRENT_TIMESTAMP "
            + "WHERE a.id = :id AND a.palier < :palier AND a.statut = 'OUVERTE'")
    int monterPalier(UUID id, int palier);

    /** Sérialise les créations d'alerte d'un même patient (ALE-03). */
    @Query(value = "SELECT 1 FROM pg_advisory_xact_lock(hashtext(CAST(:patientId AS text)))", nativeQuery = true)
    Integer verrouillerPatient(UUID patientId);
}
