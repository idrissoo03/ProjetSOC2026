import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { appel } from './api.js';

function reponse(statut, corps) {
  return { ok: statut >= 200 && statut < 300, status: statut, text: async () => (corps === undefined ? '' : JSON.stringify(corps)) };
}

describe('appel', () => {
  let assign;
  beforeEach(() => {
    sessionStorage.clear();
    assign = vi.fn();
    vi.stubGlobal('location', { pathname: '/alertes', assign });
  });
  afterEach(() => vi.unstubAllGlobals());

  it('ajoute le jeton Bearer et envoie le corps en JSON', async () => {
    sessionStorage.setItem('jeton', 'abc');
    const f = vi.fn().mockResolvedValue(reponse(200, { ok: 1 }));
    vi.stubGlobal('fetch', f);
    const r = await appel('/patients', { method: 'POST', corps: { nom: 'Gharbi' } });
    expect(r).toEqual({ ok: 1 });
    const [url, opts] = f.mock.calls[0];
    expect(url).toBe('/api/patients');
    expect(opts.headers.Authorization).toBe('Bearer abc');
    expect(opts.headers['Content-Type']).toBe('application/json');
    expect(opts.body).toBe('{"nom":"Gharbi"}');
  });

  it("n'envoie pas d'en-tête Authorization sans jeton", async () => {
    const f = vi.fn().mockResolvedValue(reponse(204));
    vi.stubGlobal('fetch', f);
    expect(await appel('/patients')).toBeNull();
    expect(f.mock.calls[0][1].headers.Authorization).toBeUndefined();
  });

  it('lève le message du format commun', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      reponse(409, { code: 'CRENEAU_OCCUPE', message: 'Le créneau est déjà pris.', correlationId: 'c-1' })));
    await expect(appel('/rendez-vous', { method: 'POST', corps: {} })).rejects.toMatchObject({
      message: 'Le créneau est déjà pris.', code: 'CRENEAU_OCCUPE', correlationId: 'c-1', statut: 409,
    });
  });

  it('sur 401, ferme la session et renvoie à /connexion', async () => {
    sessionStorage.setItem('jeton', 'expire');
    sessionStorage.setItem('medecin', '{}');
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(reponse(401, { code: 'NON_AUTHENTIFIE', message: 'Jeton expiré.' })));
    await expect(appel('/alertes')).rejects.toThrow('Jeton expiré.');
    expect(sessionStorage.getItem('jeton')).toBeNull();
    expect(sessionStorage.getItem('medecin')).toBeNull();
    expect(assign).toHaveBeenCalledWith('/connexion');
  });

  it('un 401 de la connexion ne redirige pas : le message est affiché', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      reponse(401, { code: 'NON_AUTHENTIFIE', message: 'Identifiant ou mot de passe incorrect.' })));
    await expect(appel('/connexion', { method: 'POST', corps: {} })).rejects.toThrow('Identifiant ou mot de passe incorrect.');
    expect(assign).not.toHaveBeenCalled();
  });

  it('Gateway injoignable : message en français', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')));
    await expect(appel('/patients')).rejects.toThrow('La Gateway ne répond pas. Vérifiez la connexion.');
  });
});
