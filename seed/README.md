# Données de démonstration

Toutes les personnes et les valeurs sont fictives.

- **Médecins et patients** : deux médecins et dix patients, chargés par le service Patients à son démarrage
  (`services/patients/src/main/resources/db/demo/`). Un capteur par patient, `CAPT-001` à `CAPT-010`.
- **Mesures en direct** : le simulateur (`--profile demo`), quatre stables, trois en dégradation, deux en
  crise, un qui se tait (`simulateur/capteurs.yml`).
- **Historique** (`historique.sql`) : 24 h de mesures, une semaine d'alertes traitées, des rendez-vous passés
  et à venir, des modifications de fiche.

## Ajouter les données (rien n'est effacé)

```
docker compose -f deploy/docker-compose.yml --profile demo up -d --build
docker compose -f deploy/docker-compose.yml --profile seed run --rm historique
```

## Repartir de zéro

**Efface toutes les données** (patients ajoutés, alertes, mesures, rendez-vous) :

```
docker compose -f deploy/docker-compose.yml --profile demo --profile seed down -v
docker compose -f deploy/docker-compose.yml --profile demo up -d --build
docker compose -f deploy/docker-compose.yml --profile seed run --rm historique
```

## Rejouer le scénario en direct

Les dégradations et les crises comptent depuis le démarrage du simulateur :

```
docker compose -f deploy/docker-compose.yml --profile demo restart simulateur
```
