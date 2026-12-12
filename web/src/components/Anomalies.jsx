import { suffixe } from '../niveaux.js';
import { CONSTANTES, niveauDesPoints } from '../vitales.js';

const nombre = (cle, v) => new Intl.NumberFormat('fr-FR', {
  minimumFractionDigits: cle === 'temperature' ? 1 : 0, maximumFractionDigits: 1,
}).format(v);

/**
 * Valeurs d'une évaluation en étiquettes courtes (« FC 133 »), colorées selon leurs points. Par défaut seules les
 * valeurs anormales sont montrées ; `toutes` les montre toutes.
 */
export default function Anomalies({ details = [], toutes = false }) {
  const choisies = CONSTANTES
    .map((c) => ({ ...c, mesure: details.find((d) => d.constante === c.cle) }))
    .filter((c) => c.mesure && (toutes || c.mesure.points > 0));
  return (
    <span className="anomalies">
      {choisies.map((c) => {
        const niveau = niveauDesPoints(c.mesure.points);
        return (
          <span key={c.cle} className={niveau ? `anomalie anomalie--${suffixe(niveau)}` : 'anomalie'} title={c.libelle}>
            {c.court} <span className="chiffres">{nombre(c.cle, c.mesure.valeur)}</span>
          </span>
        );
      })}
    </span>
  );
}
