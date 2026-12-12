# API Gateway (port 8080)

Depuis la racine du dépôt :

    set "JWT_SECRET=<au moins 32 caractères>"
    mvn -f gateway/pom.xml spring-boot:run

Variables : `JWT_SECRET` (obligatoire), `JWT_DUREE_MINUTES`, `PATIENTS_URL`,
`ALERTES_URL` (adresse complète, `http://alertes:8083/graphql` ; `/api/graphql` y est routé),
`ORCHESTRATEUR_URL`, `CORS_ORIGINE`.
Santé : http://localhost:8080/actuator/health

- `X-Correlation-Id` : repris de la requête ou créé, transmis aux services, renvoyé dans la réponse et écrit
  dans chaque ligne du journal JSON (`timestamp`, `niveau`, `service`, `correlationId`, `message`).
- Service en aval arrêté ou muet (connexion 2 s) : 503 `SERVICE_INDISPONIBLE` au format commun, jamais un 500 brut.

- `POST /api/connexion` : appelle Patients `/medecins/connexion`. 400 de Patients → 400 `DONNEES_INVALIDES`
  avec son message ; 401 → 401 `NON_AUTHENTIFIE` ; un seul nouvel essai, seulement si Patients ne répond pas
  (2 s) ou renvoie 5xx, puis 503 `SERVICE_INDISPONIBLE`.
- Chemins réservés à l'orchestrateur, jamais servis au navigateur (404 `RESSOURCE_INTROUVABLE`, même avec
  un jeton) : `/api/patients/par-capteur/**` et tout `/api/**` contenant un segment `interne`.

Tester : `mvn -f gateway/pom.xml test` (faux service Patients intégré au test).
