# Service Patients (`patients`)

Service REST, port **8081**, base `patients_db`. Médecins (connexion, rôles REFERENT et GARDE),
patients suivis et fiche médicale (PAT-01, PAT-02, PAT-03, PAT-07, PAT-08, PAT-10 à PAT-13).
Contrat : [`contracts/openapi/patients.yaml`](../../contracts/openapi/patients.yaml).

Spring Security n'est utilisé que pour `BCryptPasswordEncoder` (dépendance `spring-security-crypto`) :
aucun filtre de connexion, la Gateway vérifie le jeton et transmet `X-Medecin-Id`.

| Méthode | Chemin | Rôle | Appelé par |
| --- | --- | --- | --- |
| `POST` | `/medecins/connexion` | Vérifier login et mot de passe → `{id, nom, prenom, role}` ou 401 | Gateway |
| `GET` | `/patients?medecinId=&q=&page=&taille=` | Patients actifs d'un médecin (par défaut celui de `X-Medecin-Id`) | navigateur |
| `POST` | `/patients` | Créer un patient suivi par le médecin de `X-Medecin-Id` ; 409 si le capteur est pris | navigateur |
| `GET` | `/patients/{id}` | Patient avec sa fiche médicale | navigateur |
| `GET` | `/patients/{id}/fiche-medicale` | Fiche médicale seule | navigateur |
| `GET` | `/patients/par-capteur/{capteurId}` | Patient actif et référent d'un capteur | orchestrateur |
| `GET` | `/interne/medecins/garde` | Médecin de garde et son téléphone | orchestrateur |
| `GET` | `/actuator/health`, `/v3/api-docs` | Santé, spécification générée | Compose |

**Droits.** Sans `X-Medecin-Id` (ou s'il n'est pas un UUID) : 401 `NON_AUTHENTIFIE`. Un référent ne
lit que ses patients (403 `ACCES_REFUSE`). Le médecin de garde ne lit un patient (identité, fiche,
historique) que si une alerte de ce patient lui a été transmise (GAT-07) : Patients le demande à Alertes
(2 s, un nouvel essai) et répond 503 `SERVICE_INDISPONIBLE` sans réponse. La liste `/patients` d'un autre
médecin est refusée à tous.
Login inconnu et mot de passe faux donnent le même message ; le mot de passe n'est jamais journalisé.

## Lancer seul

```
docker network create demo-patients
docker run -d --name pg-patients --network demo-patients -e POSTGRES_USER=hopital \
  -e POSTGRES_PASSWORD=demo-local -e POSTGRES_DB=patients_db postgres:16
docker build -t hopital/patients .
docker run -d --name patients --network demo-patients -p 8081:8081 \
  -e POSTGRES_HOST=pg-patients -e POSTGRES_PASSWORD=demo-local hopital/patients
```

## Tester

```
mvn test
```

- `PatientsApiTest` : connexion réussie et refusée (même message), 403 sur le patient d'un autre médecin,
  lecture par le médecin de garde pour une alerte transmise seulement, 401, 404, recherche et pagination, 201 puis 409, 400 détaillé,
  référent d'un capteur, médecin de garde. Base H2 en mode PostgreSQL, migrée par Flyway.
- `ClientAlertesTest` : alerte transmise ou non, nouvel essai, 503 si Alertes ne répond pas.
- `ContratOpenApiTest` : l'API générée a les mêmes chemins, propriétés et champs obligatoires que
  `contracts/openapi/patients.yaml` (spécification générée dans `target/openapi-genere.json`).

## Données de démonstration

`src/main/resources/db/demo/V2__donnees_demo.sql`, chargé par défaut : `dr.referent` et `dr.garde`
(mot de passe `demo123`, haché BCrypt) et dix patients fictifs (`V4`), capteurs `CAPT-001` à `CAPT-010`.
Pour s'en passer (jeu de données de `seed/`) : `PATIENTS_FLYWAY_LOCATIONS=classpath:db/migration`.
Les prochaines migrations du schéma commencent à `V5`.

## Configuration

| Variable | Rôle | Défaut |
| --- | --- | --- |
| `POSTGRES_HOST`, `POSTGRES_PORT` | Serveur PostgreSQL | `localhost`, `5432` |
| `POSTGRES_USER`, `POSTGRES_PASSWORD` | Identifiants de `patients_db` | `hopital`, aucun |
| `ALERTES_URL` | Service Alertes (GraphQL), pour les droits de la garde | `http://localhost:8083/graphql` |
| `PATIENTS_FLYWAY_LOCATIONS` | Migrations chargées | `classpath:db/migration,classpath:db/demo` |

## Gestion des patients et fiche médicale

| Méthode | Chemin | Rôle |
| --- | --- | --- |
| `PUT` | `/patients/{id}` | Modifier les informations (PAT-04) ; capteur unique (409) |
| `PUT` | `/patients/{id}/medecin` | Confier le patient à un autre médecin référent (PAT-05) ; un médecin de garde est refusé (400) |
| `DELETE` | `/patients/{id}` | Retirer du suivi : `actif` faux, jamais supprimé ; la fiche reste lisible (PAT-06) |
| `PUT` | `/patients/{id}/fiche-medicale` | Modifier antécédents et allergies avec un résumé, ou déclarer « aucun changement » (PAT-14) |
| `GET` | `/patients/{id}/fiche-medicale/historique` | Historique `modification_fiche`, du plus récent au plus ancien ; jamais supprimé (PAT-14) |

Écritures réservées au référent du patient. Exception : le médecin de garde écrit la fiche par l'orchestrateur
(compte rendu d'une alerte transmise, ORC-16), c'est-à-dire un appel sans `X-Medecin-Role` (la Gateway
l'ajoute toujours) et avec `alerteId`. Lecture de l'historique : mêmes droits que la fiche.

## Traitements (WEB-16, PAT-13)

`PUT /patients/{id}/fiche-medicale` accepte `traitements` : sans `id` le traitement est ajouté, avec `id` il est
modifié, ceux qui ne sont pas cités restent inchangés. Aucun n'est supprimé : un arrêt est une date de fin. Une
saisie refusée n'écrit rien. Le compte rendu d'une alerte (client Web, orchestrateur) utilise ce point d'accès.
