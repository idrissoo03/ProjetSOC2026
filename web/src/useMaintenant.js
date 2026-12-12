import { useEffect, useState } from 'react';

/** Horloge qui se met à jour chaque seconde, pour les comptes à rebours. */
export function useMaintenant(intervalleMs = 1000) {
  const [maintenant, setMaintenant] = useState(() => Date.now());
  useEffect(() => {
    const minuteur = setInterval(() => setMaintenant(Date.now()), intervalleMs);
    return () => clearInterval(minuteur);
  }, [intervalleMs]);
  return maintenant;
}
