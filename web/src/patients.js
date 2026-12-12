import { appel } from './api.js';

const identites = new Map(); // l'identité d'un patient ne change pas pendant la session

/** GET /api/patients/{id} : accessible au référent comme au médecin de garde. */
export async function identitePatient(patientId) {
  if (!identites.has(patientId)) identites.set(patientId, await appel(`/patients/${patientId}`));
  return identites.get(patientId);
}

export const nomPatient = (p) => (p ? `${p.prenom} ${p.nom}` : 'Patient inconnu');

/** Forme courte, comme dans les SMS (NFR-11) : « M. Gharbi ». Le nom complet reste dans l'infobulle. */
export const nomCourt = (p) => (p ? `${p.prenom?.[0] ?? ''}. ${p.nom}` : 'Patient inconnu');
