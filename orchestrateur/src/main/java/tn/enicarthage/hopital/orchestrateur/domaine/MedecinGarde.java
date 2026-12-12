package tn.enicarthage.hopital.orchestrateur.domaine;

import java.util.UUID;

/** Médecin de garde (Patients, GET /interne/medecins/garde, PAT-11). */
public record MedecinGarde(UUID id, String telephone) {}
