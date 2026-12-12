package tn.enicarthage.hopital.orchestrateur.domaine;

import java.time.Instant;
import java.util.UUID;

/** Ligne du journal d'intervention enregistrée dans Alertes. */
public record Notification(UUID id, UUID alerteId, TypeDestinataire destinataire, String telephone, TypeNotification type, String contenu, StatutNotification statut, Instant envoyeLe) {}
