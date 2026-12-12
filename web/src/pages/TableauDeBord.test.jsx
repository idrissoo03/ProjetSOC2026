import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen, within, act, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import TableauDeBord from './TableauDeBord.jsx';

const patient = (id, nom, capteurId) => ({ id, nom, prenom: 'Test', dateNaissance: '1950-01-01', actif: true, capteurId });
let niveauA = 'STABLE';
const GRAVITE = { CRITIQUE: 3, URGENT: 2, A_SURVEILLER: 1, STABLE: 0 };
// Comme le service Alertes : les plus graves d'abord.
const classer = (l) => [...l].sort((x, y) => GRAVITE[y.derniereEvaluation.niveau] - GRAVITE[x.derniereEvaluation.niveau]);

function brancher() {
  vi.stubGlobal('fetch', vi.fn(async (url) => {
    const corps = {
      '/api/patients': { elements: [patient('a', 'Alpha'), patient('b', 'Bravo')] },
      '/api/graphql': { data: { patientsParPriorite: classer([
        { patientId: 'b', alertesOuvertes: 2, derniereEvaluation: { niveau: 'URGENT', scoreTotal: 8, explication: 'Saturation basse', horodatage: new Date().toISOString() } },
        { patientId: 'a', alertesOuvertes: 0, derniereEvaluation: { niveau: niveauA, scoreTotal: niveauA === 'STABLE' ? 0 : 14, explication: 'Score', horodatage: new Date().toISOString() } },
      ]) } },
      '/api/patients/a/capteur': { silencieux: false },
      '/api/patients/b/capteur': { silencieux: true },
    }[url];
    return { ok: true, status: 200, text: async () => JSON.stringify(corps) };
  }));
}

describe('TableauDeBord', () => {
  beforeEach(() => { Object.defineProperty(document, 'hidden', { value: false, configurable: true }); vi.useFakeTimers({ shouldAdvanceTime: true }); niveauA = 'STABLE'; brancher(); sessionStorage.setItem('medecin', JSON.stringify({ id: 'm1' })); });
  afterEach(() => { cleanup(); vi.useRealTimers(); vi.unstubAllGlobals(); });

  it("affiche l'ordre de priorité, le résumé, le capteur silencieux et les alertes ouvertes", async () => {
    render(<MemoryRouter><TableauDeBord /></MemoryRouter>);
    expect(await screen.findByText('Patients suivis')).toBeInTheDocument();
    expect(screen.getByText('1 urgent · 1 stable')).toBeInTheDocument();
    const lignes = screen.getAllByRole('row').slice(1);
    expect(within(lignes[0]).getByText(/Test Bravo/)).toBeInTheDocument();
    expect(within(lignes[0]).getByText('silencieux')).toHaveClass('capteur--silencieux');
    expect(within(lignes[0]).getByText('2')).toBeInTheDocument();
    expect(within(lignes[1]).getByText('actif')).toBeInTheDocument();
    expect(screen.getByText(/Mis à jour/)).toBeInTheDocument();
  });

  it('montre la tendance et les valeurs anormales en étiquettes (WEB-02)', async () => {
    const base = fetch;
    vi.stubGlobal('fetch', vi.fn(async (url) => (url === '/api/graphql'
      ? { ok: true, status: 200, text: async () => JSON.stringify({ data: { patientsParPriorite: [{ patientId: 'a', alertesOuvertes: 0,
        derniereEvaluation: { niveau: 'CRITIQUE', scoreTotal: 9, explication: 'Score 9', aggravation: true, horodatage: new Date().toISOString(),
          details: [{ constante: 'frequenceCardiaque', valeur: 133, points: 3 }, { constante: 'temperature', valeur: 37, points: 0 }] } }] } }) }
      : base(url))));
    render(<MemoryRouter><TableauDeBord /></MemoryRouter>);
    expect(await screen.findByText("↗ s'aggrave")).toBeInTheDocument();
    expect(screen.getByTitle('Fréquence cardiaque')).toHaveTextContent('FC 133');
    expect(screen.queryByTitle('Température')).toBeNull();
  });

  it('se rafraîchit toutes les 5 s, et la ligne qui passe critique reçoit la teinte animée une fois', async () => {
    render(<MemoryRouter><TableauDeBord /></MemoryRouter>);
    await screen.findByText('Patients suivis');
    niveauA = 'CRITIQUE';
    await act(async () => { await vi.advanceTimersByTimeAsync(5100); });
    await waitFor(() => expect(screen.getAllByRole('row')[1]).toHaveTextContent('Alpha')); // la plus grave en tête
    expect(screen.getAllByRole('row')[1]).toHaveClass('ligne--critique', 'ligne--devient-critique');
    await act(async () => { await vi.advanceTimersByTimeAsync(5100); });
    expect(screen.getAllByRole('row')[1]).not.toHaveClass('ligne--devient-critique');
  });
});
