package tn.enicarthage.hopital.alertes.domaine;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompteRenduRepository extends JpaRepository<CompteRendu, UUID> {
    Optional<CompteRendu> findByAlerteId(UUID alerteId);

    boolean existsByAlerteId(UUID alerteId);
}
