import { useState } from 'react';
import { modifierFiche } from '../fichePatient.js';
import { dateCourte, heureHM } from '../tunis.js';
import MessageErreur from './MessageErreur.jsx';

const dateTraitement = (iso) => dateCourte(new Date(`${iso}T12:00:00Z`));

/** Formulaire de PAT-14 : antécédents et allergies, avec un résumé obligatoire conservé dans l'historique. */
function ModificationFiche({ patient, onFait, onAnnuler }) {
  const fiche = patient.ficheMedicale;
  const [antecedents, setAntecedents] = useState(fiche.antecedents ?? '');
  const [allergies, setAllergies] = useState(fiche.allergies ?? '');
  const [resume, setResume] = useState('');
  const [envoi, setEnvoi] = useState(false);
  const [erreur, setErreur] = useState(null);

  async function envoyer(e) {
    e.preventDefault();
    setEnvoi(true);
    setErreur(null);
    try {
      await modifierFiche(patient.id, { antecedents: antecedents.trim(), allergies: allergies.trim(), resume: resume.trim() });
      await onFait();
    } catch (err) {
      setErreur(err);
      setEnvoi(false);
    }
  }

  return (
    <form className="modification-fiche" onSubmit={envoyer}>
      <label className="champ champ--large"><span className="libelle">Antécédents</span><textarea rows={2} value={antecedents} onChange={(e) => setAntecedents(e.target.value)} /></label>
      <label className="champ champ--large"><span className="libelle">Allergies</span><textarea rows={2} value={allergies} onChange={(e) => setAllergies(e.target.value)} /></label>
      <label className="champ champ--large">
        <span className="libelle">Résumé de la modification</span>
        <input value={resume} onChange={(e) => setResume(e.target.value)} maxLength={2000} />
      </label>
      <MessageErreur erreur={erreur} />
      <div className="actions">
        <button className="bouton" type="submit" disabled={envoi || !resume.trim()}>Enregistrer</button>
        <button className="bouton bouton--secondaire" type="button" onClick={onAnnuler}>Annuler</button>
      </div>
    </form>
  );
}

/** Colonne de gauche : traitements, antécédents, allergies, modification et historique des modifications (WEB-05, PAT-13, PAT-14). */
export default function FicheMedicale({ patient, historique, peutModifier, onChange }) {
  const [edition, setEdition] = useState(false);
  const fiche = patient.ficheMedicale;
  return (
    <section className="bloc">
      <h2>Fiche médicale</h2>

      <h3 className="libelle">Traitements</h3>
      {fiche.traitements.length === 0 ? (
        <p className="attenue">Aucun traitement.</p>
      ) : (
        <table className="tableau tableau--compact">
          <thead>
            <tr><th>Médicament</th><th>Dose</th><th>Fréquence</th><th>Depuis</th></tr>
          </thead>
          <tbody>
            {fiche.traitements.map((t) => (
              <tr key={t.id}>
                <td>{t.medicament}</td>
                <td className="chiffres">{t.dose}</td>
                <td>{t.frequence}</td>
                <td className="chiffres">
                  {dateTraitement(t.debut)}
                  {t.fin && <span className="attenue"> · arrêté le {dateTraitement(t.fin)}</span>}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {edition ? (
        <ModificationFiche patient={patient} onAnnuler={() => setEdition(false)} onFait={async () => { setEdition(false); await onChange(); }} />
      ) : (
        <>
          <h3 className="libelle bloc__sous-titre">Antécédents</h3>
          <p>{fiche.antecedents || <span className="attenue">Aucun antécédent renseigné.</span>}</p>
          <h3 className="libelle bloc__sous-titre">Allergies</h3>
          <p>{fiche.allergies || <span className="attenue">Aucune allergie renseignée.</span>}</p>
          {peutModifier && (
            <p className="actions">
              <button type="button" className="bouton bouton--secondaire" onClick={() => setEdition(true)}>Modifier la fiche</button>
            </p>
          )}
        </>
      )}

      <h3 className="libelle bloc__sous-titre">Historique des modifications</h3>
      {historique.length === 0 ? (
        <p className="attenue">Aucune modification enregistrée.</p>
      ) : (
        <ol className="journal journal--large" aria-label="Historique des modifications de la fiche">
          {historique.slice(0, 8).map((m) => (
            <li key={m.id}>
              <span className="chiffres journal__heure journal__heure--date">{dateCourte(new Date(m.date))} {heureHM(new Date(m.date))}</span>
              <span>
                {m.aucunChangement ? <span className="attenue">Aucun changement</span> : m.resume}
                {m.alerteId && <span className="attenue"> · à la clôture d'une alerte</span>}
              </span>
            </li>
          ))}
        </ol>
      )}
    </section>
  );
}
