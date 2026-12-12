#!/usr/bin/env bash
# Test SOAP : service Rendez-vous, opération ProposerPremierCreneau (RDV-02). Lecture seule.
# Le service n'est pas derrière la Gateway : il faut --profile dev pour publier le port 8082.
# La connexion sert à obtenir l'identifiant du médecin ; Rendez-vous ne lit pas le JWT.
. "$(dirname "$0")/commun.sh"
connexion

RDV="${RDV:-http://localhost:8082/ws}"
ENVELOPPE="<?xml version=\"1.0\" encoding=\"UTF-8\"?>
<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" xmlns:rdv=\"http://enicarthage.tn/hopital/rdv/v1\">
  <soapenv:Header/>
  <soapenv:Body>
    <rdv:ProposerPremierCreneauRequete>
      <rdv:medecinId>$MEDECIN_ID</rdv:medecinId>
      <rdv:delaiMaxHeures>168</rdv:delaiMaxHeures>
      <rdv:urgence>false</rdv:urgence>
    </rdv:ProposerPremierCreneauRequete>
  </soapenv:Body>
</soapenv:Envelope>"

titre "Requête SOAP : POST $RDV"
echo "$ENVELOPPE"

titre "Réponse"
curl -sS --fail-with-body -m 10 -X POST "$RDV" \
  -H 'Content-Type: text/xml; charset=utf-8' -H 'SOAPAction: ""' \
  --data-binary "$ENVELOPPE" | xml
