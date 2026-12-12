package tn.enicarthage.hopital.orchestrateur.domaine;

import java.util.UUID;

/** Entrée de enregistrerNotification (NotificationEntree). */
public record NotificationEntree(UUID alerteId, TypeDestinataire destinataire, String telephone, TypeNotification type, String contenu, StatutNotification statut) {}
