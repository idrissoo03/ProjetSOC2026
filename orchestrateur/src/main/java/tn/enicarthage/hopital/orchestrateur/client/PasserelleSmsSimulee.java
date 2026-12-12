package tn.enicarthage.hopital.orchestrateur.client;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.enicarthage.hopital.orchestrateur.domaine.NotificationEntree;
import tn.enicarthage.hopital.orchestrateur.domaine.StatutNotification;
import tn.enicarthage.hopital.orchestrateur.domaine.TypeDestinataire;
import tn.enicarthage.hopital.orchestrateur.domaine.TypeNotification;

/** Passerelle simulée (SMS_MODE=simule, valeur par défaut) : le SMS est journalisé, pas envoyé. */
@Component
@ConditionalOnProperty(name = "orchestrateur.sms-mode", havingValue = "simule", matchIfMissing = true)
public class PasserelleSmsSimulee implements PasserelleSms {
    private static final Logger LOG = LoggerFactory.getLogger(PasserelleSmsSimulee.class);

    private final AlertesClient alertes;

    public PasserelleSmsSimulee(AlertesClient alertes) {
        this.alertes = alertes;
    }

    @Override
    public void envoyer(UUID alerteId, TypeDestinataire destinataire, String telephone, TypeNotification type, String texte) {
        LOG.info("[SMS SIMULÉ] à {} : {}", telephone, texte);
        alertes.enregistrerNotification(new NotificationEntree(alerteId, destinataire, telephone, type, texte,
                StatutNotification.ENVOYE));
    }
}
