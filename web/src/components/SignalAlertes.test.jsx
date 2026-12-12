import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { act, cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import Layout from './Layout.jsx';

let ouvertes;
describe('Signal des alertes (WEB-03, WEB-17)', () => {
  beforeEach(() => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    ouvertes = [{ id: 'a1', patientId: 'p9', niveau: 'URGENT' }];
    sessionStorage.setItem('medecin', JSON.stringify({ id: 'm1', role: 'REFERENT' }));
    vi.stubGlobal('fetch', vi.fn(async (url, opts = {}) => {
      let corps = { id: 'p9', prenom: 'Hedi', nom: 'Mansour' };
      if (url === '/api/graphql') {
        corps = JSON.parse(opts.body).query.includes('signalOuvertes')
          ? { data: { signalOuvertes: ouvertes, signalDecidees: [{ id: 'd1' }, { id: 'd2' }] } }
          : { data: { recommandationsEnAttente: [] } };
      }
      return { ok: true, status: 200, text: async () => JSON.stringify(corps) };
    }));
  });
  afterEach(() => { cleanup(); vi.useRealTimers(); vi.unstubAllGlobals(); sessionStorage.clear(); });

  it("compteurs sur la barre, puis bandeau quand une alerte critique arrive (pas au premier chargement)", async () => {
    render(<MemoryRouter><Layout /></MemoryRouter>);
    expect(await screen.findByRole('link', { name: /2 comptes rendus à faire/ })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Alertes.*1 ouvertes/ })).toBeInTheDocument();
    expect(screen.queryByRole('alert')).toBeNull();
    ouvertes = [...ouvertes, { id: 'a2', patientId: 'p9', niveau: 'CRITIQUE' }];
    await act(async () => { await vi.advanceTimersByTimeAsync(5100); });
    expect(await screen.findByRole('alert')).toHaveTextContent('Nouvelle alerte critique : Hedi Mansour');
    expect(document.title).toBe('(2) Hôpital connecté');
  });
});
