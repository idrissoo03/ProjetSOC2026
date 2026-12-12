# Service Alertes et suivi (GraphQL, port 8083)

Lancer, depuis la racine du dépôt (PostgreSQL avec la base `alertes_db` requis) :

    mvn -f services/alertes/pom.xml spring-boot:run

Tester : http://localhost:8083/graphiql — santé : http://localhost:8083/actuator/health

Variables : `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `ESCALADE_PAUSE_APPEL_MINUTES`.

Contrôle d'accès (ALE-11) : la Gateway ajoute `X-Medecin-Id` et `X-Medecin-Role`. Un référent n'accède
qu'à ses patients et alertes ; un médecin de garde ne voit que les alertes transmises (`transmiseGardeLe`
renseignée) et leurs patients ; sinon erreur `ACCES_REFUSE` (classification `FORBIDDEN`). Sans
`X-Medecin-Id`, l'appel vient de l'orchestrateur sur le réseau interne et tout est permis.

Tester : `mvn -f services/alertes/pom.xml test` (Docker requis : PostgreSQL par Testcontainers).

Anti-doublon (ALE-03) : `creerAlerte` renvoie `null` si le patient a une alerte ouverte de niveau égal ou
supérieur, ou une telle alerte décidée depuis moins de `ALERTES_SILENCE_DECISION_MINUTES` (15 par défaut,
0 pour désactiver). Un niveau supérieur alerte aussitôt.

Suite d'une alerte (phase 2 section 3) :
- `suspendreEscalade` : `pauseJusqua` = maintenant + `ESCALADE_PAUSE_APPEL_MINUTES` (5 par défaut), ligne `APPEL_LANCE` au journal ;
- `requalifierAlerte` : une alerte Urgent ouverte devient Critique, palier remis à 0 ;
- `enregistrerCompteRendu` : un seul par alerte décidée, « aucun changement » ou résumé ; clôture l'alerte
  (lignes `COMPTE_RENDU` et `CLOTURE` au journal) ;
- `cloturerAlerte` : `COMPTE_RENDU_REQUIS` tant qu'il n'y a pas de compte rendu.

Reporté : abonnement `nouvelleAlerte`.

## Recommandations

`enregistrerRecommandation` actualise la recommandation `PROPOSEE` du même patient, médecin, délai et forme au lieu d'en créer une seconde (TRI-08).

`deciderAlerte` écrit la suite choisie au journal (`DECISION`, ALE-14).
