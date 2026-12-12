package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.LocalDate;
import java.util.UUID;

/** Traitement saisi dans un compte rendu, transmis à Patients qui le valide (ORC-16, WEB-16). */
public record TraitementSaisi(UUID id, String medicament, String dose, String frequence, LocalDate debut, LocalDate fin) {}
