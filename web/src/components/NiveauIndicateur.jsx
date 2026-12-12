import { LIBELLES, suffixe } from '../niveaux.js';

// Niveau de gravité : barre de couleur à gauche et mot en toutes lettres (WEB-09, NFR-09).
export default function NiveauIndicateur({ niveau }) {
  return <span className={`niveau niveau--${suffixe(niveau)}`}>{LIBELLES[niveau] ?? LIBELLES.STABLE}</span>;
}
