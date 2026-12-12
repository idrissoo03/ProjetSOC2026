# Partagé par les trois scripts : adresses, connexion et mise en forme. Ne se lance pas seul.
set -euo pipefail
RACINE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

# Port de la Gateway : celui de deploy/.env s'il est défini, sinon 8080.
PORT="$(sed -n 's/^GATEWAY_PORT=\([0-9]*\).*/\1/p' "$RACINE/deploy/.env" 2>/dev/null || true)"
GATEWAY="${GATEWAY:-http://localhost:${PORT:-8080}}"

export PYTHONUTF8=1
PYTHON="$(command -v python || command -v python3 || true)"

titre() { printf '\n=== %s ===\n' "$*"; }

# jq et xmllint s'ils sont installés, sinon Python (Git Bash sous Windows ne les fournit pas).
json() {
  if command -v jq >/dev/null; then jq .; else "$PYTHON" -m json.tool --no-ensure-ascii; fi
}
xml() {
  if command -v xmllint >/dev/null; then xmllint --format -
  else "$PYTHON" -c 'import sys, xml.dom.minidom as m; print(m.parseString(sys.stdin.buffer.read()).toprettyxml(indent="  "))'
  fi
}

# POST /api/connexion (GAT-02) : remplit JETON et MEDECIN_ID.
connexion() {
  titre "Connexion : POST $GATEWAY/api/connexion (dr.referent)"
  local reponse
  reponse="$(curl -sS -m 10 -X POST "$GATEWAY/api/connexion" -H 'Content-Type: application/json' \
    -d '{"login":"dr.referent","motDePasse":"demo123"}')"
  JETON="$(printf '%s' "$reponse" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')"
  MEDECIN_ID="$(printf '%s' "$reponse" | sed -n 's/.*"id":"\([^"]*\)".*/\1/p')"
  if [ -z "$JETON" ]; then echo "Connexion refusée : $reponse" >&2; exit 1; fi
  echo "Jeton JWT reçu (${JETON:0:20}...), médecin $MEDECIN_ID"
}
