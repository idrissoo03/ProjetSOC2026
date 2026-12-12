import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import Agenda from './Agenda.jsx';

const patients = {
  p1: { id: 'p1', prenom: 'Fatma', nom: 'Jaziri' },
  p3: { id: 'p3', prenom: 'Hedi', nom: 'Mansour' },
};
const urgente = { id: 'r1', patientId: 'p1', delaiMaxHeures: 24, forme: 'PRESENTIEL', motif: 'Saturation basse', creneauProposeDebut: '2026-12-10T09:00:00Z',
  statut: 'PROPOSEE', evaluation: { niveau: 'URGENT', scoreTotal: 6, explication: 'Score 6', horodatage: '2026-12-09T09:00:00Z' } };
const suivi = { ...urgente, id: 'r3', delaiMaxHeures: 168, motif: 'Suivi', evaluation: { ...urgente.evaluation, niveau: 'A_SURVEILLER' } };
const critique = { id: 'r2', patientId: 'p3', delaiMaxHeures: 0, forme: 'URGENCES', motif: 'Contact immédiat ou ambulance', creneauProposeDebut: null,
  statut: 'PROPOSEE', evaluation: { niveau: 'CRITIQUE', scoreTotal: 14, explication: 'Score 14 (Critique)', horodatage: '2026-12-09T09:05:00Z' } };

let appels;
function brancher({ liste = [urgente, suivi, critique], acceptation = { ok: true, status: 200, corps: {} } } = {}) {
  sessionStorage.setItem('medecin', JSON.stringify({ id: 'm1', role: 'REFERENT' }));
  appels = [];
  vi.stubGlobal('fetch', vi.fn(async (url, opts = {}) => {
    appels.push({ url, method: opts.method ?? 'GET', body: opts.body });
    let rep = { ok: true, status: 200, corps: {} };
    if (url === '/api/graphql') rep.corps = { data: { recommandationsEnAttente: liste } };
    else if (url.startsWith('/api/rendez-vous')) rep.corps = [];
    else if (url.startsWith('/api/patients/')) rep.corps = patients[url.split('/').pop()];
    else if (url.endsWith('/acceptation')) rep = acceptation;
    return { ok: rep.ok, status: rep.status, text: async () => JSON.stringify(rep.corps) };
  }));
}
const rendre = () => render(<MemoryRouter initialEntries={['/agenda']}><Agenda /></MemoryRouter>);
const colonne = () => screen.getByRole('complementary', { name: 'À planifier' });
const entree = (nom) => within(colonne()).findByRole('button', { name: new RegExp(nom) });
const acceptationEnvoyee = () => appels.find((a) => a.url === '/api/recommandations/r1/acceptation');

describe('À planifier (WEB-06)', () => {
  beforeEach(() => {
    Object.defineProperty(document, 'hidden', { value: false, configurable: true });
    vi.useFakeTimers({ shouldAdvanceTime: true, toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-12-09T09:30:00Z')); // mercredi 9 décembre, 10:30 à Tunis
  });
  afterEach(() => { cleanup(); vi.useRealTimers(); vi.unstubAllGlobals(); sessionStorage.clear(); });

  it('une entrée par patient, la plus grave en tête, avec son échéance', async () => {
    brancher();
    rendre();
    await entree('Fatma Jaziri');
    const lignes = within(colonne()).getAllByRole('listitem');
    expect(lignes).toHaveLength(2);
    expect(lignes[0]).toHaveTextContent('Hedi Mansour');
    expect(lignes[0]).toHaveTextContent('Contact immédiat ou ambulance');
    expect(lignes[1]).toHaveTextContent('Urgent');
    expect(lignes[1]).toHaveTextContent('À voir avant jeu. 10 à 10:00');
  });

  it('le créneau proposé apparaît en pointillés ; un clic sur ce bloc réserve', async () => {
    brancher();
    rendre();
    const user = userEvent.setup();
    await user.click(await entree('Fatma Jaziri'));
    const bloc = await screen.findByTitle(/Confirmer le rendez-vous du jeu. 10 à 10:00/);
    expect(bloc).toHaveClass('rdv--propose');
    expect(acceptationEnvoyee()).toBeUndefined(); // rien n'est réservé à l'ouverture
    await user.click(bloc);
    expect(JSON.parse(acceptationEnvoyee().body)).toEqual({ debut: '2026-12-10T09:00:00.000Z', forme: 'PRESENTIEL' });
    expect(await screen.findByRole('status')).toHaveTextContent('Rendez-vous créé');
  });

  it("un clic sur un autre créneau libre déplace le bloc sans réserver ; créneau occupé : l'entrée reste ouverte", async () => {
    brancher({ acceptation: { ok: false, status: 409, corps: { code: 'CRENEAU_OCCUPE', message: "Ce créneau vient d'être pris." } } });
    rendre();
    const user = userEvent.setup();
    await user.click(await entree('Fatma Jaziri'));
    await user.click(await screen.findByRole('button', { name: 'Choisir ven. 11 à 14:00' }));
    expect(acceptationEnvoyee()).toBeUndefined();
    expect(screen.getByLabelText('Date')).toHaveValue('2026-12-11');
    expect(screen.getByLabelText('Heure')).toHaveValue('14:00');
    expect(screen.getByText('Ce créneau dépasse le délai conseillé.')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Confirmer le rendez-vous' }));
    expect(await screen.findByRole('alert')).toHaveTextContent("Ce créneau vient d'être pris.");
    expect(screen.getByLabelText('Date')).toBeInTheDocument();
  });

  it("cas Critique : lien vers l'alerte, aucun créneau tant que le médecin n'en choisit pas", async () => {
    brancher();
    rendre();
    const user = userEvent.setup();
    await user.click(await entree('Hedi Mansour'));
    expect(screen.getByRole('link', { name: "Voir l'alerte" })).toHaveAttribute('href', '/alertes');
    expect(screen.getByRole('button', { name: 'Confirmer le rendez-vous' })).toBeDisabled();
    expect(document.querySelector('.rdv--propose')).toBeNull();
  });

  it('Refuser envoie le refus', async () => {
    brancher();
    rendre();
    const user = userEvent.setup();
    await user.click(await entree('Fatma Jaziri'));
    await user.click(screen.getByRole('button', { name: 'Refuser' }));
    await waitFor(() => expect(appels.some((a) => a.method === 'POST' && a.url === '/api/recommandations/r1/refus')).toBe(true));
  });

  it('état vide', async () => {
    brancher({ liste: [] });
    rendre();
    expect(await screen.findByText('Rien à planifier.')).toBeInTheDocument();
  });
});
