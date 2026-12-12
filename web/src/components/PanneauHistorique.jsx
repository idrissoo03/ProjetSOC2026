import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { texteErreur } from '../api.js';
import { chargerAlertesPatient } from '../fichePatient.js';
import { nomPatient } from '../patients.js';
import { lireMedecin } from '../session.js';
import HistoriqueAlertes from './HistoriqueAlertes.jsx';

/** WEB-04, WEB-05 : à droite de la page Alertes, les autres alertes du patient de l'alerte consultée. */
export default function PanneauHistorique({ alerte, onFermer }) {
  const [alertes, setAlertes] = useState(null);
  const [erreur, setErreur] = useState(null);

  const charger = useCallback(async () => {
    try {
      const liste = await chargerAlertesPatient(alerte.patientId, lireMedecin());
      setAlertes(liste.filter((a) => a.id !== alerte.id)); // celle-ci est déjà à l'écran
      setErreur(null);
    } catch (e) {
      setErreur(texteErreur(e));
    }
  }, [alerte.patientId, alerte.id]);

  useEffect(() => { charger(); }, [charger]);

  useEffect(() => {
    const touche = (e) => { if (e.key === 'Escape') onFermer(); };
    document.addEventListener('keydown', touche);
    return () => document.removeEventListener('keydown', touche);
  }, [onFermer]);

  return (
    <aside className="panneau panneau--historique" aria-label="Historique des alertes">
      <button type="button" className="lien-bouton panneau__fermer" onClick={onFermer}>Fermer</button>
      <h2><Link to={`/patients/${alerte.patientId}`}>{nomPatient(alerte.patient)}</Link></h2>
      <p className="libelle attenue">Alertes précédentes</p>
      {erreur && <p className="erreur-ligne" role="alert">{erreur}</p>}
      {!alertes && !erreur && <p className="attenue">Chargement…</p>}
      {alertes && <HistoriqueAlertes alertes={alertes} />}
    </aside>
  );
}
