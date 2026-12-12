package tn.enicarthage.hopital.alertes.domaine;

import java.util.*;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.*;

public interface EvaluationRepository extends JpaRepository<Evaluation, UUID> {
    List<Evaluation> findByPatientIdOrderByHorodatageDesc(UUID patientId, Limit limite);

    @Query(value = "SELECT DISTINCT ON (patient_id) * FROM evaluation WHERE medecin_id = :medecinId "
            + "ORDER BY patient_id, horodatage DESC", nativeQuery = true)
    List<Evaluation> dernieresParPatient(UUID medecinId);
}
