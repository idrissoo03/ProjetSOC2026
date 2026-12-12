import { useState } from 'react';
import { cloturer } from '../alertes.js';
import { compteRenduValide } from '../escalade.js';
import MessageErreur from './MessageErreur.jsx';
import ModificationsFiche, { modificationsFiche, saisieComplete } from './ModificationsFiche.jsx';

/**
 * Compte rendu obligatoire pour clôturer (WEB-16) : « Aucun changement » ou un résumé des modifications, avec au
 * besoin les traitements, antécédents et allergies à mettre à jour dans la fiche.
 */
export default function CompteRenduForm({ alerteId, patientId, onCloture }) {
  const [aucunChangement, setAucunChangement] = useState(false);
  const [resume, setResume] = useState('');
  const [fiche, setFiche] = useState(null); // saisie de la fiche, null tant qu'elle n'est pas ouverte
  const [envoi, setEnvoi] = useState(false);
  const [erreur, setErreur] = useState(null);

  async function envoyer(e) {
    e.preventDefault();
    setEnvoi(true);
    setErreur(null);
    try {
      await cloturer(alerteId, aucunChangement
        ? { aucunChangement: true }
        : { aucunChangement: false, resume: resume.trim(), ...modificationsFiche(fiche) });
      onCloture();
    } catch (err) {
      setErreur(err);
      setEnvoi(false);
    }
  }

  return (
    <form className="compte-rendu" onSubmit={envoyer}>
      <p className="libelle">Compte rendu</p>
      <label className="case">
        <input
          type="checkbox"
          checked={aucunChangement}
          onChange={(e) => {
            setAucunChangement(e.target.checked);
            if (e.target.checked) { setResume(''); setFiche(null); }
          }}
        />
        Aucun changement
      </label>
      <label className="champ champ--large">
        <span className="champ__aide">ou résumé des modifications de la fiche médicale</span>
        <textarea
          rows={2}
          value={resume}
          disabled={aucunChangement}
          onChange={(e) => setResume(e.target.value)}
        />
      </label>
      {!aucunChangement && <ModificationsFiche patientId={patientId} saisie={fiche} onChange={setFiche} />}
      <MessageErreur erreur={erreur} />
      <button
        className="bouton" type="submit"
        disabled={envoi || !compteRenduValide({ aucunChangement, resume }) || !saisieComplete(fiche)}
      >
        Clôturer
      </button>
    </form>
  );
}
