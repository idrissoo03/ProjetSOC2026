# Tests d'API à montrer en direct

## Préparation

Depuis la racine du projet :

```bash
docker compose -f deploy/docker-compose.yml --profile demo --profile dev up -d
```

- `--profile demo` lance le simulateur, qui produit les mesures et les alertes.
- `--profile dev` publie le port de chaque service ; le test SOAP a besoin du 8082.
- Les scripts se lancent dans **Git Bash**. Depuis PowerShell :
  `& "C:\Program Files\Git\bin\bash.exe" api-tests/rest-patients.sh`
- La Gateway est sur 8080, ou sur `GATEWAY_PORT` de `deploy/.env` (18080 si 8080 est déjà pris).
- La sortie est mise en forme par `jq` et `xmllint` s'ils sont installés, sinon par Python.

## 1. REST : service Patients

```bash
bash api-tests/rest-patients.sh
```

**Démontre** : connexion et JWT à la Gateway, lecture d'un patient (PAT-02) et de la liste paginée (PAT-03), refus sans jeton (401).

**Réponse attendue** (extrait) :

```json
{
  "id": "a0000000-0000-4000-8000-000000000001",
  "nom": "Gharbi",
  "prenom": "Mohamed",
  "capteurId": "CAPT-001",
  "ficheMedicale": { "antecedents": "Hypertension artérielle", "allergies": "Pénicilline" }
}
```

La liste répond `{"elements": [...], "page": 0, "taille": 5, "total": 10}` (le total dépend des données), et l'appel sans jeton répond `HTTP 401` avec le code `NON_AUTHENTIFIE`.

## 2. SOAP : service Rendez-vous

```bash
bash api-tests/soap-rdv.sh
```

**Démontre** : une enveloppe SOAP conforme à `contracts/soap/rdv.xsd` (espace de noms `http://enicarthage.tn/hopital/rdv/v1`, `SOAPAction: ""` comme dans le WSDL), opération `ProposerPremierCreneau` (RDV-02). Elle ne réserve rien : on peut la relancer.

**Réponse attendue** (les dates changent) :

```xml
<ns2:ProposerPremierCreneauReponse xmlns:ns2="http://enicarthage.tn/hopital/rdv/v1">
  <ns2:creneau>
    <ns2:debut>2026-12-11T10:40:00.000Z</ns2:debut>
    <ns2:fin>2026-12-11T11:00:00.000Z</ns2:fin>
    <ns2:urgence>false</ns2:urgence>
  </ns2:creneau>
</ns2:ProposerPremierCreneauReponse>
```

**Si on demande « et le JWT ? »** : Rendez-vous est un service interne, que seul l'orchestrateur appelle. Le navigateur ne l'atteint pas par la Gateway, et le service ne lit pas le jeton. La connexion du script sert à obtenir l'identifiant du médecin.

## 3. GraphQL : service Alertes

```bash
bash api-tests/graphql-alertes.sh
```

**Démontre** : une requête GraphQL qui choisit ses champs (alertes ouvertes du médecin avec le score, ALE-06), puis le contrôle d'accès sur les mutations (ALE-11).

**Réponse attendue** (extrait) :

```json
{ "data": { "alertes": [ {
  "patientId": "a0000000-0000-4000-8000-000000000003",
  "niveau": "CRITIQUE",
  "statut": "OUVERTE",
  "palier": 2,
  "evaluation": { "scoreTotal": 14, "niveau": "CRITIQUE" }
} ] } }
```

```json
{ "errors": [ { "message": "Opération réservée à l'orchestrateur : passez par l'application.",
                "extensions": { "code": "ACCES_REFUSE" } } ], "data": null }
```

La liste est vide s'il n'y a aucune alerte ouverte. Le refus de la mutation est **voulu** : un médecin décide d'une alerte par l'application, qui passe par l'orchestrateur (SMS, ambulance, journal). GraphQL ne renvoie que l'identifiant du patient ; son nom appartient au service Patients.
