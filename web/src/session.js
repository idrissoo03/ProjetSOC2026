// Session du médecin, gardée dans sessionStorage (perdue à la fermeture de l'onglet).
const CLE_JETON = 'jeton';
const CLE_MEDECIN = 'medecin';

export function lireJeton() {
  return sessionStorage.getItem(CLE_JETON);
}

export function lireMedecin() {
  const brut = sessionStorage.getItem(CLE_MEDECIN);
  if (!brut) return null;
  try {
    return JSON.parse(brut);
  } catch {
    return null;
  }
}

/** Enregistre la réponse de POST /api/connexion : { token, medecin }. */
export function ouvrirSession({ token, medecin }) {
  sessionStorage.setItem(CLE_JETON, token);
  sessionStorage.setItem(CLE_MEDECIN, JSON.stringify(medecin));
}

export function fermerSession() {
  sessionStorage.removeItem(CLE_JETON);
  sessionStorage.removeItem(CLE_MEDECIN);
}
