import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import Agenda from './Agenda.jsx';

const rdv = (id, debut, fin, extra = {}) => ({ id, medecinId: 'm1', patientId: 'p1', debut, fin, forme: 'PRESENTIEL', motif: 'Contrôle', urgence: false, statut: 'PLANIFIE', ...extra });
let appels;

function brancher(liste) {
  sessionStorage.setItem('medecin', JSON.stringify({ id: 'm1', role: 'REFERENT' }));
  appels = [];
  vi.stubGlobal('fetch', vi.fn(async (url) => {
    appels.push(url);
    const corps = url.startsWith('/api/rendez-vous') ? liste : { id: 'p1', prenom: 'Fatma', nom: 'Jaziri' };
    return { ok: true, status: 200, text: async () => JSON.stringify(corps) };
  }));
}
const rendre = (adresse = '/agenda') => render(<MemoryRouter initialEntries={[adresse]}><Agenda /></MemoryRouter>);

describe('Agenda', () => {
  beforeEach(() => {
    Object.defineProperty(document, 'hidden', { value: false, configurable: true });
    vi.useFakeTimers({ shouldAdvanceTime: true, toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-12-09T09:30:00Z')); // mercredi 9 décembre, 10:30 à Tunis
  });
  afterEach(() => { cleanup(); vi.useRealTimers(); vi.unstubAllGlobals(); sessionStorage.clear(); });

  it('cinq colonnes du lundi au vendredi, aujourd\'hui marqué, heures de 08:00 à 17:00', async () => {
    brancher([]);
    rendre();
    expect(await screen.findByText('Aucun rendez-vous cette semaine.')).toBeInTheDocument();
    const jours = [...document.querySelectorAll('.agenda__jour')];
    expect(jours).toHaveLength(5);
    expect(jours.map((j) => j.textContent)).toEqual(['lun. 7', 'mar. 8', 'mer. 9', 'jeu. 10', 'ven. 11']);
    expect(jours.filter((j) => j.classList.contains('agenda__jour--aujourdhui')).map((j) => j.textContent)).toEqual(['mer. 9']);
    expect(document.querySelectorAll('.agenda__trait')).toHaveLength(10);
    expect(screen.getByText('08:00')).toBeInTheDocument();
    expect(screen.getByText('17:00')).toBeInTheDocument();
    // semaine demandée au service en heure de Tunis : lundi 00:00 (dimanche 23:00 UTC) à samedi 00:00
    expect(appels[0]).toContain(encodeURIComponent('2026-12-06T23:00:00.000Z'));
    expect(appels[0]).toContain(encodeURIComponent('2026-12-11T23:00:00.000Z'));
  });

  it('un rendez-vous est un bloc placé à son heure, avec heure en mono, patient et forme ; les annulés sont masqués', async () => {
    brancher([
      rdv('a', '2026-12-09T09:00:00Z', '2026-12-09T09:20:00Z'), // 10:00 à Tunis
      rdv('b', '2026-12-10T08:00:00Z', '2026-12-10T08:20:00Z', { statut: 'ANNULE' }),
    ]);
    rendre();
    const bloc = await screen.findByText('F. Jaziri', { exact: false });
    const rdvBloc = bloc.closest('.rdv');
    expect(document.querySelectorAll('.rdv')).toHaveLength(1);
    expect(rdvBloc.querySelector('.chiffres')).toHaveTextContent('10:00');
    expect(rdvBloc).toHaveTextContent('Présentiel');
    expect(rdvBloc.style.top).toBe('120px'); // 2 h après 08:00, 1 px par minute
    expect(rdvBloc.style.height).toBe('19px');
    expect(rdvBloc.closest('.agenda__colonne')).toBe(document.querySelectorAll('.agenda__colonne')[2]); // mercredi
    expect(rdvBloc.title).toContain('Contrôle');
    expect(rdvBloc.title).toContain('Fatma Jaziri'); // nom complet dans l'infobulle
  });

  it('les créneaux 16:20 et 16:40 sont ombrés et nommés « Urgence »', async () => {
    brancher([]);
    rendre();
    await screen.findByText('Aucun rendez-vous cette semaine.');
    const bandes = document.querySelectorAll('.agenda__urgence');
    expect(bandes).toHaveLength(5);
    expect(bandes[0]).toHaveTextContent('Urgence');
    expect(bandes[0].style.top).toBe('500px'); // 16:20
    expect(bandes[0].style.height).toBe('40px'); // jusqu'à 17:00
  });

  it('semaine précédente et suivante, et retour à la semaine courante ; ni déplacer ni annuler', async () => {
    brancher([]);
    rendre('/agenda?semaine=2026-12-14');
    await screen.findByText('Aucun rendez-vous cette semaine.');
    expect(screen.getByRole('link', { name: 'Semaine précédente' })).toHaveAttribute('href', '/agenda?semaine=2026-12-07');
    expect(screen.getByRole('link', { name: 'Semaine suivante' })).toHaveAttribute('href', '/agenda?semaine=2026-12-21');
    expect(screen.getByRole('link', { name: 'Cette semaine' })).toHaveAttribute('href', '/agenda');
    expect(document.querySelector('.agenda__jour--aujourdhui')).toBeNull(); // pas la semaine d'aujourd'hui
    expect(screen.queryByRole('button', { name: /déplacer|annuler/i })).not.toBeInTheDocument();
  });

  it('un clic ouvre le détail à droite ; Échap et Fermer le referment', async () => {
    brancher([rdv('a', '2026-12-09T09:00:00Z', '2026-12-09T09:20:00Z')]);
    rendre();
    const bloc = (await screen.findByText('F. Jaziri', { exact: false })).closest('.rdv');
    fireEvent.click(bloc);
    const panneau = screen.getByRole('complementary', { name: 'Détail du rendez-vous' });
    expect(bloc).toHaveClass('rdv--choisi');
    expect(panneau.querySelector('h2 a')).toHaveAttribute('href', '/patients/p1');
    expect(panneau).toHaveTextContent('Contrôle');
    expect(panneau).toHaveTextContent('Planifié');
    expect(panneau).toHaveTextContent('10:00 à 10:20');
    fireEvent.keyDown(document, { key: 'Escape' });
    expect(screen.queryByRole('complementary', { name: 'Détail du rendez-vous' })).toBeNull();
    fireEvent.click(bloc);
    fireEvent.click(screen.getByRole('button', { name: 'Fermer' }));
    expect(screen.queryByRole('complementary', { name: 'Détail du rendez-vous' })).toBeNull();
  });

  it('un rendez-vous à venir se déplace ou s\'annule avec un motif ; un rendez-vous passé non (WEB-07)', async () => {
    brancher([rdv('futur', '2026-12-10T09:00:00Z', '2026-12-10T09:20:00Z'), rdv('passe', '2026-12-08T09:00:00Z', '2026-12-08T09:20:00Z')]);
    const envois = [];
    const base = fetch;
    vi.stubGlobal('fetch', vi.fn(async (url, opts = {}) => {
      if (opts.method === 'POST' && url.startsWith('/api/rendez-vous/')) {
        envois.push([url, JSON.parse(opts.body)]);
        return { ok: true, status: 200, text: async () => JSON.stringify(rdv('futur', '2026-12-10T09:00:00Z', '2026-12-10T09:20:00Z', { statut: 'ANNULE' })) };
      }
      return base(url, opts);
    }));
    rendre();
    await screen.findAllByText('F. Jaziri', { exact: false });
    const [passe, futur] = document.querySelectorAll('.rdv');
    fireEvent.click(passe);
    expect(screen.queryByRole('button', { name: 'Déplacer' })).toBeNull();
    fireEvent.click(futur);
    fireEvent.click(screen.getByRole('button', { name: 'Annuler le rendez-vous' }));
    expect(screen.getByRole('button', { name: "Confirmer l'annulation" })).toBeDisabled();
    fireEvent.change(screen.getByLabelText("Motif de l'annulation"), { target: { value: 'Patient hospitalisé' } });
    fireEvent.click(screen.getByRole('button', { name: "Confirmer l'annulation" }));
    expect(await screen.findByText('Rendez-vous annulé.')).toBeInTheDocument();
    expect(envois).toEqual([['/api/rendez-vous/futur/annulation', { motif: 'Patient hospitalisé' }]]);
  });

  it('les rendez-vous passés sont atténués ; le libellé Urgence disparaît quand la zone est prise', async () => {
    brancher([
      rdv('passe', '2026-12-09T08:00:00Z', '2026-12-09T08:20:00Z'),
      rdv('urgence', '2026-12-10T15:40:00Z', '2026-12-10T16:00:00Z', { forme: 'URGENCES' }), // 16:40 à Tunis
    ]);
    rendre();
    await screen.findAllByText('F. Jaziri', { exact: false });
    const [passe, futur] = document.querySelectorAll('.rdv');
    expect(passe).toHaveClass('rdv--passe');
    expect(futur).not.toHaveClass('rdv--passe');
    const zones = [...document.querySelectorAll('.agenda__urgence')].map((z) => z.textContent);
    expect(zones).toEqual(['Urgence', 'Urgence', 'Urgence', '', 'Urgence']);
  });
});
