import { useEffect, useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { A_PLANIFIER_CHANGE, chargerRecommandations } from '../rendezvous.js';
import { fermerSession, lireMedecin } from '../session.js';
import { Bandeau, useSignalAlertes } from './SignalAlertes.jsx';

const LIENS = [
  { vers: '/', texte: 'Tableau de bord', fin: true },
  { vers: '/alertes', texte: 'Alertes' },
  { vers: '/agenda', texte: 'Agenda' },
  { vers: '/patients', texte: 'Patients' },
  { vers: '/bilan', texte: 'Bilan' },
];

const ROLES = { REFERENT: 'Médecin référent', GARDE: 'Médecin de garde' };

export default function Layout() {
  const naviguer = useNavigate();
  const medecin = lireMedecin();
  // GAT-07 : le médecin de garde voit les alertes qui lui sont transmises et la fiche des patients concernés.
  const liens = medecin?.role === 'GARDE' ? LIENS.filter((l) => l.vers === '/alertes' || l.vers === '/bilan') : LIENS;

  // Nombre de patients à planifier, affiché sur l'onglet Agenda (WEB-06).
  const [aPlanifier, setAPlanifier] = useState(0);
  const referent = medecin?.role === 'REFERENT' ? medecin.id : null;
  useEffect(() => {
    if (!referent) return undefined;
    const compter = () => chargerRecommandations(referent)
      .then((liste) => setAPlanifier(new Set(liste.map((r) => r.patientId)).size))
      .catch(() => {}); // le compteur n'est qu'un repère : la page Agenda affiche les erreurs
    compter();
    const minuteur = setInterval(() => { if (!document.hidden) compter(); }, 30000);
    window.addEventListener(A_PLANIFIER_CHANGE, compter);
    return () => { clearInterval(minuteur); window.removeEventListener(A_PLANIFIER_CHANGE, compter); };
  }, [referent]);

  const signal = useSignalAlertes(medecin);

  function deconnecter() {
    fermerSession();
    naviguer('/connexion');
  }

  return (
    <>
      <header className="barre-haut">
        <div className="barre-haut__interieur">
          <NavLink to={medecin?.role === 'GARDE' ? '/alertes' : '/'} className="marque">
            Hôpital connecté
          </NavLink>
          <nav className="navigation" aria-label="Navigation principale">
            {liens.map((l) => (
              <NavLink key={l.vers} to={l.vers} end={l.fin}>
                {l.texte}
                {l.vers === '/alertes' && signal.ouvertes > 0 && (
                  <span className="navigation__compteur navigation__compteur--alerte chiffres" aria-label={`, ${signal.ouvertes} ouvertes`}>
                    {signal.ouvertes}
                  </span>
                )}
                {l.vers === '/agenda' && aPlanifier > 0 && (
                  <span className="navigation__compteur chiffres" aria-label={`, ${aPlanifier} à planifier`}>{aPlanifier}</span>
                )}
              </NavLink>
            ))}
          </nav>
          <div className="medecin">
            {signal.comptesRendus > 0 && (
              <NavLink to="/alertes?onglet=comptes-rendus" className="medecin__comptes-rendus">
                <span className="chiffres">{signal.comptesRendus}</span> compte{signal.comptesRendus > 1 ? 's' : ''} rendu{signal.comptesRendus > 1 ? 's' : ''} à faire
              </NavLink>
            )}
            <button type="button" className="lien-bouton" aria-pressed={signal.son} onClick={signal.basculerSon}>
              {signal.son ? 'Son activé' : 'Son coupé'}
            </button>
            {medecin && (
              <span>
                Dr {medecin.prenom} {medecin.nom}
                <span className="libelle medecin__role">{ROLES[medecin.role] ?? medecin.role}</span>
              </span>
            )}
            <button type="button" className="lien-bouton" onClick={deconnecter}>
              Déconnexion
            </button>
          </div>
        </div>
      </header>
      <Bandeau nouvelle={signal.nouvelle} fermer={signal.fermer} />
      <main className="contenu">
        <Outlet />
      </main>
    </>
  );
}
