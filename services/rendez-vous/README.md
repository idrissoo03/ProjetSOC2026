# Service Rendez-vous (SOAP, port 8082)

Depuis la racine du dépôt (base `rdv_db` requise) :

    mvn -f services/rendez-vous/pom.xml spring-boot:run

WSDL : http://localhost:8082/ws/rendezvous.wsdl

Variables : `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `PATIENTS_URL` (défaut `http://localhost:8081`).

`CreerRendezVous` demande d'abord à Patients `GET /patients/{patientId}` avec `X-Medecin-Id: {medecinId}` :
200 → le rendez-vous est créé ; 401, 403 ou 404 → faute `PATIENT_NON_SUIVI` ; pas de réponse ou 5xx
après un nouvel essai (2 s chacun) → faute `SERVICE_INDISPONIBLE`. Codes de faute : voir `contracts/soap/rdv.xsd`.

`ConsulterAgenda` (RDV-06) : rendez-vous d'un médecin (`medecinId`), d'un patient (`patientId`) ou des deux,
dont le début est dans `[debut, fin)`, tous statuts, triés par début. Sans identifiant, ou si `fin` n'est pas
après `debut` : faute `DONNEES_INVALIDES`. L'orchestrateur s'en sert pour TRI-08.

Tester : `mvn -f services/rendez-vous/pom.xml test` (Docker requis : PostgreSQL par Testcontainers).

Reporté : déplacer et annuler un rendez-vous ; ces opérations ne sont pas encore dans le contrat.
