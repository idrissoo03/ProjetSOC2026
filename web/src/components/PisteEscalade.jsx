import { etapes, pauseEnCours, prochaineEtape } from '../escalade.js';
import { heureComplete } from '../temps.js';
import { useMaintenant } from '../useMaintenant.js';
import TempsRelatif from './TempsRelatif.jsx';

/**
 * Piste d'escalade d'une alerte Critique : trois étapes sur une ligne (atteintes en encre, à venir en grisé),
 * puis la prochaine échéance, ou la pause après un appel (WEB-10, WEB-14, WEB-15).
 */
export default function PisteEscalade({ alerte, delais }) {
  const maintenant = useMaintenant();
  const pause = pauseEnCours(alerte, maintenant);
  const prochaine = prochaineEtape(alerte, delais, maintenant);
  const liste = etapes(alerte, alerte.journal);

  return (
    <div className="piste-bloc">
      <ol className="piste" aria-label="Escalade">
        {liste.map((e, i) => (
          <li
            key={e.cle}
            className={[
              'piste__etape',
              e.atteinte && 'piste__etape--atteinte',
              // le trait entre deux étapes n'est foncé que si l'étape suivante est atteinte
              (liste[i + 1] ? liste[i + 1].atteinte : e.atteinte) && 'piste__etape--trait',
            ].filter(Boolean).join(' ')}
          >
            <span className="piste__libelle">{e.libelle}</span>
            {e.atteinte && e.le && <span className="chiffres piste__heure">{heureComplete(e.le)}</span>}
            {e.echec && <span className="piste__echec">échec</span>}
          </li>
        ))}
      </ol>
      {!pause && prochaine && (
        <p className="piste__note">
          {prochaine.le.getTime() > maintenant ? (
            <>Prochaine étape <TempsRelatif date={prochaine.le} /></>
          ) : (
            'Prochaine étape imminente'
          )}
        </p>
      )}
      {alerte.etatAmeliore && alerte.statut === 'OUVERTE' && !alerte.decision && (
        <p className="piste__note">Escalade arrêtée, un médecin doit encore décider.</p>
      )}
    </div>
  );
}
