// Erreur : le message du format commun, l'identifiant de suivi pour le support, et « Réessayer » si possible.
import { texteErreur } from '../api.js';

export default function MessageErreur({ erreur, onReessayer }) {
  if (!erreur) return null;
  const message = texteErreur(erreur);
  return (
    <div className="message-erreur" role="alert">
      <p>{message}</p>
      {erreur.correlationId && <p className="message-erreur__suivi">Suivi : <span className="chiffres">{erreur.correlationId}</span></p>}
      {onReessayer && (
        <button type="button" className="bouton bouton--secondaire" onClick={onReessayer}>
          Réessayer
        </button>
      )}
    </div>
  );
}
