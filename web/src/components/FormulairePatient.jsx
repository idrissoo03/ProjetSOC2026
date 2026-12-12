import { useState } from 'react';
import { texteErreur } from '../api.js';
import { cleJour, partiesTunis } from '../tunis.js';

const VIDE = { nom: '', prenom: '', dateNaissance: '', telephone: '', adresse: '', capteurId: '' };

/**
 * Formulaire en ligne d'un patient (PAT-01 création, PAT-04 modification).
 * CAPTEUR_DEJA_UTILISE (409) est affiché sous le champ du capteur ; les autres refus du service en bas du formulaire.
 */
export default function FormulairePatient({ patient, libelle, onEnvoyer, onAnnuler }) {
  const [valeurs, setValeurs] = useState(patient ? {
    nom: patient.nom, prenom: patient.prenom, dateNaissance: patient.dateNaissance,
    telephone: patient.telephone, adresse: patient.adresse ?? '', capteurId: patient.capteurId,
  } : VIDE);
  const [erreurCapteur, setErreurCapteur] = useState(null);
  const [erreur, setErreur] = useState(null);
  const [envoi, setEnvoi] = useState(false);
  const complet = Object.values(valeurs).every((v) => v.trim() !== '');
  const aujourdhui = cleJour(partiesTunis(new Date()));

  const champ = (cle) => ({
    value: valeurs[cle],
    onChange: (e) => {
      setValeurs((v) => ({ ...v, [cle]: e.target.value }));
      if (cle === 'capteurId') setErreurCapteur(null);
    },
  });

  async function envoyer(e) {
    e.preventDefault();
    setEnvoi(true);
    setErreur(null);
    setErreurCapteur(null);
    try {
      await onEnvoyer(Object.fromEntries(Object.entries(valeurs).map(([k, v]) => [k, v.trim()])));
    } catch (err) {
      if (err.code === 'CAPTEUR_DEJA_UTILISE') setErreurCapteur(err.message);
      else setErreur(err);
      setEnvoi(false);
    }
  }

  return (
    <form className="formulaire-patient" onSubmit={envoyer}>
      <div className="formulaire-patient__champs">
        <label className="champ-ligne"><span className="libelle">Nom</span><input {...champ('nom')} maxLength={100} autoComplete="off" /></label>
        <label className="champ-ligne"><span className="libelle">Prénom</span><input {...champ('prenom')} maxLength={100} autoComplete="off" /></label>
        <label className="champ-ligne">
          <span className="libelle">Date de naissance</span>
          <input type="date" max={aujourdhui} {...champ('dateNaissance')} />
        </label>
        <label className="champ-ligne"><span className="libelle">Téléphone</span><input className="chiffres" {...champ('telephone')} maxLength={30} autoComplete="off" /></label>
        <label className="champ-ligne champ-ligne--large"><span className="libelle">Adresse</span><input {...champ('adresse')} maxLength={255} autoComplete="off" /></label>
        <label className={erreurCapteur ? 'champ-ligne champ-ligne--erreur' : 'champ-ligne'}>
          <span className="libelle">Identifiant du capteur</span>
          <input className="chiffres" {...champ('capteurId')} maxLength={64} autoComplete="off" aria-invalid={Boolean(erreurCapteur)} />
          {erreurCapteur && <span className="erreur-ligne" role="alert">{erreurCapteur}</span>}
        </label>
      </div>
      {erreur && (
        <div className="erreur-ligne" role="alert">
          <p>{texteErreur(erreur)}</p>
          {erreur.details?.map((d) => <p key={d}>{d}</p>)}
        </div>
      )}
      <div className="actions">
        <button className="bouton" type="submit" disabled={envoi || !complet}>{libelle}</button>
        <button className="bouton bouton--secondaire" type="button" onClick={onAnnuler}>Annuler</button>
      </div>
    </form>
  );
}
