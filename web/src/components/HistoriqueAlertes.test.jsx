import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import HistoriqueAlertes from './HistoriqueAlertes.jsx';

const alerte = (i, extra = {}) => ({ id: `a${i}`, niveau: 'CRITIQUE', statut: 'CLOTUREE', creeLe: '2026-12-08T17:34:00Z',
  decision: 'RENDEZ_VOUS_PLANIFIE', decisionLe: '2026-12-08T17:36:00Z', ...extra });

function brancher() {
  const requetes = [];
  vi.stubGlobal('fetch', vi.fn(async (url, opts) => {
    requetes.push(JSON.parse(opts.body).query);
    const corps = { data: {
      alerte: { commentaire: 'Rendez-vous le 9 décembre à 10:00, Urgences', evaluation: { explication: 'Score 14 (Critique)' },
        compteRendu: { aucunChangement: false, resume: 'Oxygène ajusté' } },
      notifications: [{ id: 'n1', type: 'APPEL_LANCE', destinataire: 'PATIENT', contenu: 'Appel', statut: 'ENVOYEE', envoyeLe: '2026-12-08T17:35:00Z' }],
    } };
    return { ok: true, status: 200, text: async () => JSON.stringify(corps) };
  }));
  return requetes;
}
const rendre = (alertes) => render(<MemoryRouter><HistoriqueAlertes alertes={alertes} /></MemoryRouter>);

describe("Historique des alertes d'un patient", () => {
  afterEach(() => { cleanup(); vi.unstubAllGlobals(); });

  it('un clic ouvre sous la ligne le score, le journal, la décision et le compte rendu ; un second le referme', async () => {
    const requetes = brancher();
    rendre([alerte(1)]);
    const user = userEvent.setup();
    const ligne = screen.getByRole('button', { name: /Clôturée/ });
    expect(requetes).toHaveLength(0); // rien n'est lu avant l'ouverture
    await user.click(ligne);
    expect(await screen.findByText('Score 14 (Critique)')).toBeInTheDocument();
    expect(screen.getByRole('list', { name: 'Journal' })).toBeInTheDocument();
    expect(screen.getByText('Rendez-vous le 9 décembre à 10:00, Urgences')).toBeInTheDocument();
    expect(screen.getByText('Oxygène ajusté')).toBeInTheDocument();
    expect(requetes[0]).toContain('alerte(id: "a1")');
    await user.click(ligne);
    expect(screen.queryByText('Oxygène ajusté')).toBeNull();
  });

  it('cinq alertes, puis toutes sur demande', async () => {
    rendre(Array.from({ length: 7 }, (_, i) => alerte(i)));
    const user = userEvent.setup();
    expect(screen.getAllByRole('listitem')).toHaveLength(5);
    await user.click(screen.getByRole('button', { name: 'Voir les 7 alertes' }));
    expect(screen.getAllByRole('listitem')).toHaveLength(7);
  });
});
