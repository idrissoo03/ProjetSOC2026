import { useEffect, useState } from 'react';

// Heure exacte affichée en heure de Tunis (phase 2, section 11 : conversion dans le client Web).
const HEURE_EXACTE = new Intl.DateTimeFormat('fr-FR', {
  timeZone: 'Africa/Tunis',
  dateStyle: 'short',
  timeStyle: 'medium',
});

/** Écart découpé : { avant: 'il y a ', nombre: '12', apres: ' s' }, ou { date } au-delà d'un jour. */
export function decouperEcart(date, maintenant) {
  const secondes = Math.round((maintenant - date.getTime()) / 1000);
  const futur = secondes < 0;
  const s = Math.abs(secondes);
  let nombre;
  let unite;
  if (s < 60) [nombre, unite] = [s, 's'];
  else if (s < 3600) [nombre, unite] = [Math.floor(s / 60), 'min'];
  else if (s < 86400) [nombre, unite] = [Math.floor(s / 3600), 'h'];
  else return { date: HEURE_EXACTE.format(date) };
  return { avant: futur ? 'dans ' : 'il y a ', nombre: String(nombre), apres: ` ${unite}` };
}

/** « il y a 12 s », « il y a 3 min », « il y a 2 h », puis la date au-delà d'un jour. */
export function formaterEcart(date, maintenant) {
  const e = decouperEcart(date, maintenant);
  return e.date ?? `${e.avant}${e.nombre}${e.apres}`;
}

export default function TempsRelatif({ date }) {
  const instant = date instanceof Date ? date : new Date(date);
  const [maintenant, setMaintenant] = useState(() => Date.now());

  useEffect(() => {
    const minuteur = setInterval(() => setMaintenant(Date.now()), 1000);
    return () => clearInterval(minuteur);
  }, []);

  if (Number.isNaN(instant.getTime())) return <span className="attenue">–</span>;
  const ecart = decouperEcart(instant, maintenant);
  return (
    <time className="temps" dateTime={instant.toISOString()} title={HEURE_EXACTE.format(instant)}>
      {ecart.date ? (
        <span className="chiffres">{ecart.date}</span>
      ) : (
        <>
          {ecart.avant}
          <span className="chiffres">{ecart.nombre}</span>
          {ecart.apres}
        </>
      )}
    </time>
  );
}
