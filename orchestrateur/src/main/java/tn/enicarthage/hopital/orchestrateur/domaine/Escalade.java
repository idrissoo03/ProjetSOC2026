package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tn.enicarthage.hopital.orchestrateur.client.AlertesClient;
import tn.enicarthage.hopital.orchestrateur.client.PasserelleSms;
import tn.enicarthage.hopital.orchestrateur.client.PatientsClient;
import tn.enicarthage.hopital.orchestrateur.client.ServiceAmbulance;
import tn.enicarthage.hopital.orchestrateur.config.FiltreCorrelationId;

/**
 * Escalade des alertes Critique (phase 2 section 3, ORC-09). Aucun état en mémoire : à chaque passage,
 * les alertes ouvertes sont relues dans Alertes. escaladerAlerte(id, palier) est appelé AVANT toute
 * action : PALIER_DEJA_ATTEINT veut dire qu'un autre passage l'a déjà fait, et rien n'est refait.
 */
@Service
public class Escalade {
    private static final Logger LOG = LoggerFactory.getLogger(Escalade.class);

    private final AlertesClient alertes;
    private final PatientsClient patients;
    private final PasserelleSms sms;
    private final ServiceAmbulance ambulance;
    private final tn.enicarthage.hopital.orchestrateur.client.ConstantesClient constantes;
    private final Clock horloge;
    private final List<Duration> paliers;

    public Escalade(AlertesClient alertes, PatientsClient patients, PasserelleSms sms, ServiceAmbulance ambulance,
                    tn.enicarthage.hopital.orchestrateur.client.ConstantesClient constantes,
                    Clock horloge, @Value("${orchestrateur.escalade.critique-minutes}") String critiqueMinutes) {
        this.alertes = alertes;
        this.patients = patients;
        this.sms = sms;
        this.ambulance = ambulance;
        this.constantes = constantes;
        this.horloge = horloge;
        this.paliers = Arrays.stream(critiqueMinutes.split(",")).map(String::trim)
                .map(m -> Duration.ofMinutes(Long.parseLong(m))).toList();
    }

    /** Délais des paliers en minutes après la création de l'alerte Critique (ORC-08), pour le client Web (WEB-14). */
    public List<Long> paliersCritiqueMinutes() {
        return paliers.stream().map(Duration::toMinutes).toList();
    }

    @Scheduled(fixedDelayString = "${orchestrateur.escalade.verification-secondes}",
            initialDelayString = "${orchestrateur.escalade.verification-secondes}",
            timeUnit = java.util.concurrent.TimeUnit.SECONDS)
    public void verifier() {
        List<Alerte> ouvertes;
        try {
            ouvertes = alertes.alertes(null, StatutAlerte.OUVERTE);
        } catch (RuntimeException e) {
            LOG.error("Escalade : alertes ouvertes illisibles, nouvel essai au prochain passage : {}", e.getMessage());
            return;
        }
        Instant maintenant = horloge.instant();
        for (Alerte a : ouvertes) {
            if (a.niveau() != Niveau.CRITIQUE || a.decision() != null
                    || (a.pauseJusqua() != null && a.pauseJusqua().isAfter(maintenant))) {
                continue;
            }
            int palier = a.palier() + 1;
            if (palier > paliers.size() || maintenant.isBefore(a.creeLe().plus(paliers.get(palier - 1)))) {
                continue;
            }
            MDC.put(FiltreCorrelationId.CLE_MDC, java.util.UUID.randomUUID().toString());
            try {
                executer(a, palier);
            } catch (RuntimeException e) {
                LOG.error("Escalade de l'alerte {} au palier {} en échec : {}", a.id(), palier, e.getMessage());
            } finally {
                MDC.remove(FiltreCorrelationId.CLE_MDC);
            }
        }
    }

    private void executer(Alerte a, int palier) {
        PatientSuivi patient = patients.patientDuMedecin(a.medecinId(), a.patientId());
        if (etatAmeliore(a, patient)) {
            return;
        }
        try {
            alertes.escaladerAlerte(a.id(), palier);
        } catch (MetierException e) {
            if ("PALIER_DEJA_ATTEINT".equals(e.code())) {
                LOG.info("Alerte {} : palier {} déjà atteint, rien n'est refait.", a.id(), palier);
                return;
            }
            throw e;
        }
        String telephoneReferent = patients.telephoneMedecin(a.medecinId());
        if (palier == 1) {
            sms.envoyer(a.id(), TypeDestinataire.MEDECIN, telephoneReferent, TypeNotification.RELANCE_MEDECIN,
                    TextesSms.relanceCritique(patient.prenom(), patient.nom(), paliers.get(0).toMinutes()));
            patients.medecinDeGarde().ifPresentOrElse(
                    g -> sms.envoyer(a.id(), TypeDestinataire.GARDE, g.telephone(), TypeNotification.TRANSMISSION_GARDE,
                            TextesSms.transmissionCritique(patient.prenom(), patient.nom())),
                    () -> LOG.error("Alerte {} : aucun médecin de garde, transmission impossible.", a.id()));
        } else {
            ambulance.demander(a, patient, telephoneReferent);
        }
        LOG.info("Alerte {} escaladée au palier {}.", a.id(), palier);
    }

    /**
     * ORC-10 : juste avant le palier, relit la dernière évaluation du patient et l'état du capteur. Si le
     * niveau est redescendu sous celui de l'alerte et que le capteur n'est pas silencieux, le palier n'est
     * pas exécuté : l'alerte affiche « état amélioré » et un médecin doit encore décider.
     */
    private boolean etatAmeliore(Alerte a, PatientSuivi patient) {
        Optional<Evaluation> derniere = alertes.derniereEvaluation(a.patientId());
        if (derniere.isEmpty() || derniere.get().niveau().compareTo(a.niveau()) >= 0) {
            return false;
        }
        StatutCapteur capteur = constantes.statutCapteur(patient.capteurId());
        if (capteur.silencieux()) {
            return false;
        }
        LOG.info("Alerte {} : état amélioré ({} après {}), capteur actif : palier non exécuté (ORC-10).",
                a.id(), derniere.get().niveau(), a.niveau());
        return true;
    }
}
