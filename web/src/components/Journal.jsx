import { texteJournal } from '../escalade.js';
import { heureComplete } from '../temps.js';

/** Journal d'intervention : heure en mono, puis l'événement en français (WEB-11). */
export default function Journal({ notifications }) {
  if (!notifications.length) return null;
  return (
    <ol className="journal" aria-label="Journal">
      {notifications.map((n) => (
        <li key={n.id}>
          <span className="chiffres journal__heure">{heureComplete(n.envoyeLe)}</span>
          <span>
            {texteJournal(n)}
            {n.statut === 'ECHEC' && <span className="piste__echec"> : échec de l'envoi</span>}
          </span>
        </li>
      ))}
    </ol>
  );
}
