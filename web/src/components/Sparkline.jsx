import { Line, LineChart, ResponsiveContainer, XAxis, YAxis } from 'recharts';

const MAX_POINTS = 90;

/** Garde au plus MAX_POINTS points, répartis sur toute la série. */
export function reduire(points, max = MAX_POINTS) {
  if (points.length <= max) return points;
  const pas = (points.length - 1) / (max - 1);
  return Array.from({ length: max }, (_, i) => points[Math.round(i * pas)]);
}

/**
 * Réduction d'une longue période : dans chaque tranche, on garde la valeur la plus éloignée de la norme, pour
 * qu'une crise brève reste visible.
 */
export function reduireExtremes(points, norme, max = 240) {
  if (points.length <= max) return points;
  const milieu = (norme[0] + norme[1]) / 2;
  const taille = points.length / max;
  return Array.from({ length: max }, (_, i) => points
    .slice(Math.floor(i * taille), Math.floor((i + 1) * taille))
    .reduce((a, b) => (Math.abs(b.v - milieu) > Math.abs(a.v - milieu) ? b : a)));
}

/** Début de l'axe du temps : la première mesure si les données ne remontent pas au début de la fenêtre. */
export const debutAxe = (points, debut) => (points.length ? Math.max(debut, points[0].t) : debut);

/**
 * Courbe minimale d'une constante : ni axes, ni grille, ni légende (docs/design.md).
 * Elle occupe toute la largeur de sa case. Un capteur qui s'arrête laisse un vide à droite.
 */
export default function Sparkline({ points, debut, fin, couleur = 'var(--encre)', hauteur = 36 }) {
  return (
    <span className="sparkline" aria-hidden="true">
      <ResponsiveContainer width="100%" height={hauteur}>
        <LineChart data={reduire(points)} margin={{ top: 3, right: 1, bottom: 3, left: 1 }}>
          <XAxis dataKey="t" type="number" domain={[debutAxe(points, debut), fin]} hide />
          <YAxis domain={['auto', 'auto']} hide />
          <Line dataKey="v" type="monotone" stroke={couleur} strokeWidth={1.5} dot={false} isAnimationActive={false} />
        </LineChart>
      </ResponsiveContainer>
    </span>
  );
}
