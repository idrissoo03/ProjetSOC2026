package tn.enicarthage.hopital.orchestrateur.domaine;

import java.util.UUID;

/** Patient actif et médecin référent d'un capteur (Patients, GET /patients/par-capteur/{capteurId}, PAT-07). */
public record ReferentCapteur(UUID patientId, UUID medecinId, String telephoneMedecin, String nomPatient, String prenomPatient, String adresse) {}
