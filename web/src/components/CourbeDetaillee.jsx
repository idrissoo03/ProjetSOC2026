import { useEffect, useState } from 'react';
import { chargerMesures } from '../fichePatient.js';
import { serie } from '../vitales.js';
import GraphiqueDetail from './GraphiqueDetail.jsx';

export const PERIODES = [{ minutes: 30, libelle: '30 min' }, { minutes: 360, libelle: '6 h' }, { minutes: 1440, libelle: '24 h' }];

/**
 * Courbe détaillée avec choix de la période (CON-07, WEB-05). Les 30 minutes viennent de la page, déjà à jour ; une
 * période plus longue est lue à part, toutes les 30 secondes.
 */
export default function CourbeDetaillee({ patientId, constante, mesures, debut, fin, couleur, alertes }) {
  const [minutes, setMinutes] = useState(30);
  const [longues, setLongues] = useState(null); // { minutes, mesures, fin }
  const [erreur, setErreur] = useState(false);

  useEffect(() => {
    if (minutes === 30) return undefined;
    let actif = true;
    const lire = async () => {
      const maintenant = Date.now();
      try {
        const lues = await chargerMesures(patientId, maintenant, minutes);
        if (actif) { setLongues({ minutes, mesures: lues, fin: maintenant }); setErreur(false); }
      } catch {
        if (actif) setErreur(true);
      }
    };
    lire();
    const minuteur = setInterval(() => { if (!document.hidden) lire(); }, 30000);
    return () => { actif = false; clearInterval(minuteur); };
  }, [patientId, minutes]);

  const chargee = minutes !== 30 && longues?.minutes === minutes ? longues : null;
  const affichees = chargee ? chargee.mesures : mesures;
  const jusqua = chargee ? chargee.fin : fin;
  const depuis = chargee ? chargee.fin - minutes * 60000 : debut;

  return (
    <GraphiqueDetail
      constante={constante} points={serie(affichees, constante.cle)} debut={depuis} fin={jusqua} couleur={couleur} alertes={alertes}
    >
      <div className="periodes" role="group" aria-label="Période de la courbe">
        {PERIODES.map((p) => (
          <button
            key={p.minutes} type="button" aria-pressed={p.minutes === minutes}
            className={p.minutes === minutes ? 'lien-bouton periodes--choisie' : 'lien-bouton'}
            onClick={() => setMinutes(p.minutes)}
          >
            {p.libelle}
          </button>
        ))}
        {minutes !== 30 && !chargee && <span className="attenue">{erreur ? 'Période indisponible.' : 'Chargement…'}</span>}
      </div>
    </GraphiqueDetail>
  );
}
