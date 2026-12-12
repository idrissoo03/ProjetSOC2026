package tn.enicarthage.hopital.orchestrateur.domaine;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.UUID;

/** Fiche patient telle que Patients la renvoie au médecin référent (champs utiles à l'orchestrateur). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PatientSuivi(UUID id, UUID medecinId, String capteurId, String nom, String prenom, String telephone, String adresse) {}
