import { appel, erreurGraphql } from './api.js';
import { identitePatient } from './patients.js';

// Recommandations de rendez-vous en attente (WEB-06) et agenda du médecin (WEB-07, RDV-06).
// Seuls les points d'accès de contracts/openapi/orchestrateur.yaml sont utilisés : agenda en lecture,
// création, acceptation et refus. Déplacer et annuler n'existent pas encore côté navigateur.
const REQUETE = `query ($medecinId: ID!) {
  recommandationsEnAttente(medecinId: $medecinId) {
    id patientId delaiMaxHeures forme motif creneauProposeDebut statut
    evaluation { niveau scoreTotal explication horodatage }
  }
}`;

export async function chargerRecommandations(medecinId) {
  const rep = await appel('/graphql', { method: 'POST', corps: { query: REQUETE, variables: { medecinId } } });
  if (rep?.errors?.length) throw erreurGraphql(rep.errors);
  const liste = rep.data.recommandationsEnAttente;
  const patients = await Promise.all([...new Set(liste.map((r) => r.patientId))].map(identitePatient));
  const parId = new Map(patients.map((p) => [p.id, p]));
  return liste.map((r) => ({ ...r, patient: parId.get(r.patientId) }));
}

/** Sans date, le service utilise le créneau proposé ; sans forme, celle de la recommandation (ORC-04). */
export const accepterRecommandation = (id, { debut, forme }) =>
  appel(`/recommandations/${id}/acceptation`, { method: 'POST', corps: { debut: debut.toISOString(), forme } });

export const refuserRecommandation = (id) => appel(`/recommandations/${id}/refus`, { method: 'POST' });

/** Prévient la barre du haut que la liste « À planifier » a changé. */
export const A_PLANIFIER_CHANGE = 'a-planifier';
export const signalerAPlanifier = () => window.dispatchEvent(new Event(A_PLANIFIER_CHANGE));

/** Rendez-vous du médecin connecté sur [debut, fin), sans les annulés, avec l'identité des patients. */
export async function chargerAgenda(debut, fin) {
  const liste = await appel(`/rendez-vous?debut=${encodeURIComponent(debut.toISOString())}&fin=${encodeURIComponent(fin.toISOString())}`);
  const visibles = (liste ?? []).filter((r) => r.statut !== 'ANNULE');
  const patients = await Promise.all([...new Set(visibles.map((r) => r.patientId))].map((id) => identitePatient(id).catch(() => null)));
  const parId = new Map(patients.filter(Boolean).map((p) => [p.id, p]));
  return visibles.map((r) => ({ ...r, patient: parId.get(r.patientId) }));
}

export const FORMES = { URGENCES: 'Urgences', PRESENTIEL: 'Présentiel', TELECONSULTATION: 'Téléconsultation' };

/** « sous 24 h », « sous 7 jours » ; immédiat pour un cas Critique (délai nul). */
export function libelleDelai(heures) {
  if (!heures) return 'immédiat';
  if (heures < 48) return `sous ${heures} h`;
  return `sous ${Math.round(heures / 24)} jours`;
}

export const deplacerRendezVous = (id, debut) =>
  appel(`/rendez-vous/${id}/deplacement`, { method: 'POST', corps: { debut: debut.toISOString() } });
export const annulerRendezVous = (id, motif) => appel(`/rendez-vous/${id}/annulation`, { method: 'POST', corps: { motif } });

export const prendreRendezVous = ({ patientId, debut, forme, motif }) =>
  appel('/rendez-vous', { method: 'POST', corps: { patientId, debut: debut.toISOString(), forme, motif } });

export const STATUTS = { PLANIFIE: 'Planifié', ANNULE: 'Annulé' };

/** Niveau de la dernière évaluation du patient (ALE-05), ou null sans mesure. */
export async function niveauActuel(patientId) {
  const rep = await appel('/graphql', {
    method: 'POST',
    corps: { query: 'query ($id: ID!) { patient(patientId: $id) { derniereEvaluation { niveau } } }', variables: { id: patientId } },
  });
  if (rep?.errors?.length) throw erreurGraphql(rep.errors);
  return rep.data.patient?.derniereEvaluation?.niveau ?? null;
}

export const CONTACT_IMMEDIAT = 'Contact immédiat ou ambulance';
