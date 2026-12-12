package tn.enicarthage.hopital.orchestrateur.client;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tn.enicarthage.hopital.orchestrateur.domaine.*;

/**
 * Ambulance simulée : journalise la demande au lieu d'envoyer un véhicule (ORC-12), puis l'inscrit sur
 * l'alerte avec enregistrerNotification de type AMBULANCE (phase 2 section 3, étape 6).
 */
@Component
public class ServiceAmbulanceSimule implements ServiceAmbulance {
    private static final Logger LOG = LoggerFactory.getLogger(ServiceAmbulanceSimule.class);

    public record Demande(String reference, UUID alerteId, UUID patientId, String adresse, Instant heure) {}

    private final AlertesClient alertes;
    private final Clock horloge;
    private final List<Demande> demandes = new CopyOnWriteArrayList<>();

    public ServiceAmbulanceSimule(AlertesClient alertes, Clock horloge) {
        this.alertes = alertes;
        this.horloge = horloge;
    }

    @Override
    public String demander(Alerte alerte, PatientSuivi patient, String telephoneReferent) {
        Instant heure = horloge.instant();
        Demande d = new Demande("AMB-" + UUID.randomUUID().toString().substring(0, 8), alerte.id(), patient.id(),
                patient.adresse(), heure);
        demandes.add(d);
        LOG.info("[AMBULANCE SIMULÉE] patient {} {} – {} – {}", patient.prenom(), patient.nom(), patient.adresse(), heure);
        alertes.enregistrerNotification(new NotificationEntree(alerte.id(), TypeDestinataire.MEDECIN,
                telephoneReferent == null ? "inconnu" : telephoneReferent, TypeNotification.AMBULANCE,
                "Ambulance simulée " + d.reference() + " demandée pour " + patient.prenom() + " " + patient.nom()
                        + " à l'adresse : " + patient.adresse() + ".", StatutNotification.ENVOYE));
        return d.reference();
    }

    public List<Demande> demandes() {
        return List.copyOf(demandes);
    }
}
