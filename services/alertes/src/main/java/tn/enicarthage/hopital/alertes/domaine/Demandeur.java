package tn.enicarthage.hopital.alertes.domaine;

import java.util.UUID;

/**
 * Médecin à l'origine d'un appel, lu dans X-Medecin-Id et X-Medecin-Role (ajoutés par la Gateway).
 * Absent du contexte GraphQL pour un appel de l'orchestrateur, sur le réseau interne.
 * {@code id} est nul si l'en-tête n'est pas un UUID.
 */
public record Demandeur(UUID id, boolean garde) {
    public static final String CLE = "demandeur";
}
