import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import CompteRenduForm from './CompteRenduForm.jsx';

const fiche = { antecedents: 'BPCO', allergies: '', traitements: [
  { id: 't1', medicament: 'Furosémide', dose: '40 mg', frequence: '1 fois par jour', debut: '2026-01-10', fin: null },
  { id: 't2', medicament: 'Salbutamol', dose: '100 µg', frequence: 'à la demande', debut: '2024-09-15', fin: null }] };

function brancher() {
  const envois = [];
  vi.stubGlobal('fetch', vi.fn(async (url, opts = {}) => {
    if (opts.method === 'POST') envois.push(JSON.parse(opts.body));
    return { ok: true, status: 200, text: async () => JSON.stringify(url === '/api/patients/p1' ? { ficheMedicale: fiche } : {}) };
  }));
  return envois;
}
const rendre = () => render(<CompteRenduForm alerteId="a1" patientId="p1" onCloture={() => {}} />);

describe('Compte rendu avec mise à jour de la fiche (WEB-16)', () => {
  afterEach(() => { cleanup(); vi.unstubAllGlobals(); });

  it("n'envoie que ce qui a changé : traitement modifié, traitement ajouté, allergies", async () => {
    const envois = brancher();
    rendre();
    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: 'Modifier la fiche médicale' }));
    const dose = await screen.findByLabelText('Dose du traitement 1');
    await user.clear(dose);
    await user.type(dose, '60 mg');
    await user.click(screen.getByRole('button', { name: 'Ajouter un traitement' }));
    await user.type(screen.getByLabelText('Médicament du nouveau traitement 1'), 'Paracétamol');
    await user.type(screen.getByLabelText('Allergies'), 'Latex');
    await user.type(screen.getByLabelText(/résumé des modifications/), 'Dose augmentée');
    expect(screen.getByRole('button', { name: 'Clôturer' })).toBeDisabled(); // nouveau traitement incomplet
    await user.type(screen.getByLabelText('Dose du nouveau traitement 1'), '1 g');
    await user.type(screen.getByLabelText('Fréquence du nouveau traitement 1'), 'si douleur');
    await user.click(screen.getByRole('button', { name: 'Clôturer' }));
    await waitFor(() => expect(envois).toHaveLength(1));
    expect(envois[0].allergies).toBe('Latex');
    expect(envois[0]).not.toHaveProperty('antecedents');
    expect(envois[0].traitements).toHaveLength(2);
    expect(envois[0].traitements[0]).toMatchObject({ id: 't1', dose: '60 mg', fin: null });
    expect(envois[0].traitements[1]).toMatchObject({ medicament: 'Paracétamol', frequence: 'si douleur' });
    expect(envois[0].traitements[1].debut).toMatch(/^\d{4}-\d{2}-\d{2}$/);
  });

  it('Arrêter pose une date de fin', async () => {
    const envois = brancher();
    rendre();
    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: 'Modifier la fiche médicale' }));
    await user.click((await screen.findAllByLabelText('Arrêter'))[1]);
    await user.type(screen.getByLabelText(/résumé des modifications/), 'Arrêt');
    await user.click(screen.getByRole('button', { name: 'Clôturer' }));
    await waitFor(() => expect(envois).toHaveLength(1));
    expect(envois[0].traitements).toEqual([expect.objectContaining({ id: 't2', fin: expect.stringMatching(/^\d{4}-/) })]);
  });
});
