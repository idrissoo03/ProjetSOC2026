import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import Bilan from './Bilan.jsx';
import { resumer } from '../bilan.js';

const alerte = (id, statut, minutes) => ({ id, patientId: 'p1', niveau: 'CRITIQUE', statut, creeLe: '2026-12-10T08:00:00Z',
  decision: minutes ? 'FAUSSE_ALERTE' : null, decisionLe: minutes ? new Date(Date.UTC(2026, 11, 10, 8, minutes)).toISOString() : null,
  transmiseGardeLe: null });

describe('Bilan de garde', () => {
  afterEach(() => { cleanup(); vi.unstubAllGlobals(); sessionStorage.clear(); });

  it('compte ce qui reste à faire et le délai médian', () => {
    const r = resumer([alerte('a', 'CLOTUREE', 2), alerte('b', 'DECIDEE', 10), alerte('c', 'OUVERTE', 0)]);
    expect(r).toMatchObject({ total: 3, ouvertes: 1, comptesRendus: 1, delaiMedian: 360 });
  });

  it('interroge les alertes depuis la période choisie', async () => {
    sessionStorage.setItem('medecin', JSON.stringify({ id: 'm1', role: 'REFERENT' }));
    const requetes = [];
    vi.stubGlobal('fetch', vi.fn(async (url, opts = {}) => {
      if (url === '/api/graphql') requetes.push(JSON.parse(opts.body).query);
      const corps = url === '/api/graphql' ? { data: { alertes: [alerte('a', 'CLOTUREE', 2)] } } : { id: 'p1', prenom: 'Hedi', nom: 'Mansour' };
      return { ok: true, status: 200, text: async () => JSON.stringify(corps) };
    }));
    render(<MemoryRouter><Bilan /></MemoryRouter>);
    expect(await screen.findByText('Hedi Mansour')).toBeInTheDocument();
    expect(requetes[0]).toContain('medecinId: "m1", depuis: "');
  });
});
