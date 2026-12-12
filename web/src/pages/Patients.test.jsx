import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import Patients from './Patients.jsx';

const liste = { elements: [{ id: 'p1', nom: 'Gharbi', prenom: 'Mohamed', dateNaissance: '1948-03-14', telephone: '+21650000001', capteurId: 'CAPT-001', medecinId: 'm1', actif: true }], page: 0, taille: 20, total: 1 };
let appels;

function brancher(reponses = {}) {
  sessionStorage.setItem('medecin', JSON.stringify({ id: 'm1', role: 'REFERENT' }));
  appels = [];
  vi.stubGlobal('fetch', vi.fn(async (url, opts = {}) => {
    appels.push(`${opts.method ?? 'GET'} ${url}`);
    const r = reponses[`${opts.method ?? 'GET'} ${url.split('?')[0]}`];
    if (r) return { ok: r.status < 400, status: r.status, text: async () => JSON.stringify(r.corps) };
    return { ok: true, status: 200, text: async () => JSON.stringify(liste) };
  }));
}
const rendre = () => render(<MemoryRouter><Patients /></MemoryRouter>);

describe('Patients', () => {
  beforeEach(() => Object.defineProperty(document, 'hidden', { value: false, configurable: true }));
  afterEach(() => { cleanup(); vi.unstubAllGlobals(); sessionStorage.clear(); });

  it('affiche la liste et cherche par nom', async () => {
    brancher();
    rendre();
    expect(await screen.findByText('Mohamed Gharbi')).toBeInTheDocument();
    await userEvent.type(screen.getByPlaceholderText('Rechercher par nom'), 'gh');
    await waitFor(() => expect(appels.some((a) => a.includes('q=gh'))).toBe(true));
  });

  it('montre CAPTEUR_DEJA_UTILISE sous le champ du capteur et garde le formulaire ouvert', async () => {
    brancher({ 'POST /api/patients': { status: 409, corps: { code: 'CAPTEUR_DEJA_UTILISE', message: 'Le capteur CAPT-001 est déjà attribué à un autre patient.', details: [], correlationId: 'c', horodatage: 'x' } } });
    rendre();
    await userEvent.click(await screen.findByText('Ajouter un patient'));
    const champs = document.querySelectorAll('.formulaire-patient input');
    const valeurs = ['Test', 'Essai', '1970-01-01', '+21650000999', '1 rue du Test', 'CAPT-001'];
    for (let i = 0; i < 6; i += 1) await userEvent.type(champs[i], valeurs[i]);
    await userEvent.click(screen.getByText('Enregistrer'));
    const alerte = await screen.findByRole('alert');
    expect(alerte).toHaveTextContent('déjà attribué');
    expect(alerte.closest('.champ-ligne--erreur')).not.toBeNull();
    expect(screen.getByText('Enregistrer')).toBeInTheDocument();
  });

  it('retire du suivi après une ligne de confirmation, sans fenêtre modale', async () => {
    brancher({ 'DELETE /api/patients/p1': { status: 204, corps: null } });
    rendre();
    await userEvent.click(await screen.findByText('Retirer du suivi'));
    expect(screen.getByText(/Sa fiche, ses mesures et ses alertes restent consultables/)).toBeInTheDocument();
    expect(document.querySelector('dialog, [role=dialog]')).toBeNull();
    expect(appels.some((a) => a.startsWith('DELETE'))).toBe(false);
    await userEvent.click(screen.getByText('Retirer du suivi'));
    await waitFor(() => expect(appels).toContain('DELETE /api/patients/p1'));
  });

  it('cache ajout, modification et retrait au médecin de garde', async () => {
    brancher();
    sessionStorage.setItem('medecin', JSON.stringify({ id: 'g1', role: 'GARDE' }));
    rendre();
    await screen.findByText('Mohamed Gharbi');
    expect(screen.queryByText('Ajouter un patient')).toBeNull();
    expect(screen.queryByText('Modifier')).toBeNull();
  });
});
