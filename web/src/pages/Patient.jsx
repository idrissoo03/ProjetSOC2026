import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { appel, texteErreur } from '../api.js';
import {
  chargerCapteur, chargerHistoriqueFiche, chargerMesures, chargerRendezVousPatient, chargerSuiviPatient, dureeCourte,
} from '../fichePatient.js';
import { FORMES } from '../rendezvous.js';
import { lireMedecin } from '../session.js';
import { agePatient } from '../suivi.js';
import { dateCourte, heureHM } from '../tunis.js';
import { useMaintenant } from '../useMaintenant.js';
import { CONSTANTES, niveauDesPoints, serie } from '../vitales.js';
import Chargement from '../components/Chargement.jsx';
import FicheMedicale from '../components/FicheMedicale.jsx';
import CourbeDetaillee from '../components/CourbeDetaillee.jsx';
import HistoriqueAlertes from '../components/HistoriqueAlertes.jsx';
import NouveauRendezVous from '../components/NouveauRendezVous.jsx';
import MessageErreur from '../components/MessageErreur.jsx';
import NiveauIndicateur from '../components/NiveauIndicateur.jsx';
import Sparkline from '../components/Sparkline.jsx';
import TempsRelatif from '../components/TempsRelatif.jsx';
import ValeurVitale from '../components/ValeurVitale.jsx';

const INTERVALLE_MS = 5000; // les valeurs se mettent à jour toutes les 5 s (WEB-05, NFR-01)
const FENETRE_MINUTES = 30;

const COULEURS = {
  CRITIQUE: 'var(--hors-norme-critique)',
  URGENT: 'var(--hors-norme-urgent)',
  A_SURVEILLER: 'var(--hors-norme-surveiller)',
};

function EtatCapteur({ capteur }) {
  const maintenant = useMaintenant();
  if (!capteur) return null;
  if (!capteur.silencieux) return <p className="attenue capteur-etat">Capteur actif</p>;
  const depuis = capteur.derniereMesure ? ` depuis ${dureeCourte((maintenant - new Date(capteur.derniereMesure).getTime()) / 1000)}` : '';
  return <p className="capteur--silencieux capteur-etat">Capteur silencieux{depuis}</p>;
}

/** WEB-05 : fiche d'un patient. */
export default function Patient() {
  const { id } = useParams();
  const medecin = lireMedecin();
  const garde = medecin?.role === 'GARDE'; // GAT-07 : fiche et alertes, pas les courbes
  const [patient, setPatient] = useState(null);
  const [historique, setHistorique] = useState([]);
  const [rdvs, setRdvs] = useState([]);
  const [direct, setDirect] = useState(null); // suivi, alertes, mesures, capteur, fenêtre
  const [erreur, setErreur] = useState(null);
  const [choix, setChoix] = useState(null);
  const enCours = useRef(false);

  const chargerFiche = useCallback(async () => {
    try {
      const [p, h, r] = await Promise.all([
        appel(`/patients/${id}`),
        chargerHistoriqueFiche(id).catch(() => []),
        chargerRendezVousPatient(id).catch(() => []),
      ]);
      setPatient(p);
      setHistorique(h);
      setRdvs(r);
      setErreur(null);
    } catch (e) {
      setErreur(e);
    }
  }, [id]);

  const chargerDirect = useCallback(async () => {
    if (enCours.current) return;
    enCours.current = true;
    try {
      const fin = Date.now();
      const [suivi, mesures, capteur] = await Promise.all([
        chargerSuiviPatient(id, medecin),
        garde ? [] : chargerMesures(id, fin, FENETRE_MINUTES).catch(() => []),
        garde ? null : chargerCapteur(id).catch(() => null),
      ]);
      setDirect({ ...suivi, mesures, capteur, debut: fin - FENETRE_MINUTES * 60000, fin });
    } catch (e) {
      setErreur(e);
    } finally {
      enCours.current = false;
    }
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);

  useEffect(() => {
    setPatient(null);
    setDirect(null);
    chargerFiche();
    chargerDirect();
    const minuteur = setInterval(() => { if (!document.hidden) chargerDirect(); }, INTERVALLE_MS);
    return () => clearInterval(minuteur);
  }, [id, chargerFiche, chargerDirect]);

  if (!patient) return erreur ? <MessageErreur erreur={erreur} onReessayer={chargerFiche} /> : <Chargement />;

  const evaluation = direct?.suivi?.derniereEvaluation ?? null;
  const points = new Map((evaluation?.details ?? []).map((d) => [d.constante, d]));
  const mesures = direct?.mesures ?? [];
  const derniere = mesures[mesures.length - 1];
  const horsNorme = (cle) => niveauDesPoints(points.get(cle)?.points ?? 0);
  const selection = choix ?? CONSTANTES.find((c) => horsNorme(c.cle))?.cle ?? CONSTANTES[0].cle;
  const constante = CONSTANTES.find((c) => c.cle === selection);
  const age = agePatient(patient.dateNaissance);
  const peutModifier = medecin?.role !== 'GARDE' && patient.medecinId === medecin?.id && patient.actif;
  const alertes = direct?.alertes ?? [];

  return (
    <>
      <p className="impression-seule">Dossier imprimé le {dateCourte(new Date())} à {heureHM(new Date())}. Données fictives.</p>
      {erreur && <MessageErreur erreur={`Actualisation impossible : ${texteErreur(erreur)}`} />}

      <header className="patient-tete">
        <div className="titre-ligne">
          <h1>{patient.prenom} {patient.nom}</h1>
          {age !== null && <span className="attenue">{age} ans</span>}
          {evaluation && <NiveauIndicateur niveau={evaluation.niveau} />}
          {!patient.actif && <span className="attenue">Retiré du suivi</span>}
        </div>
        <button type="button" className="lien-bouton patient-tete__imprimer" onClick={() => window.print()}>Imprimer le dossier</button>
        <a className="telephone chiffres" href={`tel:${patient.telephone}`}>{patient.telephone}</a>
        <p className="attenue patient-tete__adresse">
          {patient.adresse} · capteur <span className="chiffres">{patient.capteurId}</span>
        </p>
        {evaluation ? (
          <p className="patient-tete__explication">
            {evaluation.explication}
          </p>
        ) : (
          direct && <p className="attenue">Aucune mesure reçue pour ce patient.</p>
        )}
      </header>

      <section className="moniteur" aria-label="Constantes vitales">
        <div className="moniteur__cellules">
          {CONSTANTES.map((c) => {
            const niveau = horsNorme(c.cle);
            const valeur = derniere ? derniere[c.cle] : points.get(c.cle)?.valeur;
            return (
              <button
                key={c.cle}
                type="button"
                className={c.cle === selection && !garde ? 'moniteur__cellule moniteur__cellule--choisie' : 'moniteur__cellule'}
                aria-pressed={c.cle === selection}
                disabled={garde}
                onClick={() => setChoix(c.cle)}
              >
                <span className="libelle">{c.libelle}</span>
                <ValeurVitale grande valeur={valeur} unite={c.unite} horsNorme={niveau} libelle={c.libelle} />
                {direct && !garde && (
                  <Sparkline
                    points={serie(mesures, c.cle)} debut={direct.debut} fin={direct.fin}
                    couleur={niveau ? COULEURS[niveau] : undefined}
                  />
                )}
              </button>
            );
          })}
        </div>
        {garde ? <p className="attenue capteur-etat">Courbes et état du capteur réservés au médecin référent.</p> : <EtatCapteur capteur={direct?.capteur} />}
      </section>

      {direct && mesures.length > 1 && (
        <CourbeDetaillee
          patientId={id} constante={constante} mesures={mesures} debut={direct.debut} fin={direct.fin} alertes={alertes}
          couleur={horsNorme(constante.cle) ? COULEURS[horsNorme(constante.cle)] : undefined}
        />
      )}

      <div className="deux-colonnes">
        <FicheMedicale patient={patient} historique={historique} peutModifier={peutModifier} onChange={chargerFiche} />

        <div>
          <section className="bloc">
            <h2>Alertes</h2>
            <HistoriqueAlertes key={id} alertes={alertes} />
            <p><Link to="/alertes">Toutes les alertes</Link></p>
          </section>

          <section className="bloc">
            <h2>Rendez-vous à venir</h2>
            {peutModifier && <NouveauRendezVous patientId={id} onFait={chargerFiche} />}
            {rdvs.length === 0 ? (
              <p className="attenue">Aucun rendez-vous à venir.</p>
            ) : (
              <ul className="liste-lignes">
                {rdvs.map((r) => (
                  <li key={r.id}>
                    <span className="chiffres">{dateCourte(new Date(r.debut))} {heureHM(new Date(r.debut))}</span>
                    <span>{FORMES[r.forme] ?? r.forme}<span className="attenue"> · {r.motif}</span></span>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>
      </div>
    </>
  );
}
