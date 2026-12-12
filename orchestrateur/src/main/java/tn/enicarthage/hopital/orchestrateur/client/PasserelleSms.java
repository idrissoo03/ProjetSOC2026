package tn.enicarthage.hopital.orchestrateur.client;

import java.util.UUID;
import tn.enicarthage.hopital.orchestrateur.domaine.TypeDestinataire;
import tn.enicarthage.hopital.orchestrateur.domaine.TypeNotification;

/**
 * Envoi d'un SMS lié à une alerte, puis enregistrement dans le journal d'intervention (ALE-14).
 * Le texte ne contient ni diagnostic ni valeur mesurée (NFR-11). Implémentation par défaut :
 * {@link PasserelleSmsSimulee} (SMS_MODE=simule).
 */
public interface PasserelleSms {

    void envoyer(UUID alerteId, TypeDestinataire destinataire, String telephone, TypeNotification type, String texte);
}
