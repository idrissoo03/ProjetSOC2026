import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { appel, erreurGraphql } from '../api.js';
import { identitePatient, nomPatient } from '../patients.js';

const INTERVALLE_MS = 5000; // NFR-01
const CLE_SON = 'son-alertes';

async function lireAlertes(medecin) {
  const filtre = medecin.role === 'GARDE' ? '' : `medecinId: "${medecin.id}", `;
  const champs = 'id patientId niveau';
  const rep = await appel('/graphql', {
    method: 'POST',
    corps: { query: `{ signalOuvertes: alertes(${filtre}statut: OUVERTE) { ${champs} } signalDecidees: alertes(${filtre}statut: DECIDEE) { id } }` },
  });
  if (rep?.errors?.length) throw erreurGraphql(rep.errors);
  return { ouvertes: rep.data.signalOuvertes, comptesRendus: rep.data.signalDecidees.length };
}

/** Deux notes brèves, sans fichier audio. Muet si le navigateur n'a pas l'API ou la refuse. */
function biper() {
  try {
    const Contexte = window.AudioContext ?? window.webkitAudioContext;
    const audio = new Contexte();
    [0, 0.25].forEach((debut) => {
      const note = audio.createOscillator();
      const volume = audio.createGain();
      note.frequency.value = 880;
      volume.gain.value = 0.15;
      note.connect(volume).connect(audio.destination);
      note.start(audio.currentTime + debut);
      note.stop(audio.currentTime + debut + 0.15);
    });
    setTimeout(() => audio.close(), 800);
  } catch {
    // sans son, le bandeau et le compteur restent
  }
}

/**
 * WEB-03, WEB-17 : compteurs visibles sur toutes les pages et signal à l'arrivée d'une alerte critique. La lecture
 * continue quand l'onglet est caché : le titre de l'onglet et le son préviennent.
 */
export function useSignalAlertes(medecin) {
  const [etat, setEtat] = useState({ ouvertes: 0, comptesRendus: 0 });
  const [nouvelle, setNouvelle] = useState(null);
  const [son, setSon] = useState(() => localStorage.getItem(CLE_SON) === 'oui');
  const connues = useRef(null); // identifiants déjà vus ; null au premier chargement
  const avecSon = useRef(son);
  avecSon.current = son;

  useEffect(() => {
    if (!medecin?.id) return undefined;
    let actif = true;
    const lire = async () => {
      try {
        const { ouvertes, comptesRendus } = await lireAlertes(medecin);
        if (!actif) return;
        setEtat({ ouvertes: ouvertes.length, comptesRendus });
        const arrivee = connues.current && ouvertes.find((a) => a.niveau === 'CRITIQUE' && !connues.current.has(a.id));
        connues.current = new Set(ouvertes.map((a) => a.id));
        if (arrivee) {
          const patient = await identitePatient(arrivee.patientId).catch(() => null);
          if (!actif) return;
          setNouvelle({ ...arrivee, patient });
          if (avecSon.current) biper();
        }
      } catch {
        // la page Alertes affiche les erreurs ; ici on garde les derniers compteurs
      }
    };
    lire();
    const minuteur = setInterval(lire, INTERVALLE_MS);
    return () => { actif = false; clearInterval(minuteur); };
  }, [medecin?.id, medecin?.role]);

  useEffect(() => {
    document.title = etat.ouvertes ? `(${etat.ouvertes}) Hôpital connecté` : 'Hôpital connecté';
  }, [etat.ouvertes]);

  const basculerSon = () => {
    const actif = !son;
    localStorage.setItem(CLE_SON, actif ? 'oui' : 'non');
    setSon(actif);
    if (actif) biper(); // un clic autorise le son dans le navigateur, et fait entendre ce qu'il donnera
  };

  return { ...etat, nouvelle, fermer: () => setNouvelle(null), son, basculerSon };
}

export function Bandeau({ nouvelle, fermer }) {
  if (!nouvelle) return null;
  return (
    <div className="signal" role="alert">
      <strong>Nouvelle alerte critique : {nomPatient(nouvelle.patient)}</strong>
      <Link to="/alertes" onClick={fermer}>Voir l'alerte</Link>
      <button type="button" className="lien-bouton" onClick={fermer}>Fermer</button>
    </div>
  );
}
