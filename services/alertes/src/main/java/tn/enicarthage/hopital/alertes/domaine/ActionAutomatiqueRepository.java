package tn.enicarthage.hopital.alertes.domaine;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActionAutomatiqueRepository extends JpaRepository<ActionAutomatique, UUID> {
    List<ActionAutomatique> findByAlerteIdOrderByDate(UUID alerteId);
}
