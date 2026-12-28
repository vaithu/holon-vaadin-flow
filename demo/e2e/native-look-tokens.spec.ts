import { expect, test } from '@playwright/test';
import * as fs from 'fs';
import * as path from 'path';
import * as url from 'url';

/**
 * Rules for the native-look stylesheets, checked from disk (no browser):
 *
 *  1. Colours come from the brand layer. No colour literal anywhere (hex, rgb, rgba, hsl, hsla, named colours),
 *     not even in a --native-* token declaration or a var() fallback. The brand-*.css files own every colour,
 *     dark values included.
 *  2. Platform sizes are --native-* tokens: no px literal in font-size, border-radius or height declarations
 *     (0, 1px/2px hairlines, 50% and pill radii are allowed). Regions between "native-lint:off" and
 *     "native-lint:on" are exempt from this size rule only (demo-only rules).
 */

const HERE = path.dirname(url.fileURLToPath(import.meta.url));
const RESOURCES = path.resolve(HERE, '../../');
const FILES = [
  'core/src/main/resources/META-INF/resources/native-look.css',
  'iyen-core/src/main/resources/META-INF/resources/entity-detail.css',
  'iyen-core/src/main/resources/META-INF/resources/bottom-tab-bar.css',
  'iyen-core/src/main/resources/META-INF/resources/sheet.css',
];

const COLOUR_LITERAL = /#[0-9a-fA-F]{3,8}\b|\brgba?\(|\bhsla?\(|\bhwb\(|\b(?:lab|lch|oklab|oklch)\(/;
const NAMED_COLOUR =
  /:\s*[^;{}]*\b(?:white|black|red|green|blue|yellow|orange|purple|pink|gray|grey|silver|navy|teal|maroon|olive|lime|aqua|fuchsia)\b/i;

interface Line {
  no: number;
  raw: string;
  code: string;
  exempt: boolean;
}

/** The file as code lines: comments stripped, with the native-lint exemption flag. */
function codeLines(file: string): Line[] {
  const out: Line[] = [];
  let exempt = false;
  let inComment = false;
  fs.readFileSync(path.resolve(RESOURCES, file), 'utf8')
    .split(/\r?\n/)
    .forEach((raw, index) => {
      if (raw.includes('native-lint:off')) {
        exempt = true;
      }
      if (raw.includes('native-lint:on')) {
        exempt = false;
        return;
      }
      let line = raw;
      if (inComment) {
        const end = line.indexOf('*/');
        if (end < 0) {
          return;
        }
        line = line.slice(end + 2);
        inComment = false;
      }
      line = line.replace(/\/\*.*?\*\//g, '');
      const open = line.indexOf('/*');
      if (open >= 0) {
        line = line.slice(0, open);
        inComment = true;
      }
      out.push({ no: index + 1, raw, code: line, exempt });
    });
  return out;
}

test('colours come from the brand layer: no colour literals', () => {
  const found: string[] = [];
  for (const file of FILES) {
    for (const line of codeLines(file)) {
      const where = `${path.basename(file)}:${line.no}: ${line.raw.trim()}`;
      if (COLOUR_LITERAL.test(line.code) || NAMED_COLOUR.test(line.code)) {
        found.push(`${where}  -> colour literal, use a brand token (--brand-*, --surface-*, --text-*, --zinc-*, --ok/--err/--warn)`);
      }
    }
  }
  expect(found, 'colours that do not come from the brand files').toEqual([]);
});

test('sizes are --native-* tokens: no px literals in font-size, border-radius or height', () => {
  const found: string[] = [];
  for (const line of codeLines(FILES[0])) {
    if (line.exempt || /^\s*@media\b/.test(line.code) || !line.code.includes(':') || /^\s*--native-/.test(line.code)) {
      continue;
    }
    const code = line.code.replace(/var\(\s*--[\w-]+\s*,[^)]*\)/g, 'var()');
    const px = code.match(/\b(font-size|border-radius|min-height|height)\s*:\s*(\d+(?:\.\d+)?)px\b/);
    if (px && Number(px[2]) > 2 && Number(px[2]) < 999) {
      found.push(`native-look.css:${line.no}: ${line.raw.trim()}  -> ${px[1]} in px, use a --native-* token`);
    }
  }
  expect(found, 'size literals outside the token blocks').toEqual([]);
});
