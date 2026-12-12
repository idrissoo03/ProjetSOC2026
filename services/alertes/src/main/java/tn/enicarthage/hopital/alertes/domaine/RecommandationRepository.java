package tn.enicarthage.hopital.alertes.domaine;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecommandationRepository extends JpaRepository<Recommandation, UUID> {
    List<Recommandation> findByMedecinIdAndStatut(UUID medecinId, StatutRecommandation statut);
    List<Recommandation> findByPatientIdAndStatut(UUID patientId, StatutRecommandation statut);
}
