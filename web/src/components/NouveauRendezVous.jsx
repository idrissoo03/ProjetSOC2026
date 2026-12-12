import { useState } from 'react';
import { texteErreur } from '../api.js';
import { FORMES, prendreRendezVous } from '../rendezvous.js';
import { champsDateHeure, instantDesChamps } from '../tunis.js';
import { creneauValide } from './ReservationAlerte.jsx';

/** Prise de rendez-vous depuis la fiche du patient (RDV-03). Rien n'est réservé avant « Planifier ». */
export default function NouveauRendezVous({ patientId, onFait }) {
  const [ouvert, setOuvert] = useState(false);
  const [saisie, setSaisie] = useState({ date: '', heure: '', forme: 'PRESENTIEL', motif: '' });
  const [envoi, setEnvoi] = useState(false);
  const [erreur, setErreur] = useState(null);
  const debut = instantDesChamps(saisie.date, saisie.heure);
  const valide = creneauValide(debut) && debut > new Date() && saisie.motif.trim();
  const changer = (cle) => (e) => setSaisie({ ...saisie, [cle]: e.target.value });

  async function envoyer(e) {
    e.preventDefault();
    setEnvoi(true);
    setErreur(null);
    try {
      await prendreRendezVous({ patientId, debut, forme: saisie.forme, motif: saisie.motif.trim() });
      setOuvert(false);
      setSaisie({ date: '', heure: '', forme: 'PRESENTIEL', motif: '' });
      await onFait();
    } catch (err) {
      setErreur(texteErreur(err));
    } finally {
      setEnvoi(false);
    }
  }

  if (!ouvert) {
    return <p><button type="button" className="lien-bouton" onClick={() => setOuvert(true)}>Planifier un rendez-vous</button></p>;
  }
  return (
    <form className="modification-fiche" onSubmit={envoyer} aria-label="Planifier un rendez-vous">
      <div className="reservation__champs">
        <label className="champ-ligne">
          <span className="libelle">Date</span>
          <input type="date" min={champsDateHeure(new Date()).date} value={saisie.date} onChange={changer('date')} />
        </label>
        <label className="champ-ligne">
          <span className="libelle">Heure</span>
          <input type="time" step={1200} min="08:00" max="16:40" value={saisie.heure} onChange={changer('heure')} />
        </label>
        <label className="champ-ligne">
          <span className="libelle">Forme</span>
          <select value={saisie.forme} onChange={changer('forme')}>
            {Object.entries(FORMES).map(([cle, texte]) => <option key={cle} value={cle}>{texte}</option>)}
          </select>
        </label>
        <label className="champ-ligne reservation__motif">
          <span className="libelle">Motif</span>
          <input type="text" value={saisie.motif} onChange={changer('motif')} />
        </label>
      </div>
      {debut && !creneauValide(debut) && <p className="erreur-ligne">Créneaux du lundi au vendredi, de 08:00 à 16:40, toutes les 20 minutes.</p>}
      {erreur && <p className="erreur-ligne" role="alert">{erreur}</p>}
      <div className="actions">
        <button type="submit" className="bouton" disabled={envoi || !valide}>Planifier</button>
        <button type="button" className="bouton bouton--secondaire" onClick={() => setOuvert(false)}>Annuler</button>
      </div>
    </form>
  );
}
