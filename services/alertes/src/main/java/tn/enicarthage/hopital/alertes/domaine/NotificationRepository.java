package tn.enicarthage.hopital.alertes.domaine;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    List<Notification> findByAlerteIdOrderByEnvoyeLe(UUID alerteId);
}
