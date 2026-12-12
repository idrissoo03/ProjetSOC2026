import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { texteErreur } from '../api.js';
import { DECISIONS } from '../escalade.js';
import { chargerDetailAlerte } from '../fichePatient.js';
import { dateCourte, heureHM } from '../tunis.js';
import Journal from './Journal.jsx';
import NiveauIndicateur from './NiveauIndicateur.jsx';
import TempsRelatif from './TempsRelatif.jsx';

const VISIBLES = 5;
const STATUTS = { OUVERTE: 'Ouverte', DECIDEE: 'Décidée', CLOTUREE: 'Clôturée' };

const quand = (date) => `${dateCourte(new Date(date))} à ${heureHM(new Date(date))}`;

/** Ce qui s'est passé : score à la création, journal, décision et compte rendu (ALE-06, ALE-14). */
function Detail({ alerte }) {
  const [detail, setDetail] = useState(null);
  const [erreur, setErreur] = useState(null);

  useEffect(() => {
    let actif = true;
    chargerDetailAlerte(alerte.id)
      .then((d) => { if (actif) { setDetail(d); setErreur(null); } })
      .catch((e) => { if (actif) setErreur(texteErreur(e)); });
    return () => { actif = false; };
  }, [alerte.id, alerte.statut]);

  if (erreur) return <p className="erreur-ligne" role="alert">{erreur}</p>;
  if (!detail) return <p className="attenue">Chargement…</p>;
  const { evaluation, journal, commentaire, compteRendu } = detail;
  return (
    <>
      <p>{evaluation.explication}</p>
      <Journal notifications={journal} />
      <dl>
        <dt className="libelle">Décision</dt>
        <dd>
          {alerte.decision ? (
            <>
              {alerte.decision === 'RENDEZ_VOUS_PLANIFIE' && commentaire ? commentaire : DECISIONS[alerte.decision] ?? alerte.decision}
              {alerte.decisionLe && <span className="attenue">, le {quand(alerte.decisionLe)}</span>}
            </>
          ) : (
            <span className="attenue">Aucune pour le moment. <Link to="/alertes">Traiter l'alerte</Link></span>
          )}
        </dd>
        <dt className="libelle">Compte rendu</dt>
        <dd>
          {compteRendu
            ? (compteRendu.aucunChangement ? 'Aucun changement' : compteRendu.resume)
            : <span className="attenue">Pas encore rédigé</span>}
        </dd>
      </dl>
    </>
  );
}

/** WEB-05 : les alertes passées du patient ; un clic ouvre le détail sous la ligne. */
export default function HistoriqueAlertes({ alertes }) {
  const [ouverte, setOuverte] = useState(null);
  const [toutes, setToutes] = useState(false);

  if (alertes.length === 0) return <p className="attenue">Aucune alerte.</p>;
  return (
    <>
      <ul className="liste-lignes historique">
        {(toutes ? alertes : alertes.slice(0, VISIBLES)).map((a) => (
          <li key={a.id}>
            <button
              type="button" className="historique__tete" aria-expanded={a.id === ouverte}
              onClick={() => setOuverte(a.id === ouverte ? null : a.id)}
            >
              <NiveauIndicateur niveau={a.niveau} />
              <span>
                Créée <TempsRelatif date={a.creeLe} />
                <span className="attenue"> · {STATUTS[a.statut] ?? a.statut}{a.decision ? `, ${DECISIONS[a.decision] ?? a.decision}` : ''}</span>
              </span>
              <span className="historique__chevron" aria-hidden="true">{a.id === ouverte ? '▾' : '▸'}</span>
            </button>
            {a.id === ouverte && <div className="historique__detail"><Detail alerte={a} /></div>}
          </li>
        ))}
      </ul>
      {alertes.length > VISIBLES && (
        <p>
          <button type="button" className="lien-bouton" onClick={() => setToutes(!toutes)}>
            {toutes ? 'Voir moins' : `Voir les ${alertes.length} alertes`}
          </button>
        </p>
      )}
    </>
  );
}
