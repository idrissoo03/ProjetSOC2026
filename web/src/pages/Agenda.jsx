import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  accepterRecommandation, chargerAgenda, chargerRecommandations, FORMES, refuserRecommandation, signalerAPlanifier,
} from '../rendezvous.js';
import { texteErreur } from '../api.js';
import { lireMedecin } from '../session.js';
import { nomCourt, nomPatient } from '../patients.js';
import {
  ajouterJours, champsDateHeure, cleJour, heureHM, instantDesChamps, instantTunis, jourEtMois, joursDeLaSemaine, lireCle, lundiAffiche, minutesDuJour,
  nomDuJour, partiesTunis,
} from '../tunis.js';
import Chargement from '../components/Chargement.jsx';
import MessageErreur from '../components/MessageErreur.jsx';
import Vide from '../components/Vide.jsx';
import PanneauRendezVous from '../components/PanneauRendezVous.jsx';
import APlanifier, { quandCourt, unePersonneParEntree } from '../components/APlanifier.jsx';
import { creneauValide } from '../components/ReservationAlerte.jsx';

// Heures de l'agenda du service Rendez-vous : 08:00 à 17:00, créneaux de 20 minutes, les deux derniers
// (16:20 et 16:40) réservés aux urgences (RDV-08, rdv.ouverture / rdv.fermeture / rdv.debut-urgences).
const OUVERTURE = 8 * 60;
const FERMETURE = 17 * 60;
const DEBUT_URGENCES = 16 * 60 + 20;
const PX_PAR_MINUTE = 1; // 60 px par heure : un créneau de 20 minutes tient une ligne de texte
const HEURES = Array.from({ length: (FERMETURE - OUVERTURE) / 60 + 1 }, (_, i) => OUVERTURE / 60 + i);
const hauteur = (minutes) => minutes * PX_PAR_MINUTE;
const DUREE = 20;
const DEBUTS = Array.from({ length: (FERMETURE - OUVERTURE) / DUREE }, (_, i) => OUVERTURE + i * DUREE);

const chevauche = (rdvs, debut) =>
  rdvs.some((r) => new Date(r.debut).getTime() < debut.getTime() + DUREE * 60000 && new Date(r.fin) > debut);

function lundiDe(cle, maintenant) {
  if (!cle || !/^\d{4}-\d{2}-\d{2}$/.test(cle)) return lundiAffiche(maintenant);
  const jour = lireCle(cle);
  return ajouterJours(jour, 1 - partiesTunis(instantTunis(jour, 12)).jourSemaine); // ramené au lundi
}

function Bloc({ rdv, passe, choisi, onChoisir }) {
  const debut = new Date(rdv.debut);
  const fin = new Date(rdv.fin);
  const nom = nomPatient(rdv.patient);
  const forme = FORMES[rdv.forme] ?? rdv.forme;
  return (
    <button
      type="button"
      className={`rdv${passe ? ' rdv--passe' : ''}${choisi ? ' rdv--choisi' : ''}`}
      aria-pressed={choisi}
      onClick={onChoisir}
      style={{ top: hauteur(minutesDuJour(debut) - OUVERTURE), height: hauteur(minutesDuJour(fin) - minutesDuJour(debut)) - 1 }}
      title={`${heureHM(debut)} à ${heureHM(fin)} · ${nom} · ${forme} · ${rdv.motif}`}
    >
      <span className="chiffres">{heureHM(debut)}</span> {nomCourt(rdv.patient)} <span className="attenue">· {forme}</span>
    </button>
  );
}

/**
 * WEB-07 : la semaine du lundi au vendredi ; un clic sur un rendez-vous ouvre son détail à droite. La colonne
 * « À planifier » (WEB-06) montre le créneau proposé en pointillés dans la semaine ; un clic sur ce bloc réserve.
 */
export default function Agenda() {
  const [params, setParams] = useSearchParams();
  const maintenant = new Date();
  const lundi = lundiDe(params.get('semaine'), maintenant);
  const cleLundi = cleJour(lundi);
  const [rdvs, setRdvs] = useState(null);
  const [erreur, setErreur] = useState(null);
  const [choisi, setChoisi] = useState(null);
  const [entrees, setEntrees] = useState(null);
  const [choix, setChoix] = useState(null); // recommandation ouverte : { id, date, heure, forme }
  const [envoi, setEnvoi] = useState(false);
  const [refusEnvoi, setRefusEnvoi] = useState(null); // message du dernier refus du service
  const [erreurListe, setErreurListe] = useState(null);
  const [confirmation, setConfirmation] = useState(null);
  const fermer = useCallback(() => setChoisi(null), []);
  const courante = useRef(cleLundi);
  courante.current = cleLundi;

  const charger = useCallback(async () => {
    const pour = cleLundi;
    try {
      const liste = await chargerAgenda(instantTunis(lundi), instantTunis(ajouterJours(lundi, 5)));
      if (courante.current === pour) { setRdvs(liste); setErreur(null); }
    } catch (e) {
      if (courante.current === pour) setErreur(e);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [cleLundi]);

  useEffect(() => {
    setRdvs(null);
    setChoisi(null);
    charger();
    const minuteur = setInterval(() => { if (!document.hidden) charger(); }, 30000);
    return () => clearInterval(minuteur);
  }, [charger]);

  const chargerEntrees = useCallback(async () => {
    try {
      setEntrees(unePersonneParEntree(await chargerRecommandations(lireMedecin()?.id)));
      setErreurListe(null);
    } catch (e) {
      setErreurListe(e);
    }
  }, []);

  useEffect(() => {
    chargerEntrees();
    const minuteur = setInterval(() => { if (!document.hidden) chargerEntrees(); }, 5000);
    return () => clearInterval(minuteur);
  }, [chargerEntrees]);

  const reco = entrees?.find((r) => r.id === choix?.id);
  const debutChoisi = reco ? instantDesChamps(choix.date, choix.heure) : null;
  const pris = Boolean(debutChoisi && rdvs && chevauche(rdvs, debutChoisi));
  const confirmable = Boolean(debutChoisi && creneauValide(debutChoisi) && debutChoisi > maintenant && !pris);

  /** Applique le créneau saisi ou cliqué et affiche sa semaine. */
  function choisirCreneau(nouveau) {
    setRefusEnvoi(null);
    setChoix(nouveau);
    const debut = instantDesChamps(nouveau.date, nouveau.heure);
    if (debut && debut > maintenant) {
      const semaine = cleJour(lundiDe(nouveau.date, maintenant));
      if (semaine !== cleLundi) setParams({ semaine });
    }
  }

  function ouvrir(r) {
    setConfirmation(null);
    setChoisi(null);
    if (r.id === choix?.id) { setChoix(null); return; }
    const propose = r.creneauProposeDebut ? new Date(r.creneauProposeDebut) : null;
    const champs = propose && propose > maintenant ? champsDateHeure(propose) : { date: '', heure: '' };
    choisirCreneau({ id: r.id, forme: r.forme, ...champs });
  }

  async function agirSur(action, message) {
    setEnvoi(true);
    setRefusEnvoi(null);
    try {
      await action();
      setChoix(null);
      setConfirmation(message);
      await Promise.all([charger(), chargerEntrees()]);
      signalerAPlanifier();
    } catch (e) {
      setRefusEnvoi(texteErreur(e)); // par exemple CRENEAU_OCCUPE : l'entrée reste ouverte
      charger();
    } finally {
      setEnvoi(false);
    }
  }

  const confirmer = () => confirmable && agirSur(
    () => accepterRecommandation(reco.id, { debut: debutChoisi, forme: choix.forme }),
    `Rendez-vous créé le ${quandCourt(debutChoisi)} pour ${nomPatient(reco.patient)}.`,
  );
  const refuser = () => agirSur(() => refuserRecommandation(reco.id), `Recommandation refusée pour ${nomPatient(reco.patient)}.`);

  /** Après un déplacement ou une annulation : ferme le détail et montre la semaine d'arrivée. */
  async function modifie(rdv, message) {
    setChoisi(null);
    setConfirmation(message);
    const semaine = cleJour(lundiDe(cleJour(partiesTunis(new Date(rdv.debut))), maintenant));
    if (rdv.statut !== 'ANNULE' && semaine !== cleLundi) setParams({ semaine });
    else await charger();
  }

  const jours = joursDeLaSemaine(lundi);
  const rdvChoisi = rdvs?.find((r) => r.id === choisi);
  const aujourdhui = cleJour(partiesTunis(maintenant));
  const semaineCourante = cleLundi === cleJour(lundiAffiche(maintenant));
  const lien = (jour) => `/agenda?semaine=${cleJour(jour)}`;

  return (
    <>
      <div className="titre-ligne">
        <h1>Agenda</h1>
        <span className="attenue">
          du {jourEtMois(jours[0])} au {jourEtMois(jours[4])} {partiesTunis(instantTunis(jours[4], 12)).annee}
        </span>
        <nav className="semaines" aria-label="Semaine">
          <Link to={lien(ajouterJours(lundi, -7))}>Semaine précédente</Link>
          {!semaineCourante && <Link to="/agenda">Cette semaine</Link>}
          <Link to={lien(ajouterJours(lundi, 7))}>Semaine suivante</Link>
        </nav>
      </div>
      {confirmation && <p className="attenue" role="status">{confirmation}</p>}
      {erreur && <MessageErreur erreur={erreur} onReessayer={charger} />}
      {erreurListe && <MessageErreur erreur={erreurListe} onReessayer={chargerEntrees} />}
      {/* La colonne reste en place pendant le chargement d'une autre semaine : la saisie n'est pas interrompue. */}
      <div className="agenda-vue">
        <APlanifier
          entrees={entrees} ouverte={choix?.id} onOuvrir={ouvrir} choix={choix} pris={pris} envoi={envoi} erreur={refusEnvoi}
          onChoix={choisirCreneau} onConfirmer={confirmer} onRefuser={refuser} onFermer={() => setChoix(null)}
        />
        {!rdvs && <div className="agenda">{!erreur && <Chargement />}</div>}
        {rdvs && (
          <div className="agenda">
            <div className="agenda__entete">
              <span />
              {jours.map((j) => (
                <div key={cleJour(j)} className={cleJour(j) === aujourdhui ? 'agenda__jour agenda__jour--aujourdhui' : 'agenda__jour'}>
                  {nomDuJour(j)} <span className="chiffres">{j.jour}</span>
                </div>
              ))}
            </div>
            <div className="agenda__corps" style={{ height: hauteur(FERMETURE - OUVERTURE) }}>
              {HEURES.map((h) => (
                <div key={h} className="agenda__trait" style={{ top: hauteur(h * 60 - OUVERTURE) }}>
                  <span className="chiffres agenda__heure">{String(h).padStart(2, '0')}:00</span>
                </div>
              ))}
              {jours.map((j, i) => {
                const duJour = rdvs.filter((r) => cleJour(partiesTunis(new Date(r.debut))) === cleJour(j));
                // Le libellé disparaît dès qu'un rendez-vous occupe la zone : jamais l'un sur l'autre.
                const zonePrise = duJour.some((r) => minutesDuJour(new Date(r.fin)) > DEBUT_URGENCES);
                return (
                  <div key={cleJour(j)} className="agenda__colonne" style={{ left: `calc(56px + (100% - 56px) * ${i} / 5)` }}>
                    <div className="agenda__urgence" style={{ top: hauteur(DEBUT_URGENCES - OUVERTURE), height: hauteur(FERMETURE - DEBUT_URGENCES) }}>
                      {!zonePrise && <span className="libelle">Urgence</span>}
                    </div>
                    {reco && DEBUTS.map((minutes) => {
                      const debut = instantDesChamps(cleJour(j), `${Math.floor(minutes / 60)}:${minutes % 60}`);
                      // RDV-08 : les créneaux d'urgence ne sont pas proposés à un suivi « À surveiller ».
                      const reserve = minutes >= DEBUT_URGENCES && reco.evaluation.niveau === 'A_SURVEILLER';
                      if (reserve || debut <= maintenant || chevauche(duJour, debut)) return null;
                      return (
                        <button
                          key={minutes} type="button" className="agenda__libre" aria-label={`Choisir ${quandCourt(debut)}`}
                          style={{ top: hauteur(minutes - OUVERTURE), height: hauteur(DUREE) }}
                          onClick={() => choisirCreneau({ ...choix, ...champsDateHeure(debut) })}
                        />
                      );
                    })}
                    {confirmable && cleJour(partiesTunis(debutChoisi)) === cleJour(j) && (
                      <button
                        type="button" className="rdv rdv--propose" disabled={envoi} onClick={confirmer}
                        style={{ top: hauteur(minutesDuJour(debutChoisi) - OUVERTURE), height: hauteur(DUREE) - 1 }}
                        title={`Confirmer le rendez-vous du ${quandCourt(debutChoisi)} pour ${nomPatient(reco.patient)}`}
                      >
                        <span className="chiffres">{heureHM(debutChoisi)}</span> Confirmer · {nomCourt(reco.patient)}
                      </button>
                    )}
                    {duJour.map((r) => (
                      <Bloc
                        key={r.id}
                        rdv={r}
                        passe={new Date(r.fin) <= maintenant}
                        choisi={r.id === choisi}
                        onChoisir={() => { setChoix(null); setChoisi(r.id); }}
                      />
                    ))}
                  </div>
                );
              })}
            </div>
          </div>
        )}
        {rdvChoisi && <PanneauRendezVous rdv={rdvChoisi} onFermer={fermer} onModifie={modifie} />}
      </div>
      {rdvs?.length === 0 && <Vide>Aucun rendez-vous cette semaine.</Vide>}
    </>
  );
}
