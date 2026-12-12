package tn.enicarthage.hopital.orchestrateur.client;

import tn.enicarthage.hopital.orchestrateur.domaine.Alerte;
import tn.enicarthage.hopital.orchestrateur.domaine.PatientSuivi;

/** Service d'ambulance (phase 2 section 1 : interface ServiceAmbulance, simulée par défaut ; ORC-12). */
public interface ServiceAmbulance {

    /** Demande une ambulance à l'adresse du patient et l'inscrit sur l'alerte ; renvoie la référence. */
    String demander(Alerte alerte, PatientSuivi patient, String telephoneReferent);
}
