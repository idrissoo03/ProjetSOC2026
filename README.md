# Hôpital connecté – Suivi à domicile des patients

Plateforme de suivi à distance des patients à leur domicile, réalisée à l'ENICarthage dans le cadre du cours *Service Oriented Computing*.

Des capteurs envoient en continu les constantes vitales des patients (fréquence cardiaque, tension, saturation en oxygène, température). La plateforme évalue chaque mesure, détecte les situations dangereuses, crée une alerte, prévient le médecin par SMS et escalade automatiquement tant que personne n'a réagi. Le médecin suit tout depuis un tableau de bord web qui se met à jour en direct.

## Ce que fait l'application

- **Suivi en temps réel** : tableau de bord des patients suivis, courbes des constantes, tendance et valeurs hors norme.
- **Priorisation automatique** : un moteur de règles calcule un score de gravité et classe chaque patient (Stable, À surveiller, Urgent, Critique). Les seuils se règlent dans un fichier YAML, sans recompiler.
- **Alertes et escalade** : une alerte critique prévient aussitôt le médecin référent par SMS. Sans réponse, elle est transmise au médecin de garde, puis une ambulance est demandée. Une alerte urgente suit les mêmes paliers, plus lentement.
- **Décision et compte rendu** : le médecin appelle le patient, puis choisit une suite (ambulance, rendez-vous ou fausse alerte). Le compte rendu est obligatoire pour clôturer l'alerte et met à jour la fiche médicale.
- **Rendez-vous** : le système recommande un créneau libre ; le médecin le confirme, le déplace ou l'annule depuis l'agenda.
- **Journal d'intervention** : chaque action est enregistrée dans un journal unique et en lecture seule.
- **Bilan de garde** : vue dédiée au médecin de garde pour les alertes qui lui sont transmises.

## Architecture

La plateforme compte dix conteneurs Docker. Seuls le client Web et la Gateway sont accessibles depuis le navigateur ; tout le reste vit sur le réseau interne.

```mermaid
flowchart LR
    subgraph Externe["Extérieur"]
        CAP["Capteurs<br/>(simulateur)"]
        MED["Médecin<br/>(navigateur)"]
    end

    subgraph Acces["Accès"]
        WEB["Client Web<br/>React + Vite · nginx<br/>:3000"]
        GW["API Gateway<br/>HTTP/JSON · SSE · JWT<br/>:8080"]
    end

    ORC["Orchestrateur<br/>REST interne · SSE<br/>:8090<br/><i>alertes, SMS, escalade</i>"]

    subgraph Services["Services métier"]
        CON["Constantes vitales<br/>gRPC<br/>:9090"]
        PAT["Patients<br/>REST<br/>:8081"]
        ALE["Alertes et suivi<br/>GraphQL<br/>:8083"]
        RDV["Rendez-vous<br/>SOAP<br/>:8082"]
        MOT["Moteur de priorisation<br/>REST, sans état<br/>:8085"]
    end

    subgraph Donnees["PostgreSQL 16 · :5432"]
        D1[("constantes_db")]
        D2[("patients_db")]
        D3[("alertes_db")]
        D4[("rdv_db")]
    end

    SIM["Passerelle SMS<br/>Service d'ambulance<br/><i>simulés</i>"]

    CAP -- "gRPC" --> CON
    MED -- "HTTP" --> WEB
    WEB -- "HTTP/JSON · SSE" --> GW
    GW -- "REST · SSE" --> ORC
    GW -- "REST" --> PAT
    GW -- "GraphQL" --> ALE
    CON -- "REST : mesure enregistrée" --> ORC
    ORC -- "REST" --> PAT
    ORC -- "REST" --> MOT
    ORC -- "GraphQL" --> ALE
    ORC -- "SOAP" --> RDV
    ORC -- "gRPC" --> CON
    ORC --> SIM
    RDV -- "REST : patient suivi ?" --> PAT

    CON --- D1
    PAT --- D2
    ALE --- D3
    RDV --- D4
```

### Parcours d'une mesure

1. Un capteur envoie une mesure au service **Constantes vitales** (gRPC).
2. Les Constantes l'enregistrent et préviennent l'**Orchestrateur**.
3. L'Orchestrateur demande à **Patients** quel est le médecin du patient.
4. Il lit les deux derniers scores dans **Alertes et suivi** (GraphQL).
5. Il envoie la mesure au **Moteur de priorisation**, qui renvoie un score et un niveau.
6. Il enregistre l'évaluation et crée l'alerte si le niveau l'exige.
7. Si une consultation est recommandée, il cherche un créneau libre dans **Rendez-vous** (SOAP) et enregistre la recommandation.
8. Les événements arrivent au médecin en direct, par la Gateway, grâce à un flux SSE.

### Règles d'architecture

- Un service n'accède qu'à sa propre base : une base PostgreSQL par service, sans clé étrangère entre bases. Les liens passent par des identifiants.
- Le navigateur ne connaît que la Gateway ; il ne parle jamais en SOAP ni en gRPC.
- L'Orchestrateur est le seul composant qui envoie des SMS aux médecins, demande l'ambulance et agit automatiquement. Il ne contacte jamais un patient.
- Le Moteur n'a ni base ni état : à mesure identique, résultat identique.
- Chaque appel porte un en-tête `X-Correlation-Id`, repris dans chaque ligne de journal JSON.
- Les appels internes ont un délai de 2 secondes et une seule nouvelle tentative, pour les lectures seulement, jamais pour les écritures.

## Technologies

| Domaine | Choix |
| --- | --- |
| Services | Java 17, Spring Boot 3, Maven |
| REST | Spring Web, contrats OpenAPI |
| gRPC | Protobuf, `grpc-spring-boot-starter` |
| GraphQL | Spring for GraphQL, schéma écrit d'abord |
| SOAP | Spring Web Services, XSD puis WSDL |
| Données | PostgreSQL 16, migrations Flyway |
| Gateway | Spring Cloud Gateway, jeton JWT |
| Temps réel | Server-Sent Events (SSE) |
| Client Web | React, Vite, nginx |
| Déploiement | Docker Compose |

## Structure du dépôt

| Dossier | Rôle | Port |
| --- | --- | --- |
| `web/` | Client Web (React + Vite) | 3000 |
| `gateway/` | API Gateway (HTTP/JSON, SSE, JWT) | 8080 |
| `orchestrateur/` | Orchestrateur (REST interne et SSE) | 8090 |
| `services/patients/` | Service Patients (REST) | 8081 |
| `services/rendez-vous/` | Service Rendez-vous (SOAP) | 8082 |
| `services/alertes/` | Service Alertes et suivi (GraphQL) | 8083 |
| `services/constantes/` | Service Constantes vitales (gRPC) | 9090 (gRPC), 8084 (santé) |
| `services/moteur/` | Moteur de priorisation (REST) | 8085 |
| `simulateur/` | Simulateur de capteurs (client gRPC) | aucun |
| `contracts/` | Contrats gRPC, OpenAPI, GraphQL, SOAP et exemples | – |
| `deploy/` | `docker-compose.yml`, `.env.example`, création des bases | 5432 (PostgreSQL) |
| `seed/` | Données de démonstration | – |
| `api-tests/` | Tests d'API prêts à lancer (REST, SOAP, GraphQL) | – |
| `docs/` | Spécifications et conception | – |

Chaque service Java a son `pom.xml`, son `Dockerfile` et son `README.md`, et ses paquets `tn.enicarthage.hopital.<service>` sont répartis en `api/`, `domaine/`, `client/` et `config/`.

## Démarrage

```bash
cp deploy/.env.example deploy/.env
docker compose -f deploy/docker-compose.yml up --build
```

- `--profile demo` lance aussi le simulateur de capteurs, qui produit des mesures et des alertes.
- `--profile dev` publie les ports de chaque service sur la machine.
- Le client Web est sur <http://localhost:3000>.
- Comptes de démonstration : `dr.referent` / `demo123` (médecin référent) et `dr.garde` / `demo123` (médecin de garde).

Pensez à changer les secrets de `deploy/.env` (`POSTGRES_PASSWORD`, `JWT_SECRET`) avant tout usage réel.

## Tests

- Tests unitaires et d'intégration dans chaque service : `mvn test`.
- Tests d'API REST, SOAP et GraphQL à lancer en direct : voir `api-tests/README.md`.

