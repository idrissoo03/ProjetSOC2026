// Les cinq constantes, dans l'ordre d'affichage, avec leur unité.
export const CONSTANTES = [
  { cle: 'frequenceCardiaque', libelle: 'Fréquence cardiaque', court: 'FC', unite: 'bpm' },
  { cle: 'saturation', libelle: 'Saturation', court: 'SpO2', unite: '%' },
  { cle: 'temperature', libelle: 'Température', court: 'Temp.', unite: '°C' },
  { cle: 'tensionSystolique', libelle: 'Tension systolique', court: 'PAS', unite: 'mmHg' },
  { cle: 'frequenceRespiratoire', libelle: 'Fréquence respiratoire', court: 'FR', unite: '/min' },
];

/** Points du moteur pour une constante -> niveau de couleur de la valeur (0 point : dans la norme). */
export function niveauDesPoints(points) {
  if (points >= 3) return 'CRITIQUE';
  if (points === 2) return 'URGENT';
  if (points === 1) return 'A_SURVEILLER';
  return null;
}

// Plages normales (0 point) du tableau de la phase 1, section 7 : elles ombrent la zone normale du graphique détaillé.
export const NORMES = {
  frequenceCardiaque: [51, 90],
  saturation: [96, 100],
  temperature: [36.1, 38.0],
  tensionSystolique: [111, 219],
  frequenceRespiratoire: [12, 20],
};

/** Série {t, v} d'une constante à partir des mesures de GET /api/patients/{id}/mesures. */
export const serie = (mesures, cle) => mesures.map((m) => ({ t: new Date(m.horodatage).getTime(), v: m[cle] }));
