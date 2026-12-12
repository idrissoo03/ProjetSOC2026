import { useState } from 'react';
import { appel } from '../api.js';
import { cleJour, partiesTunis } from '../tunis.js';
import MessageErreur from './MessageErreur.jsx';

const CHAMPS = [['medicament', 'Médicament'], ['dose', 'Dose'], ['frequence', 'Fréquence']];
const aujourdhui = () => cleJour(partiesTunis(new Date()));

const ouvrir = (fiche) => ({
  avant: fiche,
  antecedents: fiche.antecedents ?? '',
  allergies: fiche.allergies ?? '',
  // Les traitements déjà arrêtés ne se modifient plus.
  traitements: fiche.traitements.filter((t) => !t.fin).map((t) => ({ ...t, arret: false })),
  nouveaux: [],
});

const ligneComplete = (t) => CHAMPS.every(([cle]) => t[cle].trim());

/** Faux tant qu'un traitement est à moitié saisi. */
export const saisieComplete = (saisie) => !saisie || [...saisie.traitements, ...saisie.nouveaux].every(ligneComplete);

/** Ce qui a changé seulement : ce qui n'est pas envoyé reste tel quel dans la fiche. */
export function modificationsFiche(saisie) {
  if (!saisie) return {};
  const { avant } = saisie;
  const corps = {};
  for (const cle of ['antecedents', 'allergies']) {
    if (saisie[cle].trim() !== (avant[cle] ?? '')) corps[cle] = saisie[cle].trim();
  }
  const net = ({ id, medicament, dose, frequence, debut, fin }) => ({
    id, medicament: medicament.trim(), dose: dose.trim(), frequence: frequence.trim(), debut, fin: fin ?? null,
  });
  const modifies = saisie.traitements
    .filter((t) => {
      const ancien = avant.traitements.find((a) => a.id === t.id);
      return t.arret || CHAMPS.some(([cle]) => t[cle].trim() !== ancien[cle]);
    })
    .map((t) => net({ ...t, fin: t.arret ? aujourdhui() : null }));
  const traitements = [...modifies, ...saisie.nouveaux.map((t) => net({ ...t, debut: aujourdhui() }))];
  if (traitements.length) corps.traitements = traitements;
  return corps;
}

function Ligne({ traitement, nom, onChange, children }) {
  return (
    <div className="fiche-saisie__traitement">
      {CHAMPS.map(([cle, libelle]) => (
        <input
          key={cle} aria-label={`${libelle} ${nom}`} placeholder={libelle} maxLength={100} value={traitement[cle]}
          disabled={traitement.arret} onChange={(e) => onChange({ ...traitement, [cle]: e.target.value })}
        />
      ))}
      {children}
    </div>
  );
}

/** WEB-16, PAT-13 : mise à jour de la fiche depuis le compte rendu. La fiche est lue à l'ouverture. */
export default function ModificationsFiche({ patientId, saisie, onChange }) {
  const [erreur, setErreur] = useState(null);

  async function charger() {
    setErreur(null);
    try {
      onChange(ouvrir((await appel(`/patients/${patientId}`)).ficheMedicale));
    } catch (e) {
      setErreur(e);
    }
  }

  if (!saisie) {
    return (
      <p>
        <button type="button" className="lien-bouton" onClick={charger}>Modifier la fiche médicale</button>
        <MessageErreur erreur={erreur} />
      </p>
    );
  }

  const remplacer = (liste, i, valeur) => onChange({ ...saisie, [liste]: saisie[liste].map((t, j) => (j === i ? valeur : t)) });
  return (
    <fieldset className="fiche-saisie">
      <legend className="libelle">Traitements</legend>
      {saisie.traitements.map((t, i) => (
        <Ligne key={t.id} traitement={t} nom={`du traitement ${i + 1}`} onChange={(v) => remplacer('traitements', i, v)}>
          <label className="case">
            <input type="checkbox" checked={t.arret} onChange={(e) => remplacer('traitements', i, { ...t, arret: e.target.checked })} />
            Arrêter
          </label>
        </Ligne>
      ))}
      {saisie.nouveaux.map((t, i) => (
        <Ligne key={t.cle} traitement={t} nom={`du nouveau traitement ${i + 1}`} onChange={(v) => remplacer('nouveaux', i, v)}>
          <button
            type="button" className="lien-bouton"
            onClick={() => onChange({ ...saisie, nouveaux: saisie.nouveaux.filter((_, j) => j !== i) })}
          >
            Retirer
          </button>
        </Ligne>
      ))}
      <p>
        <button
          type="button" className="lien-bouton"
          onClick={() => onChange({ ...saisie, nouveaux: [...saisie.nouveaux, { cle: Date.now() + saisie.nouveaux.length, medicament: '', dose: '', frequence: '' }] })}
        >
          Ajouter un traitement
        </button>
      </p>
      {['antecedents', 'allergies'].map((cle) => (
        <label key={cle} className="champ champ--large">
          <span className="libelle">{cle === 'antecedents' ? 'Antécédents' : 'Allergies'}</span>
          <textarea rows={2} value={saisie[cle]} onChange={(e) => onChange({ ...saisie, [cle]: e.target.value })} />
        </label>
      ))}
      <p><button type="button" className="lien-bouton" onClick={() => onChange(null)}>Ne pas modifier la fiche</button></p>
    </fieldset>
  );
}
