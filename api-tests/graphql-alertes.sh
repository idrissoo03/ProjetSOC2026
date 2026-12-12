#!/usr/bin/env bash
# Test GraphQL : service Alertes, à travers la Gateway (ALE-06, ALE-11).
. "$(dirname "$0")/commun.sh"
connexion

graphql() {
  curl -sS --fail-with-body -m 10 -X POST "$GATEWAY/api/graphql" \
    -H "Authorization: Bearer $JETON" -H 'Content-Type: application/json' -d "$1" | json
}

titre "Requête : mes alertes ouvertes, avec le patient et le score"
graphql "{\"query\":\"{ alertes(medecinId: \\\"$MEDECIN_ID\\\", statut: OUVERTE) { id patientId niveau statut creeLe palier evaluation { scoreTotal niveau explication } } }\"}"

# Aucune mutation n'est ouverte au médecin : elles sont réservées à l'orchestrateur.
# L'identifiant est fictif ; le refus intervient avant toute lecture, rien n'est modifié.
titre "Mutation deciderAlerte envoyée par un médecin : refusée (ACCES_REFUSE)"
graphql '{"query":"mutation { deciderAlerte(id: \"00000000-0000-4000-8000-000000000000\", decision: FAUSSE_ALERTE) { id statut } }"}'
