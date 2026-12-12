# Simulateur de capteurs (`simulateur`)

Application Spring Boot en ligne de commande, sans serveur web ni port (phase 2 section 2).
Elle envoie en continu des mesures au service Constantes, sur un flux gRPC `EnvoyerMesures`
par capteur (CON-02, CON-09), à partir du contrat
[`contracts/grpc/constantes.proto`](../contracts/grpc/constantes.proto).

## Fichiers de configuration

| Fichier | Rôle |
| --- | --- |
| `capteurs.yml` | Identifiant de capteur → nom de profil |
| `profils/stable.yml` | Valeurs normales qui varient légèrement : score 0 à 2 |
| `profils/degradation-*.yml` | Normal puis montée progressive jusqu'à un score de 8 (respiratoire, infectieuse, cardiaque) |
| `profils/crise.yml`, `crise-tardive.yml` | Normal puis chute brutale (score 14) après 30 s ou 10 min |
| `profils/silence.yml` | Normal puis arrêt des envois après 2 min |
| `profils/invalide.yml` | Valeurs impossibles, rejetées par Constantes ; aucun capteur par défaut |

Un profil donne une plage `{ min, max }` par constante, avec en option `evolution` (plages visées,
`apresSecondes`, `dureeSecondes`) ou `silenceApresSecondes`. Chaque capteur a son propre générateur,
initialisé par son identifiant : il rejoue toujours la même suite de valeurs, par petits pas.

Dix capteurs, `CAPT-001` à `CAPT-010`, un par patient de démonstration : quatre stables, trois en
dégradation, deux en crise, un silencieux (phase 2 section 14). Les durées comptent depuis le démarrage :
`docker compose -f deploy/docker-compose.yml --profile demo restart simulateur` rejoue le scénario.

## Déclencher une crise pendant la démonstration

`CRISE_CAPTEUR=<id>` passe ce capteur sur le profil `crise` au démarrage. Un identifiant absent
de `capteurs.yml` arrête le simulateur avec un message clair.

```
docker run --rm --network <réseau> -e CONSTANTES_GRPC=constantes:9090 -e CRISE_CAPTEUR=CAPT-001 hopital/simulateur
```

Avec Docker Compose (profil `demo`), relancer le conteneur avec la variable :
`CRISE_CAPTEUR=CAPT-001 docker compose -f deploy/docker-compose.yml --profile demo up -d simulateur`.

## Lancer seul

```
mvn spring-boot:run          # depuis simulateur/, Constantes sur localhost:9090
docker build -f simulateur/Dockerfile -t hopital/simulateur .   # depuis la racine du dépôt
```

## Tester

```
mvn test
```

- `ProfilsTest` : scores de départ et d'arrivée de chaque profil, évolution dans le temps, silence,
  bornes acceptées par Constantes.
- `ChargeurConfigurationTest` : `capteurs.yml`, `CRISE_CAPTEUR`, erreurs de configuration, reproductibilité.
- `EmetteurMesuresTest` : simulateur complet contre un faux service Constantes en mémoire
  (un flux par capteur, `x-correlation-id`, réouverture d'un flux interrompu).

## Configuration

| Variable | Rôle | Défaut |
| --- | --- | --- |
| `CONSTANTES_GRPC` | Adresse gRPC du service Constantes | `localhost:9090` |
| `SIMULATEUR_INTERVALLE_SECONDES` | Délai entre deux mesures d'un capteur | `5` |
| `CRISE_CAPTEUR` | Capteur à passer sur le profil `crise` | aucun |
| `SIMULATEUR_REPERTOIRE` | Dossier de `capteurs.yml` et `profils/` | `.` (`/app` dans l'image) |
