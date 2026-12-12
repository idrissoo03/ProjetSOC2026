import { describe, expect, it } from 'vitest';
import { ajouterJours, champsDateHeure, cleJour, instantDesChamps, instantTunis, joursDeLaSemaine, lundiAffiche, minutesDuJour, partiesTunis } from './tunis.js';

describe('heure de Tunis', () => {
  it('convertit dans les deux sens', () => {
    const i = instantTunis({ annee: 2026, mois: 12, jour: 9 }, 10, 0);
    expect(i.toISOString()).toBe('2026-12-09T09:00:00.000Z'); // Tunis = UTC+1
    expect(minutesDuJour(i)).toBe(600);
    expect(champsDateHeure(i)).toEqual({ date: '2026-12-09', heure: '10:00' });
    expect(instantDesChamps('2026-12-09', '10:00').toISOString()).toBe(i.toISOString());
    expect(instantDesChamps('', '10:00')).toBeNull();
  });

  it('un instant tardif en UTC tombe le jour suivant à Tunis', () => {
    expect(partiesTunis(new Date('2026-12-09T23:30:00Z'))).toMatchObject({ jour: 10, heure: 0, minute: 30 });
  });

  it('semaine affichée : le lundi de la semaine en cours, la semaine suivante le week-end', () => {
    expect(cleJour(lundiAffiche(new Date('2026-12-09T09:30:00Z')))).toBe('2026-12-07'); // mercredi
    expect(cleJour(lundiAffiche(new Date('2026-12-07T08:00:00Z')))).toBe('2026-12-07'); // lundi
    expect(cleJour(lundiAffiche(new Date('2026-12-11T20:30:00Z')))).toBe('2026-12-07'); // vendredi soir
    expect(cleJour(lundiAffiche(new Date('2026-12-12T10:00:00Z')))).toBe('2026-12-14'); // samedi
    expect(cleJour(lundiAffiche(new Date('2026-12-06T10:00:00Z')))).toBe('2026-12-07'); // dimanche
  });

  it('cinq jours du lundi au vendredi, à travers un changement de mois', () => {
    expect(joursDeLaSemaine({ annee: 2026, mois: 12, jour: 28 }).map(cleJour))
      .toEqual(['2026-12-28', '2026-12-29', '2026-12-30', '2026-12-31', '2027-01-01']);
    expect(cleJour(ajouterJours({ annee: 2026, mois: 3, jour: 1 }, -1))).toBe('2026-02-28');
  });
});
