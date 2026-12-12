import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen, waitFor, fireEvent, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import Alertes from './Alertes.jsx';

const patient = { id: 'p1', nom: 'Mansour', prenom: 'Hedi', telephone: '+21650000003' };
const alerte = (statut, extra = {}) => ({
  id: statut === 'OUVERTE' ? 'a1' : 'a2', patientId: 'p1', niveau: 'CRITIQUE', niveauActuel: 'CRITIQUE', etatAmeliore: false,
  statut, creeLe: new Date(Date.now() - 20000).toISOString(), palier: 0, palierLe: null, transmiseGardeLe: null,
  pauseJusqua: null, decision: null, decisionLe: null, commentaire: null, ...extra,
});

let appels;
function brancher({ role = 'REFERENT', ouvertes = [alerte('OUVERTE')], decidees = [], apresDecision = null } = {}) {
  let decide = false;
  sessionStorage.setItem('medecin', JSON.stringify({ id: 'm1', role }));
  appels = [];
  vi.stubGlobal('fetch', vi.fn(async (url, opts = {}) => {
    appels.push({ url, method: opts.method ?? 'GET', body: opts.body });
    if (apresDecision && url.endsWith('/decision')) decide = true;
    let corps = {};
    if (url === '/api/graphql') {
      const q = JSON.parse(opts.body).query;
      corps = q.includes('ouvertes:')
        ? { data: decide ? apresDecision : { ouvertes, decidees } }
        : { data: Object.fromEntries([...q.matchAll(/(n\d+): notifications/g)].map(([, n]) => [n, [
          { id: `${n}-1`, type: 'ALERTE_MEDECIN', destinataire: 'MEDECIN', contenu: 'x', statut: 'ENVOYE', envoyeLe: new Date(Date.now() - 19000).toISOString() }]])) };
    } else if (url === '/api/escalade') corps = { critiqueMinutes: [1, 2] };
    else if (url === '/api/patients/p1') corps = patient;
    return { ok: true, status: 200, text: async () => JSON.stringify(corps) };
  }));
}
const rendre = (adresse = '/alertes') => render(<MemoryRouter initialEntries={[adresse]}><Alertes /></MemoryRouter>);

describe('Alertes', () => {
  beforeEach(() => Object.defineProperty(document, 'hidden', { value: false, configurable: true }));
  afterEach(() => { cleanup(); vi.unstubAllGlobals(); sessionStorage.clear(); });

  it('référent : interroge ses alertes avec son identifiant ; section avec patient, niveaux, piste, journal, actions', async () => {
    brancher();
    rendre();
    expect(await screen.findByText('Hedi Mansour')).toBeInTheDocument();
    const graphql = JSON.parse(appels.find((a) => a.url === '/api/graphql').body).query;
    expect(graphql).toContain('medecinId: "m1"');
    expect(screen.getByText('+21650000003')).toBeInTheDocument();
    expect(screen.getByText(/Créée/)).toHaveTextContent('il y a 20 s');
    expect(screen.getByText('Médecin prévenu')).toBeInTheDocument();
    expect(screen.getByText('Ambulance envoyée')).toBeInTheDocument();
    // à la création, aucune étape suivante n'est atteinte : aucun trait foncé
    expect(document.querySelectorAll('.piste__etape--trait')).toHaveLength(0);
    expect(screen.getByText(/Prochaine étape/)).toHaveTextContent(/dans \d+ s/);
    expect(screen.getByText("SMS d'alerte envoyé au médecin référent")).toBeInTheDocument();
    for (const nom of ['Appeler', 'Ambulance', 'Rendez-vous', 'Fausse alerte']) {
      expect(screen.getByRole('button', { name: nom })).toBeEnabled();
    }
    for (const nom of ['Appeler', 'Ambulance', 'Rendez-vous', 'Fausse alerte']) {
      expect(screen.getByRole('button', { name: nom })).toHaveClass('bouton');
      expect(screen.getByRole('button', { name: nom })).not.toHaveClass('bouton--secondaire');
    }
  });

  it("garde : n'envoie pas d'identifiant de médecin (le service ne renvoie que les alertes transmises)", async () => {
    brancher({ role: 'GARDE' });
    rendre();
    await screen.findByText('Hedi Mansour');
    expect(JSON.parse(appels.find((a) => a.url === '/api/graphql').body).query).not.toContain('medecinId:');
    expect(screen.getByRole('heading', { name: 'Alertes transmises' })).toBeInTheDocument();
  });

  it('escalade en pause : phrase de suspension avec l\'heure de reprise, sans compte à rebours', async () => {
    brancher({ ouvertes: [alerte('OUVERTE', { pauseJusqua: new Date(Date.now() + 240000).toISOString() })] });
    rendre();
    expect(await screen.findByText(/escalade suspendue jusqu'à/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Appeler' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Ambulance' })).toBeEnabled();
    expect(screen.queryByText(/Prochaine étape/)).not.toBeInTheDocument();
  });

  it("Historique ouvre à droite les autres alertes du patient ; Fermer le referme (WEB-05)", async () => {
    brancher();
    rendre();
    await screen.findByText('Hedi Mansour');
    const fetchInitial = globalThis.fetch;
    vi.stubGlobal('fetch', vi.fn(async (url, opts = {}) => {
      if (url === '/api/graphql' && JSON.parse(opts.body).query.includes('patientId: "p1"')) {
        const ancienne = { niveau: 'URGENT', statut: 'CLOTUREE', creeLe: '2026-12-01T10:00:00Z', decision: 'FAUSSE_ALERTE', decisionLe: null };
        return { ok: true, status: 200, text: async () => JSON.stringify({ data: { alertes: [{ ...ancienne, id: 'a0' }, { ...ancienne, id: 'a1' }] } }) };
      }
      return fetchInitial(url, opts);
    }));
    fireEvent.click(screen.getByRole('button', { name: 'Historique' }));
    const panneau = screen.getByRole('complementary', { name: 'Historique des alertes' });
    expect(await within(panneau).findByRole('button', { name: /Fausse alerte/ })).toBeInTheDocument();
    expect(within(panneau).getAllByRole('listitem')).toHaveLength(1); // l'alerte affichée n'est pas répétée
    fireEvent.click(within(panneau).getByRole('button', { name: 'Fermer' }));
    expect(screen.queryByRole('complementary')).toBeNull();
  });

  it('alerte escaladée : « Non traitée », ambulance déjà envoyée et bouton de confirmation (WEB-10)', async () => {
    brancher({ ouvertes: [alerte('OUVERTE', { palier: 2 })] });
    const base = fetch;
    vi.stubGlobal('fetch', vi.fn(async (url, opts) => (url === '/api/graphql' && JSON.parse(opts.body).query.includes('n0: notifications')
      ? { ok: true, status: 200, text: async () => JSON.stringify({ data: { n0: [{ id: 'x', type: 'AMBULANCE', destinataire: 'MEDECIN', contenu: 'Ambulance', statut: 'ENVOYE', envoyeLe: new Date().toISOString() }] } }) }
      : base(url, opts))));
    rendre();
    expect(await screen.findByText('Non traitée')).toBeInTheDocument();
    expect(screen.getByText(/Ambulance déjà envoyée à/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: "Confirmer l'ambulance" })).toBeEnabled();
  });

  it('état amélioré : mention grisée', async () => {
    brancher({ ouvertes: [alerte('OUVERTE', { niveauActuel: 'URGENT', etatAmeliore: true })] });
    rendre();
    expect(await screen.findByText('État amélioré')).toHaveClass('attenue');
  });

  it('décision : POST puis le formulaire de compte rendu apparaît sous l\'alerte, Clôturer désactivé tant que rien n\'est rempli', async () => {
    const decidee = alerte('DECIDEE', { id: 'a1', decision: 'FAUSSE_ALERTE', decisionLe: new Date().toISOString() });
    brancher({ apresDecision: { ouvertes: [], decidees: [decidee] } });
    rendre();
    const user = userEvent.setup();
    await user.click(await screen.findByRole('button', { name: 'Fausse alerte' }));
    expect(appels.some((a) => a.method === 'POST' && a.url === '/api/alertes/a1/decision' && a.body === '{"decision":"FAUSSE_ALERTE"}')).toBe(true);
    // l'alerte décidée reste dans « Ouvertes », avec son compte rendu sous elle
    const cloturer = await screen.findByRole('button', { name: 'Clôturer' });
    expect(screen.queryByRole('button', { name: 'Fausse alerte' })).not.toBeInTheDocument();
    expect(cloturer).toBeDisabled();
    await user.click(screen.getByLabelText('Aucun changement'));
    expect(cloturer).toBeEnabled();
    await user.click(cloturer);
    await waitFor(() => expect(appels.some((a) => a.url === '/api/alertes/a1/compte-rendu' && a.body === '{"aucunChangement":true}')).toBe(true));
  });

  it('Rendez-vous ouvre le panneau sans rien décider ; Annuler le referme', async () => {
    brancher();
    rendre();
    const user = userEvent.setup();
    await user.click(await screen.findByRole('button', { name: 'Rendez-vous' }));
    expect(screen.getByRole('button', { name: 'Planifier le rendez-vous' })).toBeInTheDocument();
    expect(screen.getByLabelText('Forme')).toHaveValue('URGENCES');
    expect(screen.getByLabelText('Motif').value).toMatch(/^Alerte critique du /);
    expect(appels.some((a) => a.method === 'POST' && a.url.startsWith('/api/alertes/'))).toBe(false);
    await user.click(screen.getByRole('button', { name: 'Annuler' }));
    expect(screen.queryByRole('button', { name: 'Planifier le rendez-vous' })).toBeNull();
  });

  it('créneau pris : le message reste dans le panneau ouvert et rien ne change', async () => {
    brancher();
    const base = fetch;
    vi.stubGlobal('fetch', vi.fn(async (url, opts) => {
      if (url.endsWith('/creneau')) return { ok: true, status: 200, text: async () => JSON.stringify({ creneau: { debut: '2099-12-09T15:20:00Z' } }) };
      if (url.endsWith('/rendez-vous')) {
        return { ok: false, status: 409, text: async () => JSON.stringify({ code: 'CRENEAU_OCCUPE', message: "Ce créneau vient d'être pris." }) };
      }
      return base(url, opts);
    }));
    rendre();
    const user = userEvent.setup();
    await user.click(await screen.findByRole('button', { name: 'Rendez-vous' }));
    const planifier = screen.getByRole('button', { name: 'Planifier le rendez-vous' });
    await waitFor(() => expect(planifier).toBeEnabled()); // premier créneau présélectionné
    expect(screen.getByLabelText('Heure')).toHaveValue('16:20');
    await user.click(planifier);
    expect(await screen.findByText("Ce créneau vient d'être pris.")).toBeInTheDocument();
    expect(planifier).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Fausse alerte' })).toBeInTheDocument();
  });

  it('état vide', async () => {
    brancher({ ouvertes: [] });
    rendre();
    expect(await screen.findByText('Aucune alerte ouverte.')).toBeInTheDocument();
  });
});
