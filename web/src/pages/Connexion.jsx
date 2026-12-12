import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { appel, texteErreur } from '../api.js';
import { ouvrirSession } from '../session.js';

// WEB-01 : connexion par login et mot de passe ; le jeton est délivré par la Gateway.
// Sur le papier, aligné à gauche : nom du produit, deux champs, un bouton, une ligne d'erreur.
export default function Connexion() {
  const naviguer = useNavigate();
  const suite = useLocation().state?.depuis ?? '/';
  const [login, setLogin] = useState('');
  const [motDePasse, setMotDePasse] = useState('');
  const [erreur, setErreur] = useState(null);
  const [envoi, setEnvoi] = useState(false);

  async function envoyer(e) {
    e.preventDefault();
    setEnvoi(true);
    setErreur(null);
    try {
      ouvrirSession(await appel('/connexion', { method: 'POST', corps: { login, motDePasse } }));
      naviguer(suite, { replace: true });
    } catch (err) {
      setErreur(texteErreur(err));
    } finally {
      setEnvoi(false);
    }
  }

  return (
    <main className="connexion">
      <h1 className="connexion__marque">Hôpital connecté</h1>
      <form onSubmit={envoyer} noValidate>
        <label className="champ">
          <span className="libelle">Identifiant</span>
          <input value={login} onChange={(e) => setLogin(e.target.value)} autoComplete="username" autoFocus />
        </label>
        <label className="champ">
          <span className="libelle">Mot de passe</span>
          <input
            type="password"
            value={motDePasse}
            onChange={(e) => setMotDePasse(e.target.value)}
            autoComplete="current-password"
          />
        </label>
        {erreur && (
          <p className="erreur-ligne" role="alert">
            {erreur}
          </p>
        )}
        <button className="bouton" type="submit" disabled={envoi || !login || !motDePasse}>
          Se connecter
        </button>
      </form>
    </main>
  );
}
