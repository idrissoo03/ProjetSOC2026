import { afterEach, describe, expect, it, vi } from 'vitest';
import { agePatient, chargerSuivi, resumeNiveaux } from './suivi.js';

const ligne = (niveau) => ({ evaluation: niveau ? { niveau } : null });

describe('resumeNiveaux', () => {
  it('compte par niveau, accorde le pluriel, saute les niveaux absents', () => {
    const l = [ligne('CRITIQUE'), ligne('URGENT'), ligne('STABLE'), ligne('STABLE'), ligne('STABLE')];
    expect(resumeNiveaux(l)).toBe('1 critique · 1 urgent · 3 stables');
    expect(resumeNiveaux([ligne('CRITIQUE'), ligne('CRITIQUE'), ligne('A_SURVEILLER')])).toBe('2 critiques · 1 à surveiller');
    expect(resumeNiveaux([ligne('STABLE'), ligne(null)])).toBe('1 stable · 1 sans mesure');
  });
});

describe('agePatient', () => {
  it("tient compte de l'anniversaire", () => {
    const now = new Date('2026-12-06T10:00:00Z');
    expect(agePatient('1948-03-14', now)).toBe(78);
    expect(agePatient('1948-12-07', now)).toBe(77);
    expect(agePatient('nimporte quoi', now)).toBeNull();
  });
});

describe('chargerSuivi', () => {
  afterEach(() => vi.unstubAllGlobals());

  it("garde l'ordre de priorité, rapproche par patientId, met les patients sans mesure à la fin", async () => {
    const p = (id, nom) => ({ id, nom, prenom: 'X', dateNaissance: '1950-01-01', actif: true });
    const reponses = {
      '/api/patients': { elements: [p('a', 'Aa'), p('b', 'Bb'), p('c', 'Cc'), { ...p('d', 'Dd'), actif: false }] },
      '/api/graphql': { data: { patientsParPriorite: [
        { patientId: 'c', alertesOuvertes: 1, derniereEvaluation: { niveau: 'CRITIQUE', scoreTotal: 14, explication: 'e', horodatage: '2026-12-06T10:00:00Z' } },
        { patientId: 'a', alertesOuvertes: 0, derniereEvaluation: { niveau: 'STABLE', scoreTotal: 0, explication: 'e', horodatage: '2026-12-06T10:00:00Z' } },
      ] } },
      '/api/patients/c/capteur': { capteurId: 'C', silencieux: true },
      '/api/patients/a/capteur': { capteurId: 'A', silencieux: false },
    };
    vi.stubGlobal('fetch', vi.fn(async (url) => {
      const corps = reponses[url];
      return corps ? { ok: true, status: 200, text: async () => JSON.stringify(corps) }
        : { ok: false, status: 404, text: async () => JSON.stringify({ message: 'Introuvable.' }) };
    }));
    const lignes = await chargerSuivi('m1');
    expect(lignes.map((l) => l.patient.id)).toEqual(['c', 'a', 'b']);
    expect(lignes[0]).toMatchObject({ alertesOuvertes: 1, capteur: { silencieux: true } });
    expect(lignes[2]).toMatchObject({ evaluation: null, alertesOuvertes: 0, capteur: null });
  });

  it('une erreur GraphQL est levée avec son message', async () => {
    vi.stubGlobal('fetch', vi.fn(async (url) => ({ ok: true, status: 200, text: async () =>
      JSON.stringify(url === '/api/patients' ? { elements: [] } : { errors: [{ message: 'Accès refusé.' }] }) })));
    await expect(chargerSuivi('m1')).rejects.toThrow('Accès refusé.');
  });
});
