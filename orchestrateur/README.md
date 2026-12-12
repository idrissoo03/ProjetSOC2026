# Orchestrateur (port 8090)

Enchaîne les services : Patients et le moteur en REST, Alertes en GraphQL, Rendez-vous en SOAP.
Déjà fait : les clients des quatre services et la réception des mesures. À venir : l'escalade, la
décision du médecin, l'acceptation des recommandations et les événements SSE.

## POST /interne/mesures

Appelé par Constantes pour chaque mesure enregistrée (contrat `contracts/openapi/orchestrateur.yaml`).
Traitement synchrone dans `domaine/FluxMesure`, dans l'ordre de la phase 2 section 3 :

1. Patients : patient et médecin référent du capteur. Capteur sans patient actif : journalisé,
   mesure ignorée (202).
2. Moteur : score, niveau, explication, recommandation.
3. Alertes : `enregistrerEvaluation` (`aggravation` à `false`, voir « Pas encore fait »).
   Stable : le flux s'arrête là.
4. À surveiller : pas d'alerte ; `ProposerPremierCreneau(medecinId, 168, urgence=false)` puis
   `enregistrerRecommandation` en téléconsultation, avec ou sans créneau (ORC-03).
5. Urgent ou Critique : `creerAlerte`. S'il renvoie `null` (alerte ouverte de niveau égal ou supérieur,
   ALE-03), le flux s'arrête : ni SMS ni recommandation.
6. Critique : SMS au référent par `PasserelleSms` (ORC-07), enregistré dans le journal
   (`ALERTE_MEDECIN`, `ENVOYE`). Texte : `Alerte CRITIQUE – M. TRABELSI – connectez-vous immédiatement.`,
   sans diagnostic ni valeur mesurée (NFR-11).
7. Urgent : `ProposerPremierCreneau(medecinId, 24, urgence=true)`, puis `enregistrerRecommandation`
   avec le créneau, ou sans créneau s'il n'y en a pas (ORC-03).

Avant les étapes 4 et 7, `ConsulterAgenda(patientId, maintenant, maintenant + délai)` : si le patient a
déjà un rendez-vous `PLANIFIE` dans le délai, rien n'est recommandé (TRI-08, phase 2 section 3).

Délai, forme et motif d'une recommandation viennent du moteur, dont la configuration fait référence
(phase 2 section 6). S'il n'en renvoie pas, l'orchestrateur prend les valeurs de départ : 24 h et
présentiel pour Urgent, 168 h et téléconsultation pour À surveiller.

Réponses : 202 ; 400 `DONNEES_INVALIDES` (corps incomplet) ; 503 `SERVICE_INDISPONIBLE` si un service ne
répond pas. L'échec est journalisé en ERROR avec le `correlationId`. Chaque étape ne commence qu'après la
réussite de la précédente : une alerte n'est jamais créée sans son évaluation, mais une évaluation déjà
enregistrée le reste.

`SMS_MODE=simule` (défaut) : `PasserelleSmsSimulee` journalise `[SMS SIMULÉ] to <téléphone>: <texte>`.

## API du navigateur (phase 2 section 9)

La Gateway transmet `/api/**` et ajoute `X-Medecin-Id` (absent : 401 `NON_AUTHENTIFIE`). Chaque appel
lit d'abord le patient dans Patients avec ce médecin : patient d'un autre médecin → 403 `ACCES_REFUSE`.
Erreurs au format commun ; contrat : `contracts/openapi/orchestrateur.yaml`.

| Appel | Traitement |
| --- | --- |
| `GET /api/patients/{id}/mesures?debut=&fin=` | `Historique` en gRPC sur le capteur du patient (CON-07) |
| `POST /api/alertes/{id}/decision` | `deciderAlerte` (ALE-07) ; `AMBULANCE_DEMANDEE` : ambulance simulée à l'adresse du patient |
| `GET /api/alertes/{id}/creneau` | Premier créneau libre du référent selon le niveau de l'alerte (RDV-02) |
| `POST /api/alertes/{id}/rendez-vous` | `CreerRendezVous` puis `deciderAlerte` `RENDEZ_VOUS_PLANIFIE` ; créneau pris : 409, rien n'est décidé |
| `POST /api/recommandations/{id}/acceptation` | `CreerRendezVous` puis `accepterRecommandation` (ORC-04) ; si la création échoue, rien n'est modifié ; rendez-vous déjà planifié dans le délai : 400, rien n'est créé (TRI-08) |
| `POST /api/recommandations/{id}/refus` | `refuserRecommandation` |
| `GET /api/escalade` | Délais des paliers Critique (`ESCALADE_CRITIQUE_MINUTES`), pour le compte à rebours « Prochaine étape dans… » du client Web (WEB-14) |
| `GET /api/patients/{id}/capteur` | `StatutCapteur` en gRPC (CON-08) |
| `GET /api/rendez-vous?debut=&fin=` | `ConsulterAgenda` du médecin connecté (RDV-06) |
| `POST /api/alertes/{id}/appel` | `suspendreEscalade` : pause, APPEL_LANCE journalisé par Alertes |
| `POST /api/alertes/{id}/compte-rendu` | ORC-16 : fiche médicale (Patients, historique avec l'alerte), puis `enregistrerCompteRendu` et `cloturerAlerte` si besoin ; sans compte rendu ou avant la décision : 400, rien d'écrit |
| `POST /api/rendez-vous` | `CreerRendezVous` depuis l'agenda (RDV-03), référent du patient ; créneau pris : 409 |

## Escalade Critique (phase 2 section 3, ORC-09)

Tâche `Escalade.verifier()` toutes les `ESCALADE_VERIFICATION_SECONDES`. Aucun état en mémoire : elle relit
`alertes(statut: OUVERTE)` (tous médecins) et ignore les alertes non Critique, décidées ou en pause d'appel.
Premier délai de `ESCALADE_CRITIQUE_MINUTES` : `escaladerAlerte(id, 1)` d'abord (`PALIER_DEJA_ATTEINT` →
rien), puis SMS de relance au référent et SMS `TRANSMISSION_GARDE` au médecin de garde. Second délai :
`escaladerAlerte(id, 2)` puis ambulance simulée, inscrite sur l'alerte (`AMBULANCE`). Avant chaque palier
(ORC-10) : si la dernière évaluation est sous le niveau de l'alerte et que le capteur n'est pas silencieux,
le palier n'a pas lieu. Démo : `1,2`.

Médecin de garde (rôle `GARDE` lu dans Patients, `GET /medecins/{id}`) : décision, appel et compte rendu
seulement sur une alerte qui lui a été transmise (`transmiseGardeLe`) ; tout le reste → 403. Les mutations
d'Alertes sont réservées à l'orchestrateur (appel sans `X-Medecin-Id`) : le navigateur passe par `/api`.

L'alerte et la recommandation sont lues par les queries `alerte(id)` et `recommandation(id)` d'Alertes.

## Lancer

Depuis la racine du dépôt :

    mvn -f orchestrateur/pom.xml spring-boot:run

Sans les services Alertes et Rendez-vous, avec les doublures en mémoire :

    mvn -f orchestrateur/pom.xml spring-boot:run -Dspring-boot.run.profiles=mock

Image Docker (contexte : la racine du dépôt) :

    docker build -f orchestrateur/Dockerfile -t hopital/orchestrateur .

Santé : http://localhost:8090/actuator/health

## Variables (phase 2 section 13)

| Variable | Défaut |
| --- | --- |
| `PATIENTS_URL` | `http://localhost:8081` |
| `MOTEUR_URL` | `http://localhost:8085` |
| `ALERTES_URL` | `http://localhost:8083/graphql` |
| `RDV_URL` | `http://localhost:8082/ws` |
| `SMS_MODE` | `simule` |
| `CONSTANTES_GRPC` | `localhost:9090` |
| `ESCALADE_VERIFICATION_SECONDES` | `30` |
| `ESCALADE_CRITIQUE_MINUTES` | `5,10` |

## Clients (`client/`)

Tous suivent la règle des appels internes (`config/AppelsInternes`, ORC-05 et ORC-06) :

- 2 secondes au plus par appel ;
- lecture (`AppelsInternes.lire`) : un seul nouvel essai sur une panne (réseau, délai dépassé, 5xx),
  jamais sur un refus métier ;
- écriture (`AppelsInternes.ecrire`) : jamais rejouée ; une panne est journalisée en ERROR avec le
  `correlationId` ;
- dans les deux cas, `ServiceIndisponibleException` (`SERVICE_INDISPONIBLE`) si le service ne répond pas ;
- `X-Correlation-Id` transmis à chaque appel : celui de la requête entrante ou, hors requête, un
  identifiant créé pour l'appel et commun aux deux essais.

| Client | Protocole | Lectures (un nouvel essai) | Écritures (jamais rejouées) |
| --- | --- | --- | --- |
| `PatientsClient` | RestClient | `referentParCapteur` (404 → vide), `medecinDeGarde` (404 → vide) | aucune |
| `MoteurClient` | RestClient | `evaluer` (`POST /evaluations`, calcul sans effet) | aucune |
| `AlertesClient` | HttpGraphQlClient | requête `alertes(medecinId, statut)` | toutes les mutations : `enregistrerEvaluation`, `creerAlerte` (null → vide), `escaladerAlerte`, `deciderAlerte`, `enregistrerRecommandation`, `accepterRecommandation`, `enregistrerNotification` |
| `RendezVousClient` | WebServiceTemplate | `proposerPremierCreneau` (sans créneau → vide), `consulterAgenda` | `creerRendezVous` |

Un refus métier devient une `MetierException` avec le code du service : extension `code` d'une erreur
GraphQL (`PALIER_DEJA_ATTEINT`…), code du détail `FauteRendezVous` d'une faute SOAP (`CRENEAU_OCCUPE`,
`PATIENT_NON_SUIVI`…), champ `code` du format d'erreur commun en REST.

Les classes JAXB sont générées à la construction depuis `contracts/soap/rdv.xsd`
(paquet `client.soap`), et chaque message SOAP est validé contre ce schéma.

## Pas encore fait

- **API du navigateur, reste de la section 9.** `capteur`, `rendez-vous` (agenda, créneaux, créer,
  déplacer, annuler) et le flux SSE `/api/flux` ne sont pas encore faits.
- **Escalade : reste de la section 3.** Chaîne Urgent (`ESCALADE_URGENT_MINUTES`), et
  `enregistrerActionAutomatique` ne sont pas encore faits.

- **Tendance (TRI-04).** L'étape 4 du schéma de la section 3 (lire les deux derniers scores du patient
  dans Alertes) n'est pas faite : le moteur reçoit `scoresPrecedents` vide et l'évaluation est
  enregistrée avec `aggravation=false`.

## Choix techniques

**Nouvel essai réservé aux lectures.** La phase 2 (section 11, ORC-05) demande un seul nouvel essai
pour tout appel interne. L'orchestrateur ne réessaie que les lectures sans effet : requêtes GraphQL,
appels GET, calcul du moteur et `ProposerPremierCreneau`. Les écritures ne sont jamais rejouées :
toutes les mutations GraphQL, `CreerRendezVous` et les POST qui modifient des données. Une écriture
en panne est journalisée avec le `correlationId`, puis `SERVICE_INDISPONIBLE` est levée.

La raison : si une écriture a réussi et que seule sa réponse s'est perdue (délai dépassé), le second
essai est mal interprété :

- `creerAlerte` renvoie `null`, comme si une alerte ouverte existait déjà, et l'alerte créée est perdue
  pour l'orchestrateur ;
- `escaladerAlerte` renvoie `PALIER_DEJA_ATTEINT` alors que c'est ce même appel qui a franchi le palier ;
- `enregistrerEvaluation` enregistre l'évaluation deux fois.

La reprise vient du fonctionnement normal : la mesure suivante arrive 5 secondes plus tard et relance
le flux, et la vérification d'escalade suivante (toutes les 30 secondes, `ESCALADE_VERIFICATION_SECONDES`)
réexécute un palier qui n'a pas été enregistré.

## Profil `mock`

`AlertesClient` et `RendezVousClient` sont remplacés par `AlertesClientMemoire` et
`RendezVousClientMemoire`. Ces doublures en mémoire journalisent chaque appel reçu
(`[mock Alertes] creerAlerte reçu : …`) et appliquent les mêmes règles que les vrais services :

- Alertes : anti-doublon de `creerAlerte`, `PALIER_DEJA_ATTEINT`, transmission à la garde ;
- Rendez-vous : créneaux de 20 minutes de 08:00 à 17:00 (heure de Tunis), 16:20 et 16:40 réservés
  aux urgences, `CRENEAU_OCCUPE`.

Patients et le moteur restent les vrais services. Les données des doublures sont perdues à l'arrêt.

## Tests

    mvn -f orchestrateur/pom.xml test

- `AlertesGraphQlClientTest` : le faux Alertes exécute le vrai schéma `contracts/graphql/alertes.graphqls`
  avec graphql-java. Un nom d'opération, un argument ou un champ d'entrée hors contrat fait échouer le test.
- `RendezVousSoapClientTest` et `ClientsRestTest` : faux services HTTP, fautes et erreurs, délai de
  2 secondes, nouvel essai unique des lectures, `X-Correlation-Id`.
- Écritures jamais rejouées : une mutation en 503 ou trop lente et `CreerRendezVous` en 503 ne sont
  envoyées qu'une fois ; l'échec est journalisé en ERROR avec le `correlationId`.
- `FluxMesureTest` (profil `mock`, Patients et moteur simulés par Mockito) :
  - mesure stable : seulement l'évaluation ;
  - mesure critique : alerte et un SMS sans chiffre ;
  - seconde mesure critique : pas de second SMS ;
  - mesure urgente : alerte sans SMS, avec recommandation ;
  - mesure à surveiller : recommandation en téléconsultation sous 168 h, sans alerte ; valeurs de départ
    si le moteur ne renvoie pas de recommandation ;
  - TRI-08 : un rendez-vous planifié dans le délai empêche la recommandation ; un rendez-vous au-delà ne
    l'empêche pas ;
  - capteur inconnu : ignoré ;
  - Alertes en panne : 503, évaluation enregistrée sans alerte ;
  - moteur en panne : rien d'enregistré ;
  - corps incomplet : 400.
- `ApiNavigateurTest` (16) : courbes, droits du médecin, décision avec ou sans ambulance, acceptation
  (ordre SOAP puis GraphQL ; `CRENEAU_OCCUPE` ou Rendez-vous en panne : rien d'accepté), refus.
- `EscaladeTest` (4) : chaque palier une seule fois, rien après une décision, rien pendant une pause,
  `PALIER_DEJA_ATTEINT` ne refait rien.
- `client/ConstantesClientTest` (3) : `Historique` sur un serveur gRPC en mémoire, `x-correlation-id`,
  un nouvel essai si indisponible, aucun si argument invalide.
- `ProfilMockTest` et `ProfilParDefautTest` : choix des implémentations selon le profil, santé.
