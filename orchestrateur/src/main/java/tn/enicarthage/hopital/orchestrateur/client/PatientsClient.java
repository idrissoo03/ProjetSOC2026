package tn.enicarthage.hopital.orchestrateur.client;

import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tn.enicarthage.hopital.orchestrateur.config.AppelsInternes;
import tn.enicarthage.hopital.orchestrateur.domaine.MedecinGarde;
import tn.enicarthage.hopital.orchestrateur.domaine.MetierException;
import tn.enicarthage.hopital.orchestrateur.domaine.PatientSuivi;
import tn.enicarthage.hopital.orchestrateur.domaine.ProfilMedecin;
import tn.enicarthage.hopital.orchestrateur.domaine.ReferentCapteur;

/** Service Patients en REST (PATIENTS_URL, contrat contracts/openapi/patients.yaml). */
@Component
public class PatientsClient {
    static final String SERVICE = "Patients";

    private final RestClient client;

    public PatientsClient(RestClient.Builder builder, @Value("${orchestrateur.patients-url}") String url) {
        this.client = AppelsInternes.restClient(builder, url);
    }

    /** Patient actif et médecin référent d'un capteur ; vide si aucun patient actif ne le porte (PAT-07, 404). */
    public Optional<ReferentCapteur> referentParCapteur(String capteurId) {
        return AppelsInternes.lire(SERVICE, "referentParCapteur", () -> {
            try {
                return Optional.ofNullable(client.get().uri("/patients/par-capteur/{capteurId}", capteurId)
                        .retrieve().body(ReferentCapteur.class));
            } catch (HttpClientErrorException e) {
                if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                    return Optional.<ReferentCapteur>empty();
                }
                throw ErreursRest.metier(e, "DONNEES_INVALIDES");
            }
        }, ErreursRest::panne);
    }

    /**
     * Fiche d'un patient lue avec {@code X-Medecin-Id} : Patients refuse un patient d'un autre médecin.
     * 403 → ACCES_REFUSE, 404 → PATIENT_INTROUVABLE (phase 2 sections 10 et 11).
     */
    public PatientSuivi patientDuMedecin(UUID medecinId, UUID patientId) {
        PatientSuivi p = AppelsInternes.lire(SERVICE, "patientDuMedecin", () -> {
            try {
                return client.get().uri("/patients/{id}", patientId).header("X-Medecin-Id", medecinId.toString())
                        .retrieve().body(PatientSuivi.class);
            } catch (HttpClientErrorException e) {
                if (e.getStatusCode() == HttpStatus.FORBIDDEN) {
                    throw new MetierException("ACCES_REFUSE", "Ce patient n'est pas suivi par ce médecin.");
                }
                if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                    throw new MetierException("PATIENT_INTROUVABLE", "Patient introuvable.");
                }
                throw ErreursRest.metier(e, "DONNEES_INVALIDES");
            }
        }, ErreursRest::panne);
        if (p == null || (p.medecinId() != null && !p.medecinId().equals(medecinId))) {
            throw new MetierException("ACCES_REFUSE", "Ce patient n'est pas suivi par ce médecin.");
        }
        return p;
    }

    /** Profil d'un médecin (GET /medecins/{id}, B1) ; vide s'il est inconnu (404 MEDECIN_INTROUVABLE). */
    public Optional<ProfilMedecin> medecin(UUID medecinId) {
        return AppelsInternes.lire(SERVICE, "medecin", () -> {
            try {
                return Optional.ofNullable(client.get().uri("/medecins/{id}", medecinId)
                        .retrieve().body(ProfilMedecin.class));
            } catch (HttpClientErrorException e) {
                if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                    return Optional.<ProfilMedecin>empty();
                }
                throw ErreursRest.metier(e, "DONNEES_INVALIDES");
            }
        }, ErreursRest::panne);
    }

    /**
     * PUT /patients/{id}/fiche-medicale (PAT-14, ORC-16) au nom du médecin qui remplit le compte rendu,
     * avec l'alerte d'origine. Écriture : un seul essai. Appel interne, donc sans X-Medecin-Role : Patients
     * accepte alors le médecin de garde pour une alerte qui lui a été transmise (vérifié par l'orchestrateur).
     */
    public void modifierFiche(UUID medecinId, UUID patientId, boolean aucunChangement, String resume,
                              String antecedents, String allergies,
                              java.util.List<tn.enicarthage.hopital.orchestrateur.domaine.TraitementSaisi> traitements, UUID alerteId) {
        java.util.Map<String, Object> corps = new java.util.HashMap<>();
        corps.put("aucunChangement", aucunChangement);
        corps.put("resume", resume);
        corps.put("antecedents", antecedents);
        corps.put("allergies", allergies);
        corps.put("traitements", traitements);
        corps.put("alerteId", alerteId);
        AppelsInternes.ecrire(SERVICE, "modifierFiche", () -> {
            try {
                return client.put().uri("/patients/{id}/fiche-medicale", patientId)
                        .header("X-Medecin-Id", medecinId.toString())
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON).body(corps)
                        .retrieve().toBodilessEntity();
            } catch (HttpClientErrorException e) {
                if (e.getStatusCode() == HttpStatus.FORBIDDEN) {
                    throw new MetierException("ACCES_REFUSE", "Ce patient n'est pas suivi par ce médecin.");
                }
                throw ErreursRest.metier(e, "DONNEES_INVALIDES");
            }
        }, ErreursRest::panne);
    }

    /** Téléphone d'un médecin ; null s'il est inconnu. */
    public String telephoneMedecin(UUID medecinId) {
        return medecin(medecinId).map(ProfilMedecin::telephone).orElse(null);
    }

    /** Médecin de garde et son téléphone ; vide s'il n'y en a pas (PAT-11, 404 MEDECIN_INTROUVABLE). */
    public Optional<MedecinGarde> medecinDeGarde() {
        return AppelsInternes.lire(SERVICE, "medecinDeGarde", () -> {
            try {
                return Optional.ofNullable(client.get().uri("/interne/medecins/garde")
                        .retrieve().body(MedecinGarde.class));
            } catch (HttpClientErrorException e) {
                if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                    return Optional.<MedecinGarde>empty();
                }
                throw ErreursRest.metier(e, "DONNEES_INVALIDES");
            }
        }, ErreursRest::panne);
    }
}
