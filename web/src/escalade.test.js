import { describe, expect, it } from 'vitest';
import { compteRenduValide, etapes, pauseEnCours, prochaineEtape, texteJournal, trierAlertes } from './escalade.js';

const creeLe = '2026-12-06T10:00:00.000Z';
const base = { id: 'a', niveau: 'CRITIQUE', niveauActuel: 'CRITIQUE', statut: 'OUVERTE', creeLe, palier: 0, palierLe: null,
  transmiseGardeLe: null, pauseJusqua: null, decision: null, etatAmeliore: false };
const t = (iso) => Date.parse(iso);

describe('etapes', () => {
  it('à la création : seul le médecin est prévenu', () => {
    const e = etapes(base, [{ type: 'ALERTE_MEDECIN', statut: 'ENVOYE', envoyeLe: '2026-12-06T10:00:01Z' }]);
    expect(e.map((x) => x.atteinte)).toEqual([true, false, false]);
    expect(e[0].le).toBe('2026-12-06T10:00:01Z');
  });

  it('palier 1 : le médecin de garde est prévenu à la date de transmission', () => {
    const e = etapes({ ...base, palier: 1, transmiseGardeLe: '2026-12-06T10:01:10Z' });
    expect(e.map((x) => x.atteinte)).toEqual([true, true, false]);
    expect(e[1].le).toBe('2026-12-06T10:01:10Z');
  });

  it("l'ambulance est atteinte par le palier 2 ou par une décision, et un échec d'envoi est signalé", () => {
    expect(etapes({ ...base, palier: 2, palierLe: '2026-12-06T10:02:05Z', transmiseGardeLe: 'x' })[2]).toMatchObject({ atteinte: true, le: '2026-12-06T10:02:05Z' });
    const parDecision = etapes(base, [{ type: 'AMBULANCE', statut: 'ECHEC', envoyeLe: '2026-12-06T10:00:30Z' }])[2];
    expect(parDecision).toMatchObject({ atteinte: true, echec: true });
  });
});

describe('prochaineEtape', () => {
  const delais = [1, 2];
  it("palier 1 une minute après la création, palier 2 deux minutes après", () => {
    expect(prochaineEtape(base, delais, t('2026-12-06T10:00:18Z')).le.toISOString()).toBe('2026-12-06T10:01:00.000Z');
    expect(prochaineEtape({ ...base, palier: 1 }, delais, t('2026-12-06T10:01:20Z')).le.toISOString()).toBe('2026-12-06T10:02:00.000Z');
  });

  it.each([
    ['plus de palier', { palier: 2 }],
    ['décision prise', { decision: 'FAUSSE_ALERTE', statut: 'DECIDEE' }],
    ['état amélioré (le palier n\'aura pas lieu)', { etatAmeliore: true }],
    ['alerte Urgent (pas de piste)', { niveau: 'URGENT' }],
    ['escalade en pause', { pauseJusqua: '2026-12-06T10:05:00Z' }],
  ])('aucune échéance : %s', (_nom, champs) => {
    expect(prochaineEtape({ ...base, ...champs }, delais, t('2026-12-06T10:00:30Z'))).toBeNull();
  });

  it('sans délais connus : aucun compte à rebours', () => {
    expect(prochaineEtape(base, [], t('2026-12-06T10:00:30Z'))).toBeNull();
  });
});

describe('pauseEnCours', () => {
  it("renvoie l'heure de reprise tant qu'elle est dans le futur", () => {
    const a = { pauseJusqua: '2026-12-06T10:05:00Z' };
    expect(pauseEnCours(a, t('2026-12-06T10:04:00Z')).toISOString()).toBe('2026-12-06T10:05:00.000Z');
    expect(pauseEnCours(a, t('2026-12-06T10:06:00Z'))).toBeNull();
  });
});

describe('trierAlertes', () => {
  it("plus grave d'abord, puis la plus ancienne", () => {
    const l = [
      { id: 'u', niveau: 'URGENT', niveauActuel: 'URGENT', creeLe: '2026-12-06T09:00:00Z' },
      { id: 'c2', niveau: 'CRITIQUE', niveauActuel: 'CRITIQUE', creeLe: '2026-12-06T10:00:00Z' },
      { id: 'c1', niveau: 'CRITIQUE', niveauActuel: 'CRITIQUE', creeLe: '2026-12-06T08:00:00Z' },
    ];
    expect(trierAlertes(l).map((a) => a.id)).toEqual(['c1', 'c2', 'u']);
  });
});

describe('journal et compte rendu', () => {
  it('SMS en phrase courte, détails du service pour décision et ambulance', () => {
    expect(texteJournal({ type: 'RELANCE_MEDECIN', contenu: 'Alerte critique non traitée…' })).toBe('SMS de relance envoyé au médecin référent');
    expect(texteJournal({ type: 'AMBULANCE', contenu: 'Ambulance simulée AMB-1 demandée.' })).toBe('Ambulance simulée AMB-1 demandée.');
  });

  it('Clôturer exige « Aucun changement » ou un résumé non vide (WEB-16)', () => {
    expect(compteRenduValide({ aucunChangement: false, resume: '' })).toBe(false);
    expect(compteRenduValide({ aucunChangement: false, resume: '   ' })).toBe(false);
    expect(compteRenduValide({ aucunChangement: true, resume: '' })).toBe(true);
    expect(compteRenduValide({ aucunChangement: false, resume: 'Traitement modifié' })).toBe(true);
  });
});
