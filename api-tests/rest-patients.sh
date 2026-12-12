#!/usr/bin/env bash
# Test REST : service Patients, à travers la Gateway avec un JWT (PAT-02, PAT-03).
. "$(dirname "$0")/commun.sh"
connexion

PATIENT_ID="a0000000-0000-4000-8000-000000000001"   # seed : Mohamed Gharbi

titre "GET /api/patients/$PATIENT_ID"
curl -sS --fail-with-body -m 10 -H "Authorization: Bearer $JETON" "$GATEWAY/api/patients/$PATIENT_ID" | json

titre "GET /api/patients?medecinId=$MEDECIN_ID&taille=5"
curl -sS --fail-with-body -m 10 -H "Authorization: Bearer $JETON" "$GATEWAY/api/patients?medecinId=$MEDECIN_ID&taille=5" | json

titre "Sans jeton : la Gateway refuse (401)"
curl -sS -m 10 -w '\nHTTP %{http_code}\n' "$GATEWAY/api/patients/$PATIENT_ID"
