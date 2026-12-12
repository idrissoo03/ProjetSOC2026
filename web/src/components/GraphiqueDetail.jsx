import { Line, LineChart, ReferenceArea, ReferenceLine, ResponsiveContainer, XAxis, YAxis } from 'recharts';
import { heureCourte } from '../temps.js';
import { NORMES } from '../vitales.js';
import { debutAxe, reduireExtremes } from './Sparkline.jsx';

/**
 * Courbe détaillée d'une constante sur la fenêtre affichée : zone normale en aplat neutre, trois heures et deux
 * valeurs en repère, ni grille ni légende ni infobulle.
 */
export default function GraphiqueDetail({ constante, points, debut, fin, couleur = 'var(--encre)', alertes = [], children = null }) {
  const norme = NORMES[constante.cle];
  const depart = debutAxe(points, debut);
  const recent = depart - debut > 60000; // moins de données que la période demandée
  const reperesAlertes = alertes.map((a) => new Date(a.creeLe).getTime()).filter((t) => t >= depart && t <= fin);
  const decimale = constante.cle === 'temperature';
  const arrondir = (v) => (decimale ? Math.round(v * 10) / 10 : Math.round(v));
  const valeurs = points.map((p) => p.v);
  const bas = Math.min(...valeurs, norme[0]);
  const haut = Math.max(...valeurs, norme[1]);
  const marge = (haut - bas) * 0.08 || 1;
  // Repères de l'axe : les deux bornes de la zone normale et, si la courbe en sort, son extrême.
  const ecart = (haut - bas) * 0.12;
  const reperes = [norme[0], norme[1]];
  if (Math.max(...valeurs) - norme[1] > ecart) reperes.push(arrondir(Math.max(...valeurs)));
  if (norme[0] - Math.min(...valeurs) > ecart) reperes.push(arrondir(Math.min(...valeurs)));
  return (
    <figure className="detail">
      <figcaption className="libelle">
        {constante.libelle} <span className="attenue">({constante.unite}), zone normale ombrée</span>
      </figcaption>
      {children}
      {recent && <p className="attenue detail__depuis">Données depuis {heureCourte(depart)}</p>}
      <div className="detail__zone">
        <ResponsiveContainer width="100%" height={180}>
          <LineChart data={reduireExtremes(points, norme)} margin={{ top: 8, right: 22, bottom: 14, left: 0 }}>
            <XAxis
              dataKey="t" type="number" domain={[depart, fin]} ticks={[depart, (depart + fin) / 2, fin]}
              tickFormatter={(t) => heureCourte(t)} axisLine={false} tickLine={false}
              tick={{ fontFamily: 'var(--police-chiffres)', fontSize: 13, fill: 'var(--attenue)' }}
            />
            <YAxis
              domain={[Math.floor(bas - marge), Math.ceil(haut + marge)]} width={44} axisLine={false} tickLine={false}
              ticks={reperes.sort((a, b) => a - b)}
              tickFormatter={(v) => (decimale ? v.toFixed(1).replace('.', ',') : v)} tick={{ fontFamily: 'var(--police-chiffres)', fontSize: 13, fill: 'var(--attenue)' }}
            />
            {reperesAlertes.map((t) => <ReferenceLine key={t} x={t} stroke="var(--hors-norme-critique)" strokeDasharray="3 3" />)}
            <ReferenceArea y1={norme[0]} y2={norme[1]} fill="#ece8de" fillOpacity={1} ifOverflow="hidden" />
            <Line dataKey="v" type="monotone" stroke={couleur} strokeWidth={2} dot={false} isAnimationActive={false} />
          </LineChart>
        </ResponsiveContainer>
      </div>
      {reperesAlertes.length > 0 && <p className="attenue detail__depuis">Les traits en pointillés marquent la création d'une alerte.</p>}
    </figure>
  );
}
