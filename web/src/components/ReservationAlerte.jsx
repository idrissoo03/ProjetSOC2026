import { useCallback, useEffect, useRef, useState } from 'react';
import { creneauPropose, planifier } from '../alertes.js';
import { texteErreur } from '../api.js';
import { FORMES } from '../rendezvous.js';
import { LIBELLES } from '../niveaux.js';
import { champsDateHeure, heureHM, instantDesChamps, jourEtMois, nomDuJour, partiesTunis } from '../tunis.js';

/** Un début valide de l'agenda : lundi à vendredi, 08:00 à 16:40, toutes les 20 minutes (heure de Tunis). */
export function creneauValide(debut) {
  if (!debut) return false;
  const jour = partiesTunis(debut).jourSemaine;
  const [h, m] = heureHM(debut).split(':').map(Number);
  return jour >= 1 && jour <= 5 && h >= 8 && h < 17 && m % 20 === 0;
}

const quand = (date) => {
  const jour = partiesTunis(date);
  return `${nomDuJour(jour)} ${jourEtMois(jour)} à ${heureHM(date)}`;
};

const motifParDefaut = (alerte) => {
  const creee = new Date(alerte.creeLe);
  const niveau = alerte.niveau === 'URGENT' ? 'urgente' : LIBELLES[alerte.niveau].toLowerCase();
  return `Alerte ${niveau} du ${jourEtMois(partiesTunis(creee))} à ${heureHM(creee)}`;
};

/**
 * Choix du créneau sur une alerte (phase 1 scénario 1, étape 8), dans la section de l'alerte. Rien n'est réservé
 * ni décidé avant « Planifier le rendez-vous » ; en cas d'échec le panneau reste ouvert.
 */
export default function ReservationAlerte({ alerte, onAnnuler, onPlanifie }) {
  const [propose, setPropose] = useState(undefined); // undefined : recherche ; null : aucun créneau
  const [date, setDate] = useState('');
  const [heure, setHeure] = useState('');
  const [forme, setForme] = useState(alerte.niveau === 'CRITIQUE' ? 'URGENCES' : 'PRESENTIEL');
  const [motif, setMotif] = useState(() => motifParDefaut(alerte));
  const [envoi, setEnvoi] = useState(false);
  const [erreur, setErreur] = useState(null);
  const saisi = useRef(false);

  const choisir = (debut) => {
    const champs = champsDateHeure(debut);
    setDate(champs.date);
    setHeure(champs.heure);
  };

  const chercher = useCallback(async () => {
    try {
      const creneau = await creneauPropose(alerte.id);
      const debut = creneau?.debut ? new Date(creneau.debut) : null;
      setPropose(debut);
      if (debut && !saisi.current) choisir(debut); // présélection, sans écraser une saisie
    } catch (e) {
      setPropose(null);
      setErreur(texteErreur(e));
    }
  }, [alerte.id]);

  useEffect(() => { chercher(); }, [chercher]);

  const debut = instantDesChamps(date, heure);
  const valide = creneauValide(debut);

  async function envoyer(e) {
    e.preventDefault();
    setEnvoi(true);
    setErreur(null);
    try {
      await planifier(alerte.id, { debut, forme, motif });
      await onPlanifie();
    } catch (err) {
      setErreur(texteErreur(err));
      setEnvoi(false);
      if (err.code === 'CRENEAU_OCCUPE') chercher();
    }
  }

  const saisir = (poser) => (e) => { saisi.current = true; poser(e.target.value); };

  return (
    <form className="reservation" onSubmit={envoyer} aria-label="Planifier un rendez-vous">
      <p className="reservation__propose">
        {propose === undefined && <span className="attenue">Recherche d'un créneau…</span>}
        {propose === null && <span className="attenue">Aucun créneau libre dans le délai : choisissez une date.</span>}
        {propose && (
          <>
            Premier créneau libre : <span className="chiffres">{quand(propose)}</span>
            {debut?.getTime() !== propose.getTime() && (
              <button type="button" className="lien-bouton" onClick={() => choisir(propose)}>Choisir ce créneau</button>
            )}
          </>
        )}
      </p>
      <div className="reservation__champs">
        <label className="champ-ligne">
          <span className="libelle">Date</span>
          <input type="date" min={champsDateHeure(new Date()).date} value={date} onChange={saisir(setDate)} />
        </label>
        <label className="champ-ligne">
          <span className="libelle">Heure</span>
          <input type="time" step={1200} min="08:00" max="16:40" value={heure} onChange={saisir(setHeure)} />
        </label>
        <label className="champ-ligne">
          <span className="libelle">Forme</span>
          <select value={forme} onChange={(e) => setForme(e.target.value)}>
            {Object.entries(FORMES).map(([cle, texte]) => <option key={cle} value={cle}>{texte}</option>)}
          </select>
        </label>
        <label className="champ-ligne reservation__motif">
          <span className="libelle">Motif</span>
          <input type="text" value={motif} onChange={(e) => setMotif(e.target.value)} />
        </label>
      </div>
      {debut && !valide && (
        <p className="erreur-ligne">Créneaux du lundi au vendredi, de 08:00 à 16:40, toutes les 20 minutes.</p>
      )}
      {erreur && <p className="erreur-ligne" role="alert">{erreur}</p>}
      <div className="actions">
        <button type="submit" className="bouton" disabled={envoi || !valide || !motif.trim()}>Planifier le rendez-vous</button>
        <button type="button" className="bouton bouton--secondaire" onClick={onAnnuler}>Annuler</button>
      </div>
    </form>
  );
}
