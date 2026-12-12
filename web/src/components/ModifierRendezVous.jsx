import { useState } from 'react';
import { texteErreur } from '../api.js';
import { annulerRendezVous, deplacerRendezVous } from '../rendezvous.js';
import { champsDateHeure, instantDesChamps } from '../tunis.js';
import { creneauValide } from './ReservationAlerte.jsx';

/** WEB-07 : déplacer (RDV-04) ou annuler avec un motif (RDV-05) un rendez-vous à venir. */
export default function ModifierRendezVous({ rdv, onFait }) {
  const [mode, setMode] = useState(null); // null, 'deplacer' ou 'annuler'
  const [champs, setChamps] = useState(() => champsDateHeure(new Date(rdv.debut)));
  const [motif, setMotif] = useState('');
  const [envoi, setEnvoi] = useState(false);
  const [erreur, setErreur] = useState(null);
  const debut = instantDesChamps(champs.date, champs.heure);
  const nouveau = creneauValide(debut) && debut > new Date() && debut.getTime() !== new Date(rdv.debut).getTime();

  async function envoyer(e) {
    e.preventDefault();
    setEnvoi(true);
    setErreur(null);
    try {
      if (mode === 'deplacer') await onFait(await deplacerRendezVous(rdv.id, debut), 'Rendez-vous déplacé.');
      else await onFait(await annulerRendezVous(rdv.id, motif.trim()), 'Rendez-vous annulé.');
    } catch (err) {
      setErreur(texteErreur(err));
      setEnvoi(false);
    }
  }

  if (!mode) {
    return (
      <p className="panneau__actions">
        <button type="button" className="bouton" onClick={() => setMode('deplacer')}>Déplacer</button>
        <button type="button" className="lien-bouton" onClick={() => setMode('annuler')}>Annuler le rendez-vous</button>
      </p>
    );
  }
  return (
    <form className="panneau__formulaire" onSubmit={envoyer}>
      {mode === 'deplacer' ? (
        <>
          <label className="champ-ligne">
            <span className="libelle">Nouvelle date</span>
            <input type="date" value={champs.date} onChange={(e) => setChamps({ ...champs, date: e.target.value })} />
          </label>
          <label className="champ-ligne">
            <span className="libelle">Nouvelle heure</span>
            <input type="time" step={1200} min="08:00" max="16:40" value={champs.heure} onChange={(e) => setChamps({ ...champs, heure: e.target.value })} />
          </label>
        </>
      ) : (
        <label className="champ-ligne">
          <span className="libelle">Motif de l'annulation</span>
          <input type="text" value={motif} onChange={(e) => setMotif(e.target.value)} />
        </label>
      )}
      {erreur && <p className="erreur-ligne" role="alert">{erreur}</p>}
      <button type="submit" className="bouton" disabled={envoi || (mode === 'deplacer' ? !nouveau : !motif.trim())}>
        {mode === 'deplacer' ? 'Confirmer le déplacement' : "Confirmer l'annulation"}
      </button>
      <button type="button" className="lien-bouton" onClick={() => { setMode(null); setErreur(null); }}>Ne rien changer</button>
    </form>
  );
}
