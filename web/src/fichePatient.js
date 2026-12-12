import { appel, erreurGraphql } from './api.js';

// Données de la page patient (WEB-05, WEB-08) et de la liste des patients, avec les seuls points d'accès
// des contrats : patients.yaml, orchestrateur.yaml, alertes.graphqls.
const DETAILS = 'details { constante valeur points }';

/** Dernière évaluation (niveau, explication, points par constante) et alertes du patient. */
export async function chargerSuiviPatient(patientId, medecin) {
  const filtre = medecin.role === 'GARDE' ? '' : `medecinId: "${medecin.id}", `;
  const rep = await appel('/graphql', {
    method: 'POST',
    corps: {
      query: `{
        patient(patientId: "${patientId}") { alertesOuvertes derniereEvaluation { horodatage niveau scoreTotal explication ${DETAILS} } }
        alertes(${filtre}patientId: "${patientId}") { id niveau niveauActuel statut creeLe decision decisionLe }
      }`,
    },
  });
  if (rep?.errors?.length) throw erreurGraphql(rep.errors);
  const alertes = [...rep.data.alertes].sort((a, b) => new Date(b.creeLe) - new Date(a.creeLe));
  return { suivi: rep.data.patient, alertes };
}

/** Toutes les alertes d'un patient, la plus récente d'abord (ALE-06 ; le médecin de garde ne voit que les transmises). */
export async function chargerAlertesPatient(patientId, medecin) {
  const filtre = medecin.role === 'GARDE' ? '' : `medecinId: "${medecin.id}", `;
  const rep = await appel('/graphql', {
    method: 'POST',
    corps: { query: `{ alertes(${filtre}patientId: "${patientId}") { id niveau statut creeLe decision decisionLe } }` },
  });
  if (rep?.errors?.length) throw erreurGraphql(rep.errors);
  return [...rep.data.alertes].sort((a, b) => new Date(b.creeLe) - new Date(a.creeLe));
}

/** Détail d'une alerte passée, lu à l'ouverture de la ligne : évaluation, journal, commentaire et compte rendu. */
export async function chargerDetailAlerte(alerteId) {
  const rep = await appel('/graphql', {
    method: 'POST',
    corps: {
      query: `{
        alerte(id: "${alerteId}") { commentaire evaluation { explication } compteRendu { aucunChangement resume } }
        notifications(alerteId: "${alerteId}") { id type destinataire contenu statut envoyeLe }
      }`,
    },
  });
  if (rep?.errors?.length) throw erreurGraphql(rep.errors);
  const journal = [...rep.data.notifications].sort((a, b) => new Date(a.envoyeLe) - new Date(b.envoyeLe));
  return { ...rep.data.alerte, journal };
}

/** Mesures des 30 dernières minutes (CON-07, via l'orchestrateur). */
export function chargerMesures(patientId, maintenant = Date.now(), minutes = 30) {
  const debut = new Date(maintenant - minutes * 60000).toISOString();
  const fin = new Date(maintenant + 1000).toISOString();
  return appel(`/patients/${patientId}/mesures?debut=${encodeURIComponent(debut)}&fin=${encodeURIComponent(fin)}`);
}

export const chargerCapteur = (patientId) => appel(`/patients/${patientId}/capteur`);

export const chargerHistoriqueFiche = (patientId) => appel(`/patients/${patientId}/fiche-medicale/historique`);

/** Rendez-vous à venir du patient : l'agenda du médecin sur 90 jours, filtré (le navigateur n'a pas de point d'accès par patient). */
export async function chargerRendezVousPatient(patientId, maintenant = Date.now()) {
  const debut = new Date(maintenant).toISOString();
  const fin = new Date(maintenant + 90 * 86400000).toISOString();
  const liste = await appel(`/rendez-vous?debut=${encodeURIComponent(debut)}&fin=${encodeURIComponent(fin)}`);
  return (liste ?? []).filter((r) => r.patientId === patientId && r.statut !== 'ANNULE');
}

/** PAT-14 : mise à jour de la fiche (antécédents, allergies) avec un résumé, conservée dans l'historique. */
export const modifierFiche = (patientId, { antecedents, allergies, resume }) =>
  appel(`/patients/${patientId}/fiche-medicale`, { method: 'PUT', corps: { aucunChangement: false, resume, antecedents, allergies } });

export const listerPatients = ({ q = '', page = 0, taille = 20 } = {}) =>
  appel(`/patients?q=${encodeURIComponent(q)}&page=${page}&taille=${taille}`);

export const creerPatient = (corps) => appel('/patients', { method: 'POST', corps });
export const modifierPatient = (id, corps) => appel(`/patients/${id}`, { method: 'PUT', corps });
export const retirerPatient = (id) => appel(`/patients/${id}`, { method: 'DELETE' });

/** Durée affichée « 1 min 10 s » ou « 45 s ». */
export function dureeCourte(secondes) {
  const s = Math.max(0, Math.round(secondes));
  return s >= 60 ? `${Math.floor(s / 60)} min ${s % 60} s` : `${s} s`;
}
