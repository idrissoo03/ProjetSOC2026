# Moteur de priorisation (`moteur`)

Service REST sans état, port **8085**. Calcule pour une mesure le score de chaque
constante, le score total, le niveau de gravité, la tendance à l'aggravation,
une explication et une recommandation (TRI-01 à TRI-04, TRI-06 sans créneau, TRI-07, TRI-09).
Contrat : [`contracts/openapi/moteur.yaml`](../../contracts/openapi/moteur.yaml).
Aide à la décision, non validée médicalement.

| Méthode | Chemin | Rôle |
| --- | --- | --- |
| `POST` | `/evaluations` | Évaluer une mesure |
| `GET` | `/configuration` | Seuils et recommandations utilisés |
| `GET` | `/actuator/health` | Santé |
| `GET` | `/v3/api-docs`, `/swagger-ui.html` | Spécification générée (springdoc) |

## Lancer seul

```
mvn spring-boot:run
# ou
docker build -t moteur . && docker run --rm -p 8085:8085 moteur
```

## Tester

```
mvn test
```

- `MoteurEvaluationTest` : chaque seuil de part et d'autre de la limite, un test par niveau, explication, tendance.
- `EvaluationControllerTest` : API, format d'erreur commun, `X-Correlation-Id`, santé.
- `ContratOpenApiTest` : l'API générée doit avoir les mêmes chemins, propriétés et champs
  obligatoires que `contracts/openapi/moteur.yaml`. La spécification générée est écrite
  dans `target/openapi-genere.json`. Le contrat se modifie d'abord, le code ensuite.

## Configuration

| Variable | Rôle | Défaut |
| --- | --- | --- |
| `MOTEUR_SEUILS` | Fichier YAML qui remplace les seuils et recommandations sans recompiler (TRI-09) | `/config/seuils.yml` (facultatif) |

Le fichier par défaut est `src/main/resources/seuils.yml`. Pour le remplacer dans Docker :
`docker run -v ./mes-seuils.yml:/config/seuils.yml ...`.

## Règles

- Niveau : `CRITIQUE` si score ≥ 7 ; `URGENT` si 5–6 ou une constante à 3 points ;
  `A_SURVEILLER` si 3–4 ; `STABLE` si 0–2.
- Aggravation : les deux `scoresPrecedents` et le score actuel augmentent strictement.
  La recommandation est alors relevée d'un cran (le niveau ne change pas).
- Recommandations : `CRITIQUE` → `URGENCES` 0 h ; `URGENT` → `PRESENTIEL` 24 h ;
  `A_SURVEILLER` → `TELECONSULTATION` 168 h ; `STABLE` → `null`.
