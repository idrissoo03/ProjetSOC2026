package tn.enicarthage.hopital.orchestrateur.domaine;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.UUID;

/** Profil d'un médecin (Patients, GET /medecins/{id}). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProfilMedecin(UUID id, String nom, String prenom, String telephone, String role) {

    public boolean garde() {
        return "GARDE".equals(role);
    }
}
