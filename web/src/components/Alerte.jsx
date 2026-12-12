import { Link } from 'react-router-dom';
import { useState } from 'react';
import { appeler, decider } from '../alertes.js';
import { DECISIONS, pauseEnCours } from '../escalade.js';
import { heureComplete, heureCourte } from '../temps.js';
import { useMaintenant } from '../useMaintenant.js';
import { suffixe } from '../niveaux.js';
import Anomalies from './Anomalies.jsx';
import NiveauIndicateur from './NiveauIndicateur.jsx';
import TempsRelatif from './TempsRelatif.jsx';
import PisteEscalade from './PisteEscalade.jsx';
import Journal from './Journal.jsx';
import CompteRenduForm from './CompteRenduForm.jsx';
import ReservationAlerte from './ReservationAlerte.jsx';
import MessageErreur from './MessageErreur.jsx';

/**
 * Une alerte : une section entre deux filets, pas une carte. Barre de niveau à gauche, identité du patient,
 * niveaux à la création et actuel, piste d'escalade, journal, actions (WEB-04, WEB-10 à WEB-16).
 */
export default function Alerte({ alerte, delais, onChange, onDecision, onHistorique, historiqueOuvert = false }) {
  const { patient } = alerte;
  const [occupe, setOccupe] = useState(false);
  const [erreur, setErreur] = useState(null);
  const [reservation, setReservation] = useState(false); // panneau ouvert : rien n'est encore réservé ni décidé
  const decidee = alerte.statut === 'DECIDEE';
  const critique = alerte.niveau === 'CRITIQUE';
  const ambulance = alerte.journal.find((n) => n.type === 'AMBULANCE' && n.statut !== 'ECHEC');
  const nonTraitee = alerte.statut === 'OUVERTE' && alerte.palier >= 1; // WEB-10
  const pause = pauseEnCours(alerte, useMaintenant()); // appel en cours : le bouton reste visible mais désactivé

  async function agir(action) {
    setOccupe(true);
    setErreur(null);
    try {
      await action();
      await onChange();
    } catch (e) {
      setErreur(e);
    } finally {
      setOccupe(false);
    }
  }

  async function appel() {
    await agir(async () => {
      await appeler(alerte.id);
      if (patient?.telephone) window.location.href = `tel:${patient.telephone}`;
    });
  }

  async function decision(valeur) {
    await agir(async () => {
      await decider(alerte.id, valeur);
      onDecision(alerte.id);
    });
  }

  return (
    <section className={`alerte alerte--${suffixe(alerte.niveau)}${critique ? ' alerte--critique' : ''}`}>
      <header className="alerte__tete">
        <h2 className="alerte__patient">
          {patient ? <Link className="nom-patient" to={`/patients/${alerte.patientId}`}>{patient.prenom} {patient.nom}</Link> : 'Patient inconnu'}
        </h2>
        {patient?.telephone && <span className="chiffres">{patient.telephone}</span>}
        <button type="button" className="lien-bouton" aria-expanded={historiqueOuvert} onClick={onHistorique}>
          Historique
        </button>
        <span className="attenue alerte__cree">
          Créée <TempsRelatif date={alerte.creeLe} />
        </span>
      </header>

      <p className="alerte__niveaux">
        <span className="libelle">À la création</span> <NiveauIndicateur niveau={alerte.niveau} />
        <span className="libelle alerte__espace">Actuellement</span> <NiveauIndicateur niveau={alerte.niveauActuel} />
        {alerte.etatAmeliore && <span className="attenue"> État amélioré</span>}
        {nonTraitee && <strong className="alerte__non-traitee">Non traitée</strong>}
      </p>
      {alerte.referent && (
        <p className="attenue">Médecin référent : Dr {alerte.referent.prenom} {alerte.referent.nom}</p>
      )}
      {alerte.actuel && (
        <p className="alerte__actuel">
          <span className="libelle">Maintenant</span> <Anomalies details={alerte.actuel.details} toutes />
          <span className="attenue">à <span className="chiffres">{heureComplete(alerte.actuel.horodatage)}</span></span>
        </p>
      )}

      {critique && <PisteEscalade alerte={alerte} delais={delais} />}
      <Journal notifications={alerte.journal} />

      {decidee ? (
        <>
          <p>
            <span className="libelle">Décision</span>{' '}
            {alerte.decision === 'RENDEZ_VOUS_PLANIFIE' && alerte.commentaire
              ? alerte.commentaire
              : DECISIONS[alerte.decision] ?? alerte.decision}
            {alerte.decisionLe && <span className="attenue"> à <span className="chiffres">{heureComplete(alerte.decisionLe)}</span></span>}
          </p>
          <CompteRenduForm alerteId={alerte.id} patientId={alerte.patientId} onCloture={onChange} />
        </>
      ) : (
        <>
        {ambulance && (
          <p className="alerte__ambulance">
            Ambulance déjà envoyée à <span className="chiffres">{heureComplete(ambulance.envoyeLe)}</span>. La confirmer n'en
            envoie pas une seconde.
          </p>
        )}
        <div className="actions">
          <button type="button" className="bouton" disabled={occupe || Boolean(pause)} onClick={appel}>
            Appeler
          </button>
          {pause && (
            <span className="attenue">
              Appel en cours, escalade suspendue jusqu'à <span className="chiffres">{heureCourte(pause)}</span>
            </span>
          )}
          <button type="button" className="bouton" disabled={occupe} onClick={() => decision('AMBULANCE_DEMANDEE')}>
            {ambulance ? "Confirmer l'ambulance" : 'Ambulance'}
          </button>
          <button type="button" className="bouton" disabled={occupe} aria-expanded={reservation} onClick={() => setReservation(true)}>
            Rendez-vous
          </button>
          <button type="button" className="bouton" disabled={occupe} onClick={() => decision('FAUSSE_ALERTE')}>
            Fausse alerte
          </button>
        </div>
        {reservation && (
          <ReservationAlerte
            alerte={alerte}
            onAnnuler={() => setReservation(false)}
            onPlanifie={async () => {
              setReservation(false);
              onDecision(alerte.id);
              await onChange();
            }}
          />
        )}
        </>
      )}
      <MessageErreur erreur={erreur} />
    </section>
  );
}
