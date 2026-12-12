import { describe, expect, it } from 'vitest';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

const css = readFileSync(resolve(__dirname, 'styles.css'), 'utf8');

// NFR-09 : chaque paire texte/fond de docs/design.md atteint 4,5:1, lue dans styles.css.
const jeton = (nom) => css.match(new RegExp(`--${nom}:\\s*(#[0-9a-f]{6})`, 'i'))[1];

function luminance(hex) {
  const [r, g, b] = [1, 3, 5].map((i) => {
    const c = parseInt(hex.slice(i, i + 2), 16) / 255;
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}
const contraste = (a, b) => {
  const [l1, l2] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (l1 + 0.05) / (l2 + 0.05);
};

const PAIRES = [
  ['encre', 'papier'], ['encre', 'surface'], ['encre', 'critique-teinte'],
  ['attenue', 'papier'], ['attenue', 'surface'], ['attenue', 'critique-teinte'],
  ['action', 'papier'], ['action', 'surface'], ['surface', 'action'],
  ['critique-texte', 'critique-fond'], ['urgent-texte', 'urgent-fond'],
  ['surveiller-texte', 'surveiller-fond'], ['stable-texte', 'papier'], ['stable-texte', 'critique-teinte'],
  ['hors-norme-critique', 'papier'], ['hors-norme-critique', 'critique-teinte'],
  ['hors-norme-urgent', 'papier'], ['hors-norme-surveiller', 'papier'],
];

describe('contraste (NFR-09)', () => {
  it.each(PAIRES)('%s sur %s >= 4,5:1', (texte, fond) => {
    expect(contraste(jeton(texte), jeton(fond))).toBeGreaterThanOrEqual(4.5);
  });
});
