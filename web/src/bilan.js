import { appel, erreurGraphql } from './api.js';
import { identitePatient } from './patients.js';

/** Alertes créées depuis un instant (ALE-06, filtre « depuis ») ; la garde ne voit que les transmises (ALE-17). */
export async function chargerBilan(medecin, depuis) {
  const filtre = medecin.role === 'GARDE' ? '' : `medecinId: "${medecin.id}", `;
  const rep = await appel('/graphql', {
    method: 'POST',
    corps: { query: `{ alertes(${filtre}depuis: "${depuis.toISOString()}") { id patientId niveau statut creeLe decision decisionLe transmiseGardeLe } }` },
  });
  if (rep?.errors?.length) throw erreurGraphql(rep.errors);
  const alertes = [...rep.data.alertes].sort((a, b) => new Date(b.creeLe) - new Date(a.creeLe));
  const patients = await Promise.all([...new Set(alertes.map((a) => a.patientId))].map((id) => identitePatient(id).catch(() => null)));
  const parId = new Map(patients.filter(Boolean).map((p) => [p.id, p]));
  return alertes.map((a) => ({ ...a, patient: parId.get(a.patientId) }));
}

export const delaiDecision = (a) => (a.decisionLe ? (new Date(a.decisionLe) - new Date(a.creeLe)) / 1000 : null);

/** Chiffres du bilan. Le délai médian ne compte que les alertes décidées. */
export function resumer(alertes) {
  const delais = alertes.map(delaiDecision).filter((d) => d !== null).sort((a, b) => a - b);
  const milieu = Math.floor(delais.length / 2);
  return {
    total: alertes.length,
    critiques: alertes.filter((a) => a.niveau === 'CRITIQUE').length,
    ouvertes: alertes.filter((a) => a.statut === 'OUVERTE').length,
    comptesRendus: alertes.filter((a) => a.statut === 'DECIDEE').length,
    cloturees: alertes.filter((a) => a.statut === 'CLOTUREE').length,
    transmises: alertes.filter((a) => a.transmiseGardeLe).length,
    delaiMedian: delais.length ? (delais.length % 2 ? delais[milieu] : (delais[milieu - 1] + delais[milieu]) / 2) : null,
  };
}
