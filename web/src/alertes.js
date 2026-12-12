import { appel, erreurGraphql } from './api.js';
import { identitePatient } from './patients.js';

// Données de la page Alertes (WEB-04, WEB-10, WEB-14, WEB-16) : alertes ouvertes et décidées (compte rendu à faire)
// lues par GraphQL, identité des patients par GET /api/patients/{id} (le médecin de garde y a accès),
// journal par notifications(alerteId), délais des paliers par GET /api/escalade.
const CHAMPS = `id patientId medecinId niveau niveauActuel etatAmeliore statut creeLe palier palierLe transmiseGardeLe
  pauseJusqua decision decisionLe commentaire`;

/**
 * Un médecin référent interroge ses alertes (medecinId) ; le médecin de garde n'en passe pas :
 * le service ne lui renvoie que les alertes transmises (ALE-11).
 */
export async function chargerAlertes(medecin) {
  const filtre = medecin.role === 'GARDE' ? '' : `medecinId: "${medecin.id}", `;
  const base = await appel('/graphql', {
    method: 'POST',
    corps: {
      query: `{ ouvertes: alertes(${filtre}statut: OUVERTE) { ${CHAMPS} } decidees: alertes(${filtre}statut: DECIDEE) { ${CHAMPS} } }`,
    },
  });
  if (base?.errors?.length) throw erreurGraphql(base.errors);
  const { ouvertes, decidees } = base.data;

  const toutes = [...ouvertes, ...decidees];
  const alias = toutes.map((a, i) => `n${i}: notifications(alerteId: "${a.id}") { id type destinataire contenu statut envoyeLe }`);
  const [journaux, patients] = await Promise.all([
    toutes.length
      ? appel('/graphql', { method: 'POST', corps: { query: `{ ${alias.join(' ')} }` } })
      : { data: {} },
    Promise.all([...new Set(toutes.map((a) => a.patientId))].map(identitePatient)),
  ]);
  if (journaux?.errors?.length) throw erreurGraphql(journaux.errors);
  const patientParId = new Map(patients.map((p) => [p.id, p]));
  const [actuelles, referents] = await Promise.all([
    chargerEvaluations([...patientParId.keys()]),
    medecin.role === 'GARDE' ? chargerReferents(toutes.map((a) => a.medecinId)) : new Map(),
  ]);

  const enrichir = (a) => {
    const i = toutes.indexOf(a);
    const journal = [...(journaux.data[`n${i}`] ?? [])].sort((x, y) => new Date(x.envoyeLe) - new Date(y.envoyeLe));
    return {
      ...a, patient: patientParId.get(a.patientId), journal,
      actuel: actuelles.get(a.patientId), referent: referents.get(a.medecinId),
    };
  };
  return { ouvertes: ouvertes.map(enrichir), decidees: decidees.map(enrichir) };
}

/** Dernière évaluation de chaque patient, pour les valeurs actuelles sur l'alerte ; absente en cas d'échec. */
async function chargerEvaluations(patientIds) {
  if (!patientIds.length) return new Map();
  const alias = patientIds.map((id, i) => `p${i}: patient(patientId: "${id}") { derniereEvaluation { horodatage details { constante valeur points } } }`);
  try {
    const rep = await appel('/graphql', { method: 'POST', corps: { query: `{ ${alias.join(' ')} }` } });
    return new Map(patientIds.map((id, i) => [id, rep?.data?.[`p${i}`]?.derniereEvaluation]));
  } catch {
    return new Map();
  }
}

const medecins = new Map();

/** WEB-13 : nom des médecins référents, pour la vue de garde. */
async function chargerReferents(ids) {
  await Promise.all([...new Set(ids.filter(Boolean))].map(async (id) => {
    if (medecins.has(id)) return;
    try {
      medecins.set(id, await appel(`/medecins/${id}`));
    } catch {
      // le nom manquera, l'alerte reste traitable
    }
  }));
  return medecins;
}

export async function chargerDelais() {
  try {
    return (await appel('/escalade'))?.critiqueMinutes ?? [];
  } catch {
    return []; // sans les délais, seul le compte à rebours disparaît
  }
}

export const appeler = (id) => appel(`/alertes/${id}/appel`, { method: 'POST' });
export const decider = (id, decision) => appel(`/alertes/${id}/decision`, { method: 'POST', corps: { decision } });
export const creneauPropose = async (id) => (await appel(`/alertes/${id}/creneau`))?.creneau ?? null;
export const planifier = (id, { debut, forme, motif }) =>
  appel(`/alertes/${id}/rendez-vous`, { method: 'POST', corps: { debut: debut.toISOString(), forme, motif } });
export const cloturer = (id, compteRendu) => appel(`/alertes/${id}/compte-rendu`, { method: 'POST', corps: compteRendu });
