import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { texteErreur } from '../api.js';
import { chargerBilan, delaiDecision, resumer } from '../bilan.js';
import { DECISIONS } from '../escalade.js';
import { dureeCourte } from '../fichePatient.js';
import { nomPatient } from '../patients.js';
import { lireMedecin } from '../session.js';
import { dateCourte, heureHM } from '../tunis.js';
import Chargement from '../components/Chargement.jsx';
import MessageErreur from '../components/MessageErreur.jsx';
import NiveauIndicateur from '../components/NiveauIndicateur.jsx';
import Vide from '../components/Vide.jsx';

const PERIODES = [{ heures: 12, libelle: '12 h' }, { heures: 24, libelle: '24 h' }, { heures: 168, libelle: '7 jours' }];
const duree = (s) => (s >= 3600 ? `${Math.floor(s / 3600)} h ${Math.floor((s % 3600) / 60)} min` : dureeCourte(s));
const STATUTS = {
  OUVERTE: ['Ouverte', 'critique'], DECIDEE: ['Compte rendu à faire', 'surveiller'], CLOTUREE: ['Clôturée', 'fait'],
};
const LIGNES = { CRITIQUE: 'critique', URGENT: 'urgent', A_SURVEILLER: 'a-surveiller' };

/** Bilan de garde : ce qui s'est passé sur la période, ce qui reste à faire. */
export default function Bilan() {
  const [heures, setHeures] = useState(12);
  const [alertes, setAlertes] = useState(null);
  const [erreur, setErreur] = useState(null);

  useEffect(() => {
    let actif = true;
    setAlertes(null);
    chargerBilan(lireMedecin(), new Date(Date.now() - heures * 3600000))
      .then((l) => { if (actif) { setAlertes(l); setErreur(null); } })
      .catch((e) => { if (actif) setErreur(texteErreur(e)); });
    return () => { actif = false; };
  }, [heures]);

  const r = alertes && resumer(alertes);
  return (
    <>
      <div className="titre-ligne">
        <h1>Bilan de garde</h1>
        <div className="periodes" role="group" aria-label="Période">
          {PERIODES.map((p) => (
            <button
              key={p.heures} type="button" aria-pressed={p.heures === heures}
              className={p.heures === heures ? 'lien-bouton periodes--choisie' : 'lien-bouton'} onClick={() => setHeures(p.heures)}
            >
              {p.libelle}
            </button>
          ))}
          <button type="button" className="lien-bouton" onClick={() => window.print()}>Imprimer</button>
        </div>
      </div>
      {erreur && <MessageErreur erreur={erreur} />}
      {!alertes && !erreur && <Chargement />}
      {r && (
        <>
          <dl className="bilan">
            {[
              ['Alertes', r.total], ['Critiques', r.critiques, 'critique'], ['Transmises à la garde', r.transmises, 'urgent'],
              ['Encore ouvertes', r.ouvertes, 'critique'], ['Comptes rendus à faire', r.comptesRendus, 'surveiller'],
              ['Clôturées', r.cloturees, 'fait'],
              ['Délai médian de décision', r.delaiMedian === null ? '–' : duree(r.delaiMedian)],
            ].map(([libelle, valeur, ton]) => (
              <div key={libelle} className={ton && valeur > 0 ? `bilan__chiffre bilan__chiffre--${ton}` : 'bilan__chiffre'}>
                <dt className="libelle">{libelle}</dt>
                <dd className="chiffres">{valeur}</dd>
              </div>
            ))}
          </dl>
          {r.ouvertes + r.comptesRendus > 0 && <p><Link to="/alertes">Traiter ce qui reste</Link></p>}
          {alertes.length === 0 ? (
            <Vide>Aucune alerte sur la période.</Vide>
          ) : (
            <table className="tableau tableau--bilan">
              <thead>
                <tr><th>Créée</th><th>Niveau</th><th>Patient</th><th>Suite</th><th>Délai de décision</th><th>Statut</th></tr>
              </thead>
              <tbody>
                {alertes.map((a) => (
                  <tr key={a.id} className={`ligne--${LIGNES[a.niveau] ?? 'stable'}`}>
                    <td className="chiffres">{dateCourte(new Date(a.creeLe))} {heureHM(new Date(a.creeLe))}</td>
                    <td><NiveauIndicateur niveau={a.niveau} /></td>
                    <td><Link to={`/patients/${a.patientId}`}>{nomPatient(a.patient)}</Link></td>
                    <td>{DECISIONS[a.decision] ?? <span className="attenue">Aucune</span>}</td>
                    <td className="chiffres">{delaiDecision(a) === null ? '–' : duree(delaiDecision(a))}</td>
                    <td><span className={`bilan__statut bilan__statut--${STATUTS[a.statut]?.[1]}`}>{STATUTS[a.statut]?.[0] ?? a.statut}</span></td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </>
      )}
    </>
  );
}
