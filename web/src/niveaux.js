// Niveaux de gravité (enum Niveau des contrats) : toujours couleur ET mot (WEB-09, NFR-09).
export const NIVEAUX = ['CRITIQUE', 'URGENT', 'A_SURVEILLER', 'STABLE'];

export const LIBELLES = {
  CRITIQUE: 'Critique',
  URGENT: 'Urgent',
  A_SURVEILLER: 'À surveiller',
  STABLE: 'Stable',
};

/** Suffixe de classe CSS d'un niveau : niveau--critique, ligne--a-surveiller… */
export function suffixe(niveau) {
  return NIVEAUX.includes(niveau) ? niveau.toLowerCase().replace('_', '-') : 'stable';
}

/** Classe d'une ligne de tableau : barre de 4 px à gauche, teinte rouge si critique. */
export function classeLigne(niveau, devenuCritique = false) {
  const classes = [`ligne--${suffixe(niveau)}`];
  if (devenuCritique && niveau === 'CRITIQUE') classes.push('ligne--devient-critique');
  return classes.join(' ');
}
