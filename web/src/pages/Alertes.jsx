import { texteErreur } from '../api.js';
import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { chargerAlertes, chargerDelais } from '../alertes.js';
import { trierAlertes } from '../escalade.js';
import { lireMedecin } from '../session.js';
import Alerte from '../components/Alerte.jsx';
import Chargement from '../components/Chargement.jsx';
import MessageErreur from '../components/MessageErreur.jsx';
import Vide from '../components/Vide.jsx';
import PanneauHistorique from '../components/PanneauHistorique.jsx';

const INTERVALLE_MS = 5000;

/** WEB-04 : deux onglets, « Ouvertes » et « Comptes rendus en attente » (WEB-17). */
export default function Alertes() {
  const [params] = useSearchParams();
  const onglet = params.get('onglet') === 'comptes-rendus' ? 'comptes-rendus' : 'ouvertes';
  const [donnees, setDonnees] = useState(null);
  const [delais, setDelais] = useState([]);
  const [erreur, setErreur] = useState(null);
  const [restees, setRestees] = useState(() => new Set()); // alertes décidées ici : le compte rendu reste sous l'alerte
  const [historiqueDe, setHistoriqueDe] = useState(null); // alerte dont le panneau d'historique est ouvert
  const fermer = useCallback(() => setHistoriqueDe(null), []);
  const enCours = useRef(false);

  const charger = useCallback(async () => {
    if (enCours.current) return;
    enCours.current = true;
    try {
      setDonnees(await chargerAlertes(lireMedecin()));
      setErreur(null);
    } catch (e) {
      setErreur(e);
    } finally {
      enCours.current = false;
    }
  }, []);

  useEffect(() => {
    chargerDelais().then(setDelais);
    charger();
    const minuteur = setInterval(() => {
      if (!document.hidden) charger();
    }, INTERVALLE_MS);
    return () => clearInterval(minuteur);
  }, [charger]);

  if (!donnees) return erreur ? <MessageErreur erreur={erreur} onReessayer={charger} /> : <Chargement />;

  const ouvertes = trierAlertes([...donnees.ouvertes, ...donnees.decidees.filter((a) => restees.has(a.id))]);
  const enAttente = trierAlertes(donnees.decidees);
  const liste = onglet === 'ouvertes' ? ouvertes : enAttente;
  const garde = lireMedecin()?.role === 'GARDE';
  const consultee = liste.find((a) => a.id === historiqueDe); // le panneau se ferme si l'alerte quitte la liste

  return (
    <>
      <h1>{garde ? 'Alertes transmises' : 'Alertes'}</h1>
      <nav className="onglets" aria-label="Alertes">
        <Link to="/alertes" className={onglet === 'ouvertes' ? 'actif' : undefined}>
          Ouvertes <span className="chiffres">{ouvertes.length}</span>
        </Link>
        <Link to="/alertes?onglet=comptes-rendus" className={onglet === 'comptes-rendus' ? 'actif' : undefined}>
          Comptes rendus en attente <span className="chiffres">{enAttente.length}</span>
        </Link>
      </nav>
      {erreur && <MessageErreur erreur={`Actualisation impossible : ${texteErreur(erreur)}`} />}
      {liste.length === 0 ? (
        <Vide>{onglet === 'ouvertes' ? 'Aucune alerte ouverte.' : 'Aucun compte rendu en attente.'}</Vide>
      ) : (
        <div className="alertes-vue">
          <div className="alertes-vue__liste">
            {liste.map((a) => (
              <Alerte
                key={a.id}
                alerte={a}
                delais={delais}
                onChange={charger}
                onDecision={(id) => setRestees((s) => new Set(s).add(id))}
                historiqueOuvert={a.id === historiqueDe}
                onHistorique={() => setHistoriqueDe(a.id === historiqueDe ? null : a.id)}
              />
            ))}
          </div>
          {consultee && <PanneauHistorique key={consultee.id} alerte={consultee} onFermer={fermer} />}
        </div>
      )}
    </>
  );
}
