import { Link } from 'react-router-dom';
import { CONTACT_IMMEDIAT, FORMES } from '../rendezvous.js';
import { nomPatient } from '../patients.js';
import { cleJour, heureHM, instantDesChamps, nomDuJour, partiesTunis } from '../tunis.js';
import { creneauValide } from './ReservationAlerte.jsx';
import NiveauIndicateur from './NiveauIndicateur.jsx';

const GRAVITE = { CRITIQUE: 3, URGENT: 2, A_SURVEILLER: 1, STABLE: 0 };

/** Une entrée par patient : sa recommandation la plus grave, puis la plus récente. */
export function unePersonneParEntree(liste) {
  const triees = [...liste].sort((a, b) =>
    GRAVITE[b.evaluation.niveau] - GRAVITE[a.evaluation.niveau]
    || new Date(b.evaluation.horodatage) - new Date(a.evaluation.horodatage));
  return triees.filter((r, i) => triees.findIndex((x) => x.patientId === r.patientId) === i);
}

/** Fin du délai conseillé, compté depuis l'évaluation ; null pour un cas Critique (immédiat). */
export function echeance(reco) {
  return reco.delaiMaxHeures ? new Date(new Date(reco.evaluation.horodatage).getTime() + reco.delaiMaxHeures * 3600000) : null;
}

export const quandCourt = (date) => {
  const jour = partiesTunis(date);
  return `${nomDuJour(jour)} ${jour.jour} à ${heureHM(date)}`;
};

function Delai({ reco }) {
  const fin = echeance(reco);
  if (!fin) return <span>{CONTACT_IMMEDIAT}</span>;
  if (fin < new Date()) return <span>Délai dépassé ({quandCourt(fin)})</span>;
  return <span>À voir avant {quandCourt(fin)}</span>;
}

/** Formulaire de l'entrée ouverte. Le créneau est partagé avec la semaine : le bloc en pointillés le suit. */
function Choix({ reco, choix, pris, envoi, erreur, onChoix, onConfirmer, onRefuser, onFermer }) {
  const debut = instantDesChamps(choix.date, choix.heure);
  const valide = creneauValide(debut) && debut > new Date();
  const fin = echeance(reco);
  const motif = reco.motif === CONTACT_IMMEDIAT ? reco.evaluation.explication : reco.motif;
  const changer = (cle) => (e) => onChoix({ ...choix, [cle]: e.target.value });
  return (
    <form className="planifier__choix" onSubmit={(e) => { e.preventDefault(); onConfirmer(); }}>
      <p className="planifier__motif">{motif}</p>
      {reco.evaluation.niveau === 'CRITIQUE' && <p><Link to="/alertes">Voir l'alerte</Link></p>}
      {reco.creneauProposeDebut && new Date(reco.creneauProposeDebut) <= new Date() && (
        <p className="attenue">Le créneau proposé est passé.</p>
      )}
      <p className="attenue">Cliquez un créneau libre dans la semaine, ou saisissez-le.</p>
      <label className="champ-ligne">
        <span className="libelle">Date</span>
        <input type="date" min={cleJour(partiesTunis(new Date()))} value={choix.date} onChange={changer('date')} />
      </label>
      <label className="champ-ligne">
        <span className="libelle">Heure</span>
        <input type="time" step={1200} min="08:00" max="16:40" value={choix.heure} onChange={changer('heure')} />
      </label>
      <label className="champ-ligne">
        <span className="libelle">Forme</span>
        <select value={choix.forme} onChange={changer('forme')}>
          {Object.entries(FORMES).map(([cle, texte]) => <option key={cle} value={cle}>{texte}</option>)}
        </select>
      </label>
      {debut && !valide && <p className="erreur-ligne">Un créneau à venir, du lundi au vendredi, de 08:00 à 16:40.</p>}
      {valide && pris && <p className="erreur-ligne">Ce créneau est déjà pris dans votre agenda.</p>}
      {valide && fin && debut > fin && <p className="attenue">Ce créneau dépasse le délai conseillé.</p>}
      {erreur && <p className="erreur-ligne" role="alert">{erreur}</p>}
      <button className="bouton" type="submit" disabled={envoi || !valide || pris}>Confirmer le rendez-vous</button>
      <div className="planifier__liens">
        <button type="button" className="lien-bouton" disabled={envoi} onClick={onRefuser}>Refuser</button>
        <button type="button" className="lien-bouton" onClick={onFermer}>Fermer</button>
      </div>
    </form>
  );
}

/** WEB-06 : les rendez-vous recommandés, à côté de la semaine ; accepter, choisir un autre créneau ou refuser. */
export default function APlanifier({ entrees, ouverte, onOuvrir, ...choix }) {
  return (
    <aside className="planifier" aria-label="À planifier">
      <h2>À planifier {entrees && <span className="attenue">{entrees.length}</span>}</h2>
      {entrees?.length === 0 && <p className="attenue">Rien à planifier.</p>}
      <ul>
        {entrees?.map((r) => (
          <li key={r.id} className={r.id === ouverte ? 'planifier__entree planifier__entree--ouverte' : 'planifier__entree'}>
            <button type="button" className="planifier__tete" aria-expanded={r.id === ouverte} onClick={() => onOuvrir(r)}>
              <NiveauIndicateur niveau={r.evaluation.niveau} />
              <strong>{nomPatient(r.patient)}</strong>
              <span className="attenue"><Delai reco={r} /></span>
            </button>
            {r.id === ouverte && <Choix reco={r} {...choix} />}
          </li>
        ))}
      </ul>
    </aside>
  );
}
