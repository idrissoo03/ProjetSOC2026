// Heures affichées en heure de Tunis (phase 2, section 11 : conversion uniquement dans le client Web).
const FUSEAU = 'Africa/Tunis';
const COMPLETE = new Intl.DateTimeFormat('fr-FR', { timeZone: FUSEAU, hour: '2-digit', minute: '2-digit', second: '2-digit' });
const COURTE = new Intl.DateTimeFormat('fr-FR', { timeZone: FUSEAU, hour: '2-digit', minute: '2-digit' });

export const heureComplete = (date) => COMPLETE.format(new Date(date));
export const heureCourte = (date) => COURTE.format(new Date(date));
