import { fermerSession, lireJeton } from './session.js';

/**
 * Appel à la Gateway : appel('/patients'), appel('/alertes/x/decision', { method: 'POST', corps: {...} }).
 * Le chemin est relatif à /api. Ajoute le jeton, envoie et reçoit du JSON.
 * En cas d'erreur, lève une Error dont le message est celui du format commun
 * { code, message, details, correlationId, horodatage } (phase 2, section 11).
 */
export async function appel(chemin, options = {}) {
  const { corps, headers, ...reste } = options;
  const entetes = { Accept: 'application/json', ...headers };
  const jeton = lireJeton();
  if (jeton) entetes.Authorization = `Bearer ${jeton}`;
  if (corps !== undefined) entetes['Content-Type'] = 'application/json';

  let reponse;
  try {
    reponse = await fetch(`/api${chemin}`, {
      ...reste,
      headers: entetes,
      body: corps === undefined ? reste.body : JSON.stringify(corps),
    });
  } catch {
    throw erreur('La Gateway ne répond pas. Vérifiez la connexion.', 'SERVICE_INDISPONIBLE');
  }

  const contenu = await lireJson(reponse);

  if (reponse.status === 401 && chemin !== '/connexion') {
    // Jeton absent, expiré ou refusé : retour à la page de connexion.
    fermerSession();
    if (window.location.pathname !== '/connexion') window.location.assign('/connexion');
  }

  if (!reponse.ok) {
    throw erreur(
      contenu?.message || `Le serveur a répondu par une erreur (${reponse.status}).`,
      contenu?.code,
      contenu?.correlationId,
      reponse.status,
      contenu?.details,
    );
  }
  return contenu;
}

async function lireJson(reponse) {
  if (reponse.status === 204) return null;
  const texte = await reponse.text();
  if (!texte) return null;
  try {
    return JSON.parse(texte);
  } catch {
    return null;
  }
}

function erreur(message, code, correlationId, statut, details) {
  const e = new Error(message);
  e.code = code;
  e.correlationId = correlationId;
  e.statut = statut;
  e.details = details;
  e.service = true; // message rédigé par la Gateway ou le client : lisible tel quel
  return e;
}

/** Erreur GraphQL : le message vient du service (en français). */
export function erreurGraphql(erreurs) {
  return erreur(erreurs[0].message, erreurs[0].extensions?.code);
}

/** Texte à afficher : jamais un message technique du navigateur (« r is not iterable »). */
export function texteErreur(e) {
  if (typeof e === 'string') return e;
  return e?.service ? e.message : 'Une erreur inattendue est survenue. Réessayez.';
}
