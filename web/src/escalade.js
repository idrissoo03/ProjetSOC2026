// Règles d'affichage de l'escalade d'une alerte Critique (ORC-08, ORC-10, ORC-13, WEB-10, WEB-14, WEB-15).

export const DECISIONS = {
  AMBULANCE_DEMANDEE: 'Ambulance demandée',
  RENDEZ_VOUS_PLANIFIE: 'Rendez-vous planifié',
  FAUSSE_ALERTE: 'Fausse alerte',
};

const trouver = (journal, type) => journal.find((n) => n.type === type);

/**
 * Les trois étapes de la piste : médecin prévenu, médecin de garde prévenu, ambulance envoyée.
 * Une étape atteinte porte son heure ; `echec` signale un envoi enregistré en échec.
 */
export function etapes(alerte, journal = []) {
  const prevenu = trouver(journal, 'ALERTE_MEDECIN');
  const garde = trouver(journal, 'TRANSMISSION_GARDE');
  const ambulance = trouver(journal, 'AMBULANCE');
  return [
    {
      cle: 'medecin',
      libelle: 'Médecin prévenu',
      atteinte: true, // le SMS est envoyé à la création, au palier 0
      le: prevenu?.envoyeLe ?? alerte.creeLe,
      echec: prevenu?.statut === 'ECHEC',
    },
    {
      cle: 'garde',
      libelle: 'Médecin de garde prévenu',
      atteinte: Boolean(alerte.transmiseGardeLe),
      le: alerte.transmiseGardeLe ?? null,
      echec: garde?.statut === 'ECHEC',
    },
    {
      cle: 'ambulance',
      libelle: 'Ambulance envoyée',
      atteinte: Boolean(ambulance) || alerte.palier >= 2,
      le: ambulance?.envoyeLe ?? (alerte.palier >= 2 ? alerte.palierLe : null),
      echec: ambulance?.statut === 'ECHEC',
    },
  ];
}

/** Escalade en pause après un appel : l'heure de reprise, ou null. */
export function pauseEnCours(alerte, maintenant) {
  return alerte.pauseJusqua && new Date(alerte.pauseJusqua).getTime() > maintenant ? new Date(alerte.pauseJusqua) : null;
}

/**
 * Prochain palier : { le } (échéance), ou null s'il n'y en a plus, si un médecin a décidé,
 * si l'alerte n'est pas Critique, si l'état s'est amélioré (le palier n'aura pas lieu) ou si l'escalade est en pause.
 * Le palier N a lieu critiqueMinutes[N-1] minutes après la création (ORC-08).
 */
export function prochaineEtape(alerte, critiqueMinutes, maintenant) {
  if (!critiqueMinutes?.length) return null;
  if (alerte.niveau !== 'CRITIQUE' || alerte.statut !== 'OUVERTE' || alerte.decision || alerte.etatAmeliore) return null;
  if (alerte.palier >= critiqueMinutes.length) return null;
  if (pauseEnCours(alerte, maintenant)) return null;
  return { le: new Date(new Date(alerte.creeLe).getTime() + critiqueMinutes[alerte.palier] * 60000) };
}

const GRAVITE = { CRITIQUE: 3, URGENT: 2, A_SURVEILLER: 1, STABLE: 0 };

/** Plus grave d'abord, puis la plus ancienne (celle qui attend depuis le plus longtemps). */
export function trierAlertes(alertes) {
  return [...alertes].sort(
    (a, b) => GRAVITE[b.niveauActuel ?? b.niveau] - GRAVITE[a.niveauActuel ?? a.niveau]
      || new Date(a.creeLe) - new Date(b.creeLe),
  );
}

const SMS = {
  ALERTE_MEDECIN: "SMS d'alerte envoyé au médecin référent",
  RELANCE_MEDECIN: 'SMS de relance envoyé au médecin référent',
  TRANSMISSION_GARDE: 'Alerte transmise au médecin de garde par SMS',
  APPEL_LANCE: 'Appel au patient lancé, escalade suspendue',
  CLOTURE: 'Alerte clôturée',
};

/** Une ligne du journal en français simple. Les textes de détail (décision, ambulance, compte rendu) viennent du service. */
export function texteJournal(notification) {
  return SMS[notification.type] ?? notification.contenu;
}

/** Le compte rendu est valide si « Aucun changement » est coché ou si un résumé est saisi (ALE-08, WEB-16). */
export function compteRenduValide({ aucunChangement, resume }) {
  return Boolean(aucunChangement) || resume.trim().length > 0;
}
