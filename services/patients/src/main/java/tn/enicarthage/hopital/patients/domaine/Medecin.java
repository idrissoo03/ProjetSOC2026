package tn.enicarthage.hopital.patients.domaine;

import java.util.UUID;

/** Ligne de la table {@code medecin}. Le hash ne sort jamais du service. */
public record Medecin(UUID id, String nom, String prenom, String login, String motDePasseHash,
                      String telephone, Role role) {

    @Override
    public String toString() {
        return "Medecin[id=" + id + ", role=" + role + "]"; // jamais le hash dans un journal
    }
}
