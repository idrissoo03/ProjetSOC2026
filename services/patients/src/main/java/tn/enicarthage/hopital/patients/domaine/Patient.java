package tn.enicarthage.hopital.patients.domaine;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Ligne de la table {@code patient}. */
public record Patient(UUID id, String nom, String prenom, LocalDate dateNaissance, String telephone,
                      String adresse, String capteurId, UUID medecinId, boolean actif, Instant creeLe) {
}
