import { texteErreur } from '../api.js';
import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { lireMedecin } from '../session.js';
import { classeLigne } from '../niveaux.js';
import { agePatient, chargerSuivi, niveauDe, resumeNiveaux } from '../suivi.js';
import Anomalies from '../components/Anomalies.jsx';
import NiveauIndicateur from '../components/NiveauIndicateur.jsx';
import TempsRelatif from '../components/TempsRelatif.jsx';
import Vide from '../components/Vide.jsx';
import Chargement from '../components/Chargement.jsx';
import MessageErreur from '../components/MessageErreur.jsx';

const INTERVALLE_MS = 5000; // WEB-02 : mise à jour en 5 secondes au plus (NFR-01)

function Ligne({ ligne, devenuCritique, onOuvrir }) {
  const { patient, evaluation, alertesOuvertes, capteur } = ligne;
  const niveau = niveauDe(ligne);
  const age = agePatient(patient.dateNaissance);
  const derniere = evaluation?.horodatage ?? capteur?.derniereMesure;

  function touche(e) {
    if (e.key === 'Enter') onOuvrir();
  }

  return (
    <tr
      className={`${niveau ? classeLigne(niveau, devenuCritique) : 'ligne--stable'} ligne--cliquable`}
      onClick={onOuvrir}
      onKeyDown={touche}
      tabIndex={0}
    >
      <td>{niveau ? <NiveauIndicateur niveau={niveau} /> : <span className="attenue">Aucune mesure</span>}</td>
      <td>
        <Link className="nom-patient" to={`/patients/${patient.id}`} onClick={(e) => e.stopPropagation()}>
          {patient.prenom} {patient.nom}
        </Link>
        {age !== null && <span className="attenue"> · {age} ans</span>}
      </td>
      <td className="nombre chiffres">{evaluation?.scoreTotal ?? ''}</td>
      <td>{evaluation?.aggravation ? <span className="tendance">↗ s'aggrave</span> : ''}</td>
      <td className="explication" title={evaluation?.explication}>
        {evaluation?.details?.some((d) => d.points > 0) && <Anomalies details={evaluation.details} />}
        {evaluation?.details && !evaluation.details.some((d) => d.points > 0) && <span className="attenue">Aucune</span>}
        {evaluation && !evaluation.details && evaluation.explication}
      </td>
      <td>{derniere ? <TempsRelatif date={derniere} /> : ''}</td>
      <td>
        {capteur?.silencieux ? (
          <span className="capteur--silencieux">silencieux</span>
        ) : (
          capteur && <span className="attenue">actif</span>
        )}
      </td>
      <td className="nombre chiffres">{alertesOuvertes > 0 ? alertesOuvertes : ''}</td>
    </tr>
  );
}

export default function TableauDeBord() {
  const naviguer = useNavigate();
  const [lignes, setLignes] = useState(null);
  const [majLe, setMajLe] = useState(null);
  const [erreur, setErreur] = useState(null);
  const [devenusCritiques, setDevenusCritiques] = useState(() => new Set());
  const niveaux = useRef(new Map()); // dernier niveau connu par patient
  const enCours = useRef(false);

  const charger = useCallback(async () => {
    if (enCours.current) return;
    enCours.current = true;
    try {
      const nouvelles = await chargerSuivi(lireMedecin()?.id);
      // Un patient qui vient de passer critique (pas au premier chargement) : une seule teinte animée.
      const nouveaux = new Set();
      for (const l of nouvelles) {
        const avant = niveaux.current.get(l.patient.id);
        if (niveauDe(l) === 'CRITIQUE' && avant !== undefined && avant !== 'CRITIQUE') nouveaux.add(l.patient.id);
      }
      niveaux.current = new Map(nouvelles.map((l) => [l.patient.id, niveauDe(l)]));
      setDevenusCritiques(nouveaux);
      setLignes(nouvelles);
      setMajLe(new Date());
      setErreur(null);
    } catch (e) {
      setErreur(e); // les données déjà affichées restent en place
    } finally {
      enCours.current = false;
    }
  }, []);

  useEffect(() => {
    charger();
    const minuteur = setInterval(() => {
      if (!document.hidden) charger();
    }, INTERVALLE_MS);
    return () => clearInterval(minuteur);
  }, [charger]);

  if (!lignes) return erreur ? <MessageErreur erreur={erreur} onReessayer={charger} /> : <Chargement />;

  return (
    <>
      <div className="titre-ligne">
        <h1>Patients suivis</h1>
        <span className="attenue">{resumeNiveaux(lignes)}</span>
        <span className="attenue titre-ligne__maj">
          Mis à jour <TempsRelatif date={majLe} />
        </span>
      </div>
      {erreur && <MessageErreur erreur={`Actualisation impossible : ${texteErreur(erreur)}`} />}
      {lignes.length === 0 ? (
        <Vide>Aucun patient suivi.</Vide>
      ) : (
        <table className="tableau tableau--tableau-de-bord">
          <thead>
            <tr>
              <th>Niveau</th>
              <th>Patient</th>
              <th className="nombre">Score</th>
              <th>Tendance</th>
              <th>Anomalies</th>
              <th>Dernière mesure</th>
              <th>Capteur</th>
              <th className="nombre">Alertes ouvertes</th>
            </tr>
          </thead>
          <tbody>
            {lignes.map((l) => (
              <Ligne
                key={l.patient.id}
                ligne={l}
                devenuCritique={devenusCritiques.has(l.patient.id)}
                onOuvrir={() => naviguer(`/patients/${l.patient.id}`)}
              />
            ))}
          </tbody>
        </table>
      )}
    </>
  );
}
