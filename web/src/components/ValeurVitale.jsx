import { suffixe } from '../niveaux.js';

const FORMAT = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 1 });
// La température garde toujours sa décimale (« 37,0 »).
const TEMPERATURE = new Intl.NumberFormat('fr-FR', { minimumFractionDigits: 1, maximumFractionDigits: 1 });

/**
 * Valeur vitale façon moniteur : grand nombre en mono, petite unité à côté.
 * horsNorme : niveau de la valeur quand elle sort de la plage normale (couleur du niveau), sinon null.
 * libelle : texte accessible, par exemple « Fréquence cardiaque ».
 */
export default function ValeurVitale({ valeur, unite, horsNorme = null, grande = false, libelle }) {
  const classes = ['vitale'];
  if (grande) classes.push('vitale--grande');
  if (horsNorme && horsNorme !== 'STABLE') classes.push(`vitale--${suffixe(horsNorme)}`);
  const texte = valeur === null || valeur === undefined ? '–' : formater(valeur, unite);
  return (
    <span className={classes.join(' ')} aria-label={libelle ? `${libelle} : ${texte} ${unite}` : undefined}>
      <span className="vitale__nombre">{texte}</span>
      <span className="vitale__unite">{unite}</span>
    </span>
  );
}

function formater(valeur, unite) {
  // Tension « 142/91 » : laissée telle quelle.
  return typeof valeur === 'number' ? (unite === '°C' ? TEMPERATURE : FORMAT).format(valeur) : String(valeur);
}
