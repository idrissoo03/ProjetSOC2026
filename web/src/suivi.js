import { appel, erreurGraphql } from './api.js';
import { LIBELLES, NIVEAUX } from './niveaux.js';

// Données du tableau de bord (WEB-02, WEB-03) : patientsParPriorite (ALE-04) rapproché de GET /api/patients
// par patientId, plus l'état du capteur de chaque patient (GET /api/patients/{id}/capteur, CON-08).
const REQUETE = `query ($medecinId: ID!) {
  patientsParPriorite(medecinId: $medecinId) {
    patientId
    alertesOuvertes
    derniereEvaluation { horodatage niveau scoreTotal explication aggravation details { constante valeur points } }
  }
}`;

/**
 * Une ligne par patient suivi, dans l'ordre de priorité du service Alertes ;
 * un patient sans évaluation (aucune mesure reçue) vient après les autres.
 */
export async function chargerSuivi(medecinId) {
  const [patients, graphql] = await Promise.all([
    appel('/patients'),
    appel('/graphql', { method: 'POST', corps: { query: REQUETE, variables: { medecinId } } }),
  ]);
  if (graphql?.errors?.length) throw erreurGraphql(graphql.errors);

  const actifs = (patients?.elements ?? []).filter((p) => p.actif !== false);
  const suivis = new Map(graphql.data.patientsParPriorite.map((s) => [s.patientId, s]));
  const capteurs = await Promise.all(actifs.map((p) => appel(`/patients/${p.id}/capteur`).catch(() => null)));

  const lignes = actifs.map((patient, i) => {
    const suivi = suivis.get(patient.id);
    return {
      patient,
      evaluation: suivi?.derniereEvaluation ?? null,
      alertesOuvertes: suivi?.alertesOuvertes ?? 0,
      capteur: capteurs[i],
      rang: suivi ? [...suivis.keys()].indexOf(patient.id) : Number.MAX_SAFE_INTEGER,
    };
  });
  return lignes.sort((a, b) => a.rang - b.rang);
}

export function niveauDe(ligne) {
  return ligne.evaluation?.niveau ?? null;
}

export function agePatient(dateNaissance, maintenant = new Date()) {
  const n = new Date(dateNaissance);
  if (Number.isNaN(n.getTime())) return null;
  let age = maintenant.getUTCFullYear() - n.getUTCFullYear();
  const avant = maintenant.getUTCMonth() < n.getUTCMonth()
    || (maintenant.getUTCMonth() === n.getUTCMonth() && maintenant.getUTCDate() < n.getUTCDate());
  if (avant) age -= 1;
  return age;
}

const PLURIELS = {
  CRITIQUE: ['critique', 'critiques'],
  URGENT: ['urgent', 'urgents'],
  A_SURVEILLER: ['à surveiller', 'à surveiller'],
  STABLE: ['stable', 'stables'],
};

/** « 1 critique · 1 urgent · 3 stables » : les niveaux absents ne sont pas listés. */
export function resumeNiveaux(lignes) {
  const parties = [];
  for (const niveau of NIVEAUX) {
    const n = lignes.filter((l) => niveauDe(l) === niveau).length;
    if (n > 0) parties.push(`${n} ${PLURIELS[niveau][n > 1 ? 1 : 0]}`);
  }
  const sans = lignes.filter((l) => niveauDe(l) === null).length;
  if (sans > 0) parties.push(`${sans} sans mesure`);
  return parties.join(' · ');
}

export { LIBELLES };
