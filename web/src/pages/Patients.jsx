import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { creerPatient, listerPatients, modifierPatient, retirerPatient } from '../fichePatient.js';
import { appel, texteErreur } from '../api.js';
import { lireMedecin } from '../session.js';
import { agePatient } from '../suivi.js';
import { dateCourte } from '../tunis.js';
import Chargement from '../components/Chargement.jsx';
import FormulairePatient from '../components/FormulairePatient.jsx';
import MessageErreur from '../components/MessageErreur.jsx';
import Vide from '../components/Vide.jsx';

const TAILLE = 20;
const COLONNES = 5;

/** Ligne de confirmation, sans fenêtre modale : le retrait du suivi désactive le patient, il n'est jamais supprimé (PAT-06). */
function ConfirmationRetrait({ patient, onConfirmer, onAnnuler }) {
  const [envoi, setEnvoi] = useState(false);
  const [erreur, setErreur] = useState(null);
  async function confirmer() {
    setEnvoi(true);
    try {
      await onConfirmer();
    } catch (e) {
      setErreur(texteErreur(e));
      setEnvoi(false);
    }
  }
  return (
    <tr className="ligne-ouverte">
      <td colSpan={COLONNES}>
        <p className="confirmation">
          Retirer {patient.prenom} {patient.nom} du suivi ? Sa fiche, ses mesures et ses alertes restent consultables.
        </p>
        <div className="actions">
          <button className="bouton" type="button" disabled={envoi} onClick={confirmer}>Retirer du suivi</button>
          <button className="bouton bouton--secondaire" type="button" onClick={onAnnuler}>Annuler</button>
        </div>
        {erreur && <p className="erreur-ligne" role="alert">{erreur}</p>}
      </td>
    </tr>
  );
}

/** WEB-08 : patients suivis, recherche, ajout, modification et retrait du suivi. */
export default function Patients() {
  const peutEcrire = lireMedecin()?.role !== 'GARDE';
  const [saisie, setSaisie] = useState('');
  const [q, setQ] = useState('');
  const [page, setPage] = useState(0);
  const [resultat, setResultat] = useState(null);
  const [erreur, setErreur] = useState(null);
  const [ajout, setAjout] = useState(false);
  const [edition, setEdition] = useState(null);
  const [retrait, setRetrait] = useState(null);

  // La recherche part 300 ms après la dernière frappe.
  useEffect(() => {
    const t = setTimeout(() => { setQ(saisie.trim()); setPage(0); }, 300);
    return () => clearTimeout(t);
  }, [saisie]);

  const charger = useCallback(async () => {
    try {
      setResultat(await listerPatients({ q, page, taille: TAILLE }));
      setErreur(null);
    } catch (e) {
      setErreur(e);
    }
  }, [q, page]);

  useEffect(() => { charger(); }, [charger]);

  if (!resultat) return erreur ? <MessageErreur erreur={erreur} onReessayer={charger} /> : <Chargement />;

  const pages = Math.ceil(resultat.total / TAILLE);

  return (
    <>
      <div className="titre-ligne">
        <h1>Patients</h1>
        <span className="attenue">{resultat.total} suivi{resultat.total > 1 ? 's' : ''}</span>
        <label className="recherche">
          <span className="sr-seulement">Rechercher un patient</span>
          <input type="search" placeholder="Rechercher par nom" value={saisie} onChange={(e) => setSaisie(e.target.value)} />
        </label>
        {peutEcrire && (
          <button type="button" className="bouton" disabled={ajout} onClick={() => { setAjout(true); setEdition(null); setRetrait(null); }}>
            Ajouter un patient
          </button>
        )}
      </div>

      {ajout && (
        <section className="ligne-ouverte ligne-ouverte--bloc" aria-label="Nouveau patient">
          <FormulairePatient
            libelle="Enregistrer"
            onAnnuler={() => setAjout(false)}
            onEnvoyer={async (corps) => { await creerPatient(corps); setAjout(false); await charger(); }}
          />
        </section>
      )}

      {erreur && <MessageErreur erreur={`Actualisation impossible : ${texteErreur(erreur)}`} />}

      {resultat.elements.length === 0 ? (
        <Vide>{q ? 'Aucun patient ne correspond à cette recherche.' : 'Aucun patient suivi.'}</Vide>
      ) : (
        <table className="tableau tableau--patients">
          <thead>
            <tr>
              <th>Patient</th>
              <th>Naissance</th>
              <th>Téléphone</th>
              <th>Capteur</th>
              <th><span className="sr-seulement">Actions</span></th>
            </tr>
          </thead>
          <tbody>
            {resultat.elements.flatMap((p) => [
              <tr key={p.id}>
                <td>
                  <Link className="nom-patient" to={`/patients/${p.id}`}>{p.prenom} {p.nom}</Link>
                </td>
                <td>
                  <span className="chiffres">{dateCourte(new Date(`${p.dateNaissance}T12:00:00Z`))}</span>
                  <span className="attenue"> · {agePatient(p.dateNaissance)} ans</span>
                </td>
                <td className="chiffres">{p.telephone}</td>
                <td className="chiffres">{p.capteurId}</td>
                <td className="actions-ligne">
                  {peutEcrire && edition !== p.id && retrait !== p.id && (
                    <>
                      <button type="button" className="bouton bouton--secondaire" onClick={() => { setEdition(p.id); setAjout(false); setRetrait(null); }}>Modifier</button>
                      <button type="button" className="bouton bouton--secondaire" onClick={() => { setRetrait(p.id); setAjout(false); setEdition(null); }}>Retirer du suivi</button>
                    </>
                  )}
                </td>
              </tr>,
              edition === p.id && (
                <tr key={`${p.id}-edition`} className="ligne-ouverte">
                  <td colSpan={COLONNES}>
                    <EditionPatient id={p.id} onFini={async () => { setEdition(null); await charger(); }} onAnnuler={() => setEdition(null)} />
                  </td>
                </tr>
              ),
              retrait === p.id && (
                <ConfirmationRetrait
                  key={`${p.id}-retrait`}
                  patient={p}
                  onAnnuler={() => setRetrait(null)}
                  onConfirmer={async () => { await retirerPatient(p.id); setRetrait(null); await charger(); }}
                />
              ),
            ])}
          </tbody>
        </table>
      )}

      {pages > 1 && (
        <p className="semaines pagination">
          <span className="attenue">Page {page + 1} sur {pages}</span>
          {page > 0 && <button type="button" className="lien-bouton" onClick={() => setPage(page - 1)}>Page précédente</button>}
          {page < pages - 1 && <button type="button" className="lien-bouton" onClick={() => setPage(page + 1)}>Page suivante</button>}
        </p>
      )}
    </>
  );
}

/** Charge la fiche complète (adresse comprise) avant d'ouvrir le formulaire de modification. */
function EditionPatient({ id, onFini, onAnnuler }) {
  const [patient, setPatient] = useState(null);
  const [erreur, setErreur] = useState(null);
  useEffect(() => { appel(`/patients/${id}`).then(setPatient, setErreur); }, [id]);
  if (erreur) return <MessageErreur erreur={erreur} />;
  if (!patient) return <Chargement />;
  return (
    <FormulairePatient
      patient={patient}
      libelle="Enregistrer"
      onAnnuler={onAnnuler}
      onEnvoyer={async (corps) => { await modifierPatient(id, corps); await onFini(); }}
    />
  );
}
