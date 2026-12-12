# Client Web

React + Vite (JavaScript), servi par nginx sur le port 3000. Le navigateur ne parle qu'à la Gateway, via `/api`.
Règles visuelles : `docs/design.md`. Exigences : WEB-01 à WEB-17, NFR-09 (`docs/phase1.md`).

## Lancer en développement

```
cd web
npm install
npm run dev        # http://localhost:5173 (3000 : conteneur Docker), /api relayé vers la Gateway (GATEWAY_PORT de deploy/.env, 8080 sinon)
npm test
```

Comptes de démonstration : `dr.referent` / `demo123` (référent), `dr.garde` / `demo123` (garde).

## Organisation

| Fichier | Rôle |
| --- | --- |
| `src/api.js` | `appel(chemin, options)` : préfixe `/api`, jeton Bearer, JSON ; 401 ferme la session et renvoie à `/connexion` ; une erreur lève le `message` du format commun |
| `src/session.js` | Jeton et médecin connecté, dans `sessionStorage` |
| `src/styles.css` | Jetons de `docs/design.md` en variables CSS, typographie, tableaux à filets, boutons, champs |
| `src/niveaux.js` | Niveaux de gravité, libellés, classes de ligne |
| `src/components/` | `Layout`, `NiveauIndicateur`, `ValeurVitale`, `TempsRelatif`, `Vide`, `Chargement`, `MessageErreur` |
| `src/pages/` | `Connexion` (WEB-01), `TableauDeBord` (WEB-02, WEB-03, actualisé toutes les 5 s) |
| `src/pages/Alertes.jsx`, `src/alertes.js`, `src/escalade.js` | Alertes ouvertes et comptes rendus en attente (WEB-04, WEB-10 à WEB-16) : piste d'escalade, pause, journal, décision et clôture ; règles d'affichage testées dans `escalade.test.js` |
| `src/components/ReservationAlerte.jsx` | « Rendez-vous » sur une alerte : choix du créneau, de la forme et du motif ; rien n'est décidé avant « Planifier le rendez-vous » (WEB-12) |
| `src/components/APlanifier.jsx`, `src/pages/Agenda.jsx`, `src/rendezvous.js`, `src/tunis.js` | Colonne « À planifier » à côté de la semaine : une entrée par patient (sa recommandation la plus grave), échéance, créneau proposé en pointillés, autre créneau au clic ou à la saisie, Confirmer et Refuser (WEB-06) ; compteur sur l'onglet Agenda ; `/recommandations` renvoie vers `/agenda` ; agenda de la semaine du lundi au vendredi, 08:00 à 17:00, créneaux d'urgence ombrés (WEB-07). Toutes les dates en heure de Tunis, quel que soit le fuseau du navigateur. Un clic sur un rendez-vous ouvre son détail à droite (`PanneauRendezVous`), les rendez-vous passés sont atténués. Déplacer et annuler un rendez-vous attendent leurs points d'accès dans `orchestrateur.yaml` |
| `src/pages/Patient.jsx`, `src/pages/Patients.jsx`, `src/fichePatient.js`, `src/components/Sparkline.jsx`, `GraphiqueDetail.jsx`, `FicheMedicale.jsx`, `FormulairePatient.jsx` | Fiche d'un patient : coordonnées, niveau, cinq constantes avec courbe des 30 dernières minutes (recharts, sans axes ni grille ni légende), état du capteur, fiche médicale modifiable et son historique, alertes et rendez-vous du patient (WEB-05). Liste des patients avec recherche, ajout, modification et retrait du suivi par ligne de confirmation, `CAPTEUR_DEJA_UTILISE` sous le champ du capteur (WEB-08). Pas de bouton d'affectation à un autre référent : aucune route navigateur ne la porte |
| `src/suivi.js` | Chargement du suivi : `patientsParPriorite` rapproché de `/api/patients` et de l'état des capteurs |

## Conteneur

`Dockerfile` : construction avec node:20, service par nginx:alpine. `nginx.conf` : repli monopage vers `index.html`,
`/api/` relayé vers `http://gateway:8080` (sans tampon pour le flux SSE), test de santé sur `/sante`.

## Revue de finition

Revue complète du client contre `docs/design.md`, à 1366x768 et 1920x1080, en médecin référent et en médecin de garde : contrastes (NFR-09) mesurés sur chaque texte, focus clavier visible sur chaque élément interactif, états de chargement, d'erreur et de liste vide de chaque page, aucun message technique affiché (`texteErreur` dans `src/api.js`). Le médecin de garde ne voit que les alertes qui lui sont transmises et la fiche des patients concernés (GAT-07) ; la page `/apercu` a disparu.

## Améliorations de suivi

- Barre du haut : alertes ouvertes sur l'onglet, comptes rendus à faire, bandeau à l'arrivée d'une alerte critique, son au choix (WEB-03, WEB-17).
- Tableau de bord : tendance et valeurs anormales (WEB-02). Alerte : « Non traitée », valeurs actuelles, ambulance déjà envoyée, médecin référent pour la garde (WEB-10, WEB-13).
- Agenda : déplacer et annuler un rendez-vous à venir (WEB-07). Fiche patient : prise de rendez-vous, courbes sur 30 min, 6 h ou 24 h, impression.
- Page Bilan de garde ; mise en page téléphone sous 700 px.
