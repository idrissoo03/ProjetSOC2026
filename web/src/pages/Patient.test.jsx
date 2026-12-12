import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import Patient from './Patient.jsx';
import { dureeCourte } from '../fichePatient.js';
import { debutAxe, reduire, reduireExtremes } from '../components/Sparkline.jsx';

const patient = {
  id: 'p1', nom: 'Mansour', prenom: 'Hedi', dateNaissance: '1942-01-01', telephone: '+21650000003', adresse: '8 impasse des Oliviers',
  capteurId: 'CAPT-003', medecinId: 'm1', actif: true, creeLe: '2026-01-01T00:00:00Z',
  ficheMedicale: { traitements: [{ id: 't1', medicament: 'Salbutamol', dose: '100 µg', frequence: 'à la demande', debut: '2024-09-15', fin: null }], antecedents: 'BPCO', allergies: 'Pénicilline', misAJourLe: null },
};
const evaluation = { horodatage: '2026-12-06T12:00:00Z', niveau: 'CRITIQUE', scoreTotal: 9, explication: 'Score 9 (Critique) : saturation 88 %', details: [
  { constante: 'saturation', valeur: 88, points: 3 }, { constante: 'frequenceCardiaque', valeur: 70, points: 0 }] };
const mesure = (i) => ({ horodatage: new Date(Date.UTC(2026, 11, 6, 12, i)).toISOString(), frequenceCardiaque: 70, saturation: 88, temperature: 37, tensionSystolique: 120, frequenceRespiratoire: 14 });

function brancher(capteur) {
  sessionStorage.setItem('medecin', JSON.stringify({ id: 'm1', role: 'REFERENT' }));
  vi.stubGlobal('fetch', vi.fn(async (url) => {
    let corps = [];
    if (url === '/api/patients/p1') corps = patient;
    else if (url === '/api/graphql') corps = { data: { patient: { alertesOuvertes: 1, derniereEvaluation: evaluation }, alertes: [] } };
    else if (url.includes('/mesures')) corps = [mesure(0), mesure(1), mesure(2)];
    else if (url.endsWith('/capteur')) corps = capteur;
    return { ok: true, status: 200, text: async () => JSON.stringify(corps) };
  }));
}
const rendre = () => render(<MemoryRouter initialEntries={['/patients/p1']}><Routes><Route path="/patients/:id" element={<Patient />} /></Routes></MemoryRouter>);

describe('Patient', () => {
  beforeEach(() => Object.defineProperty(document, 'hidden', { value: false, configurable: true }));
  afterEach(() => { cleanup(); vi.unstubAllGlobals(); sessionStorage.clear(); });

  it('affiche l\'en-tête, le téléphone en mono, le niveau, la fiche et la valeur hors norme en couleur du niveau', async () => {
    brancher({ capteurId: 'CAPT-003', silencieux: false, derniereMesure: '2026-12-06T12:02:00Z' });
    rendre();
    expect(await screen.findByText('Hedi Mansour')).toBeInTheDocument();
    const tel = screen.getByText('+21650000003');
    expect(tel).toHaveClass('chiffres');
    expect(tel).toHaveAttribute('href', 'tel:+21650000003');
    expect(await screen.findByText(/Score 9 \(Critique\)/)).toBeInTheDocument();
    expect(await screen.findByText('Capteur actif')).toBeInTheDocument();
    expect(screen.getByText('Salbutamol')).toBeInTheDocument();
    expect(screen.getByText('Modifier la fiche')).toBeInTheDocument();
    expect(screen.getByLabelText(/Saturation : 88/).className).toContain('vitale--critique');
    expect(screen.getByLabelText(/Fréquence cardiaque : 70/).className).toBe('vitale vitale--grande');
  });

  it('propose les périodes 30 min, 6 h et 24 h, la prise de rendez-vous et l\'impression', async () => {
    brancher({ capteurId: 'CAPT-003', silencieux: false });
    rendre();
    expect(await screen.findByRole('button', { name: '24 h' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: '30 min' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByRole('button', { name: 'Planifier un rendez-vous' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Imprimer le dossier' })).toBeInTheDocument();
  });

  it('signale un capteur silencieux avec la durée', async () => {
    brancher({ capteurId: 'CAPT-003', silencieux: true, derniereMesure: new Date(Date.now() - 70000).toISOString() });
    rendre();
    const etat = await screen.findByText(/Capteur silencieux depuis 1 min/);
    expect(etat).toHaveClass('capteur--silencieux');
  });
});

describe('utilitaires', () => {
  it('une longue période garde les pics', () => {
    const pts = Array.from({ length: 2000 }, (_, i) => ({ t: i, v: i === 777 ? 160 : 70 }));
    const r = reduireExtremes(pts, [51, 90], 100);
    expect(r).toHaveLength(100);
    expect(r.some((p) => p.v === 160)).toBe(true);
  });

  it('formate la durée', () => {
    expect(dureeCourte(70)).toBe('1 min 10 s');
    expect(dureeCourte(45)).toBe('45 s');
  });
  it('réduit une série longue en gardant les extrémités', () => {
    const pts = Array.from({ length: 400 }, (_, i) => ({ t: i, v: i }));
    const r = reduire(pts, 90);
    expect(r).toHaveLength(90);
    expect(r[0].t).toBe(0);
    expect(r[89].t).toBe(399);
  });
});

describe('Axe du temps des courbes', () => {
  it('commence à la première mesure quand les données sont plus récentes que la fenêtre', () => {
    expect(debutAxe([{ t: 500 }, { t: 900 }], 100)).toBe(500);
    expect(debutAxe([{ t: 100 }], 100)).toBe(100);
    expect(debutAxe([], 100)).toBe(100);
  });
});
