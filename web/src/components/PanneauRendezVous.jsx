import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { FORMES, niveauActuel, STATUTS } from '../rendezvous.js';
import { nomPatient } from '../patients.js';
import { heureHM, jourEtMois, nomDuJour, partiesTunis } from '../tunis.js';
import ModifierRendezVous from './ModifierRendezVous.jsx';
import NiveauIndicateur from './NiveauIndicateur.jsx';

/**
 * Détail d'un rendez-vous, à droite de l'agenda (WEB-07). Le motif est celui enregistré avec le rendez-vous :
 * à l'acceptation, c'est celui de la recommandation (ORC-04). Un rendez-vous à venir peut être déplacé ou annulé.
 */
export default function PanneauRendezVous({ rdv, onFermer, onModifie }) {
  const [niveau, setNiveau] = useState(undefined); // undefined : en cours ; null : aucune mesure ou indisponible
  const debut = new Date(rdv.debut);
  const jour = partiesTunis(debut);

  useEffect(() => {
    let actif = true;
    setNiveau(undefined);
    niveauActuel(rdv.patientId).catch(() => null).then((n) => { if (actif) setNiveau(n); });
    return () => { actif = false; };
  }, [rdv.patientId]);

  useEffect(() => {
    const touche = (e) => { if (e.key === 'Escape') onFermer(); };
    document.addEventListener('keydown', touche);
    return () => document.removeEventListener('keydown', touche);
  }, [onFermer]);

  return (
    <aside className="panneau" aria-label="Détail du rendez-vous">
      <button type="button" className="lien-bouton panneau__fermer" onClick={onFermer}>Fermer</button>
      <h2>
        {rdv.patient ? <Link to={`/patients/${rdv.patientId}`}>{nomPatient(rdv.patient)}</Link> : nomPatient(rdv.patient)}
      </h2>
      {rdv.patient?.telephone && (
        <a className="chiffres panneau__telephone" href={`tel:${rdv.patient.telephone}`}>{rdv.patient.telephone}</a>
      )}
      <dl>
        <dt className="libelle">Niveau actuel</dt>
        <dd>{niveau ? <NiveauIndicateur niveau={niveau} /> : <span className="attenue">{niveau === null ? 'Non disponible' : '…'}</span>}</dd>
        <dt className="libelle">Date et heure</dt>
        <dd>
          {nomDuJour(jour)} {jourEtMois(jour)}, <span className="chiffres">{heureHM(debut)}</span> à{' '}
          <span className="chiffres">{heureHM(new Date(rdv.fin))}</span>
        </dd>
        <dt className="libelle">Forme</dt>
        <dd>{FORMES[rdv.forme] ?? rdv.forme}</dd>
        <dt className="libelle">Motif</dt>
        <dd>{rdv.motif}</dd>
        <dt className="libelle">Statut</dt>
        <dd>{STATUTS[rdv.statut] ?? rdv.statut}</dd>
      </dl>
      {rdv.statut === 'PLANIFIE' && debut > new Date() && <ModifierRendezVous key={`${rdv.id}-${rdv.debut}`} rdv={rdv} onFait={onModifie} />}
    </aside>
  );
}
