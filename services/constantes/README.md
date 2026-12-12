# Service Constantes vitales (`constantes`)

Reçoit et conserve les mesures des capteurs en gRPC (CON-01 à CON-08).
Port **9090** (gRPC) et **8084** (HTTP : `/actuator/health`). Base `constantes_db` (PostgreSQL, Flyway).
Contrat : [`contracts/grpc/constantes.proto`](../../contracts/grpc/constantes.proto) ;
les classes Java sont générées depuis ce fichier à la compilation (`protobuf-maven-plugin`).

| RPC | Rôle | Erreurs |
| --- | --- | --- |
| `EnvoyerMesure` | Une mesure (CON-01) | `INVALID_ARGUMENT`, `UNAVAILABLE` |
| `EnvoyerMesures` | Flux de mesures ; renvoie acceptées / rejetées (CON-02) | `UNAVAILABLE` |
| `DerniereMesure` | Dernière mesure d'un capteur (CON-06) | `NOT_FOUND` |
| `Historique` | Mesures d'une période, en flux, par horodatage d'émission (CON-07) | `NOT_FOUND`, `INVALID_ARGUMENT` |
| `StatutCapteur` | Silencieux après `CAPTEUR_SILENCE_SECONDES` sans mesure (CON-08) | `NOT_FOUND` |

Comportement :

- Une mesure hors bornes (phase 2 section 5) est rejetée avec `INVALID_ARGUMENT` et un message
  en français ; elle n'est ni enregistrée ni transmise (CON-03). Dans un flux, elle est comptée
  dans `rejetees` sans interrompre le flux.
- Une mesure valide est enregistrée avec son horodatage d'émission et de réception (CON-04),
  puis envoyée en arrière-plan à `POST ${ORCHESTRATEUR_URL}/interne/mesures` avec un nouvel
  `X-Correlation-Id` (CON-05, contrat `contracts/openapi/orchestrateur.yaml`) : 2 s au plus et
  un seul envoi. C'est une écriture, donc jamais rejouée : un second envoi après une réponse
  perdue ferait traiter deux fois la mesure (évaluation en double). Un échec est journalisé en
  ERROR avec le `correlationId` ; la mesure reste dans la base et la suivante relance le flux.
  L'appel gRPC n'échoue jamais à cause de l'orchestrateur.
- La métadonnée gRPC `x-correlation-id` est lue (ou créée) et écrite dans chaque ligne de journal.

## Lancer seul

```
# PostgreSQL 16 avec la base constantes_db
docker run -d --name pg-constantes -e POSTGRES_USER=hopital -e POSTGRES_PASSWORD=hopital \
  -e POSTGRES_DB=constantes_db -p 5433:5432 postgres:16

POSTGRES_PORT=5433 POSTGRES_PASSWORD=hopital mvn spring-boot:run
```

Image Docker (depuis la racine du dépôt) :

```
docker build -f services/constantes/Dockerfile -t hopital/constantes .
```

## Tester

```
mvn test
```

Tests sans Docker : base H2 en mode PostgreSQL (migrations Flyway réelles), serveur gRPC en
mémoire, orchestrateur simulé, et un vrai serveur HTTP local pour le client de l'orchestrateur.

Essai manuel avec grpcurl (réflexion gRPC activée) :

```
grpcurl -plaintext -d '{"capteur_id":"CAP-001","horodatage":"2026-11-29T10:15:00Z","frequence_cardiaque":72,"saturation":98,"temperature":37.2,"tension_systolique":120,"frequence_respiratoire":16}' \
  localhost:9090 hopital.constantes.v1.Constantes/EnvoyerMesure
```

## Configuration

| Variable | Rôle | Défaut |
| --- | --- | --- |
| `POSTGRES_HOST`, `POSTGRES_PORT` | Serveur PostgreSQL | `localhost`, `5432` |
| `POSTGRES_USER`, `POSTGRES_PASSWORD` | Identifiants | `hopital`, aucun (obligatoire) |
| `ORCHESTRATEUR_URL` | Adresse de l'orchestrateur | `http://localhost:8090` |
| `CAPTEUR_SILENCE_SECONDES` | Délai avant « capteur silencieux » | `60` |
