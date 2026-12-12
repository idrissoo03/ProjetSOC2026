// L'agenda est en heure de Tunis (phase 2, section 11) : tous les calculs de jours et d'heures passent ici,
// quel que soit le fuseau du navigateur.
const FUSEAU = 'Africa/Tunis';
const PARTIES = new Intl.DateTimeFormat('en-GB', {
  timeZone: FUSEAU, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit',
  weekday: 'short', hourCycle: 'h23',
});
const JOURS = { Mon: 1, Tue: 2, Wed: 3, Thu: 4, Fri: 5, Sat: 6, Sun: 7 };

/** Jour, heure et jour de la semaine (1 = lundi) d'un instant, en heure de Tunis. */
export function partiesTunis(date) {
  const o = {};
  for (const p of PARTIES.formatToParts(date)) o[p.type] = p.value;
  return { annee: +o.year, mois: +o.month, jour: +o.day, heure: +o.hour, minute: +o.minute, jourSemaine: JOURS[o.weekday] };
}

/** Instant correspondant à un jour et une heure de Tunis. */
export function instantTunis({ annee, mois, jour }, heure = 0, minute = 0) {
  const approx = Date.UTC(annee, mois - 1, jour, heure, minute);
  const p = partiesTunis(new Date(approx));
  const decalage = Date.UTC(p.annee, p.mois - 1, p.jour, p.heure, p.minute) - approx; // heure de Tunis moins UTC
  return new Date(approx - decalage);
}

export function ajouterJours({ annee, mois, jour }, n) {
  const d = new Date(Date.UTC(annee, mois - 1, jour + n));
  return { annee: d.getUTCFullYear(), mois: d.getUTCMonth() + 1, jour: d.getUTCDate() };
}

export const cleJour = ({ annee, mois, jour }) =>
  `${annee}-${String(mois).padStart(2, '0')}-${String(jour).padStart(2, '0')}`;

export function lireCle(cle) {
  const [annee, mois, jour] = cle.split('-').map(Number);
  return { annee, mois, jour };
}

/** Lundi de la semaine affichée. Le samedi et le dimanche, c'est la semaine qui vient (l'agenda est fermé). */
export function lundiAffiche(maintenant = new Date()) {
  const p = partiesTunis(maintenant);
  const aujourdhui = { annee: p.annee, mois: p.mois, jour: p.jour };
  return ajouterJours(aujourdhui, p.jourSemaine >= 6 ? 8 - p.jourSemaine : 1 - p.jourSemaine);
}

/** Cinq jours, du lundi au vendredi. */
export const joursDeLaSemaine = (lundi) => [0, 1, 2, 3, 4].map((i) => ajouterJours(lundi, i));

/** Minutes écoulées depuis minuit, en heure de Tunis. */
export function minutesDuJour(date) {
  const p = partiesTunis(date);
  return p.heure * 60 + p.minute;
}

const FORMAT_JOUR = new Intl.DateTimeFormat('fr-FR', { timeZone: FUSEAU, weekday: 'short' });
const FORMAT_SEMAINE = new Intl.DateTimeFormat('fr-FR', { timeZone: FUSEAU, day: 'numeric', month: 'long' });
const FORMAT_DATE = new Intl.DateTimeFormat('fr-FR', { timeZone: FUSEAU, day: '2-digit', month: '2-digit', year: 'numeric' });
const FORMAT_HEURE = new Intl.DateTimeFormat('fr-FR', { timeZone: FUSEAU, hour: '2-digit', minute: '2-digit' });

export const nomDuJour = (jour) => FORMAT_JOUR.format(instantTunis(jour, 12));
export const jourEtMois = (jour) => FORMAT_SEMAINE.format(instantTunis(jour, 12));
export const dateCourte = (date) => FORMAT_DATE.format(date);
export const heureHM = (date) => FORMAT_HEURE.format(date);

/** Valeurs des champs date et heure d'un formulaire, pour un instant : « 2026-12-09 » et « 10:00 ». */
export function champsDateHeure(date) {
  const p = partiesTunis(date);
  return { date: cleJour(p), heure: `${String(p.heure).padStart(2, '0')}:${String(p.minute).padStart(2, '0')}` };
}

/** Instant choisi dans un formulaire (jour « 2026-12-09 », heure « 10:00 », en heure de Tunis), ou null s'il manque quelque chose. */
export function instantDesChamps(date, heure) {
  if (!date || !heure) return null;
  const [h, m] = heure.split(':').map(Number);
  return instantTunis(lireCle(date), h, m);
}
