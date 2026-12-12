import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import NiveauIndicateur from './NiveauIndicateur.jsx';
import ValeurVitale from './ValeurVitale.jsx';
import TempsRelatif, { formaterEcart } from './TempsRelatif.jsx';
import MessageErreur from './MessageErreur.jsx';
import Layout from './Layout.jsx';
import { classeLigne } from '../niveaux.js';

afterEach(() => { cleanup(); sessionStorage.clear(); });

describe('NiveauIndicateur', () => {
  it.each([
    ['CRITIQUE', 'Critique', 'niveau--critique'],
    ['URGENT', 'Urgent', 'niveau--urgent'],
    ['A_SURVEILLER', 'À surveiller', 'niveau--a-surveiller'],
    ['STABLE', 'Stable', 'niveau--stable'],
  ])('%s : couleur et mot (WEB-09)', (niveau, mot, classe) => {
    render(<NiveauIndicateur niveau={niveau} />);
    expect(screen.getByText(mot)).toHaveClass('niveau', classe);
  });
});

describe('classeLigne', () => {
  it('ajoute la teinte animée seulement à une ligne devenue critique', () => {
    expect(classeLigne('CRITIQUE', true)).toBe('ligne--critique ligne--devient-critique');
    expect(classeLigne('URGENT', true)).toBe('ligne--urgent');
    expect(classeLigne('A_SURVEILLER')).toBe('ligne--a-surveiller');
  });
});

describe('ValeurVitale', () => {
  it('nombre au format français, unité, couleur hors norme', () => {
    const { container } = render(<ValeurVitale valeur={39.2} unite="°C" horsNorme="URGENT" grande />);
    expect(screen.getByText('39,2')).toHaveClass('vitale__nombre');
    expect(screen.getByText('°C')).toBeInTheDocument();
    expect(container.firstChild).toHaveClass('vitale--urgent', 'vitale--grande');
  });

  it('valeur dans la norme : pas de couleur', () => {
    const { container } = render(<ValeurVitale valeur={72} unite="bpm" />);
    expect(container.firstChild.className).toBe('vitale');
  });

  it('valeur absente : tiret', () => {
    render(<ValeurVitale valeur={null} unite="%" />);
    expect(screen.getByText('–')).toBeInTheDocument();
  });
});

describe('TempsRelatif', () => {
  const t0 = Date.parse('2026-12-06T10:00:00Z');
  it.each([
    [12, 'il y a 12 s'],
    [180, 'il y a 3 min'],
    [7300, 'il y a 2 h'],
    [-45, 'dans 45 s'],
  ])('%i s -> %s', (ecart, texte) => {
    expect(formaterEcart(new Date(t0 - ecart * 1000), t0)).toBe(texte);
  });

  it("heure exacte de Tunis dans l'infobulle", () => {
    render(<TempsRelatif date="2026-12-06T10:15:00Z" />);
    const t = document.querySelector('time');
    expect(t).toHaveAttribute('datetime', '2026-12-06T10:15:00.000Z');
    expect(t.title).toContain('11:15:00');
  });
});

describe('MessageErreur', () => {
  it("affiche le message et l'identifiant de suivi", () => {
    const e = Object.assign(new Error('Le service Patients ne répond pas.'), { correlationId: 'abc-123', service: true });
    render(<MessageErreur erreur={e} />);
    expect(screen.getByRole('alert')).toHaveTextContent('Le service Patients ne répond pas.');
    expect(screen.getByRole('alert')).toHaveTextContent('Suivi : abc-123');
  });

  it("ne montre jamais un message technique du navigateur", () => {
    render(<MessageErreur erreur={new TypeError('r is not iterable')} />);
    expect(screen.getByRole('alert')).toHaveTextContent('Une erreur inattendue est survenue. Réessayez.');
    expect(screen.queryByText(/iterable/)).toBeNull();
  });
});

describe('Layout', () => {
  it('médecin de garde : seulement les alertes (GAT-07)', () => {
    sessionStorage.setItem('medecin', JSON.stringify({ prenom: 'Karim', nom: 'Trabelsi', role: 'GARDE' }));
    render(<MemoryRouter><Layout /></MemoryRouter>);
    expect(screen.getByRole('link', { name: 'Alertes' })).toBeInTheDocument();
    for (const lien of ['Tableau de bord', 'Agenda', 'Patients']) expect(screen.queryByRole('link', { name: lien })).toBeNull();
  });

  it('barre du haut, navigation, médecin, bandeau', () => {
    sessionStorage.setItem('medecin', JSON.stringify({ prenom: 'Amira', nom: 'Ben Salah', role: 'REFERENT' }));
    render(<MemoryRouter><Layout /></MemoryRouter>);
    for (const lien of ['Tableau de bord', 'Alertes', 'Agenda', 'Patients']) {
      expect(screen.getByRole('link', { name: lien })).toBeInTheDocument();
    }
    expect(screen.queryByRole('link', { name: 'Recommandations' })).toBeNull();
    expect(screen.getByText(/Dr Amira Ben Salah/)).toBeInTheDocument();
    expect(screen.getByText('Médecin référent')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Déconnexion' })).toBeInTheDocument();
    expect(screen.queryByText(/non validée médicalement/)).not.toBeInTheDocument();
  });
});

describe('Température', () => {
  it('garde toujours une décimale, les autres valeurs non (WEB-05)', () => {
    const { container } = render(<><ValeurVitale valeur={37} unite="°C" /><ValeurVitale valeur={80} unite="bpm" /></>);
    expect([...container.querySelectorAll('.vitale__nombre')].map((e) => e.textContent)).toEqual(['37,0', '80']);
  });
});
