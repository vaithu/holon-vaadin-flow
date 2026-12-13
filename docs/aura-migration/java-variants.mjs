// One-off: rewrite Lumo-named Vaadin theme variants to their theme-neutral constants.
import fs from 'node:fs';
import path from 'node:path';

const root = path.resolve(import.meta.dirname, '..', '..');
const MAP = {
  ButtonVariant: { SMALL: 'SMALL', LARGE: 'LARGE', TERTIARY: 'TERTIARY', TERTIARY_INLINE: 'TERTIARY', PRIMARY: 'PRIMARY', SUCCESS: 'SUCCESS', WARNING: 'WARNING', ERROR: 'ERROR' },
  NotificationVariant: { SUCCESS: 'SUCCESS', ERROR: 'ERROR', WARNING: 'WARNING', PRIMARY: 'INFO', CONTRAST: 'INFO' },
  AvatarVariant: { XSMALL: 'XSMALL', SMALL: 'SMALL', LARGE: 'LARGE', XLARGE: 'XLARGE' },
  AvatarGroupVariant: { XSMALL: 'XSMALL', SMALL: 'SMALL', LARGE: 'LARGE', XLARGE: 'XLARGE', REVERSE: 'REVERSE' },
  GridVariant: { NO_BORDER: 'NO_BORDER', NO_ROW_BORDERS: 'NO_ROW_BORDERS', ROW_STRIPES: 'ROW_STRIPES', COLUMN_BORDERS: 'COLUMN_BORDERS', WRAP_CELL_CONTENT: 'WRAP_CELL_CONTENT' },
  MenuBarVariant: { TERTIARY: 'TERTIARY', TERTIARY_INLINE: 'TERTIARY', SMALL: 'SMALL', LARGE: 'LARGE', PRIMARY: 'PRIMARY' },
  CardVariant: { HORIZONTAL: 'HORIZONTAL', OUTLINED: 'OUTLINED', ELEVATED: 'ELEVATED', STRETCH_MEDIA: 'STRETCH_MEDIA', COVER_MEDIA: 'COVER_MEDIA' },
  TextFieldVariant: { SMALL: 'SMALL', ALIGN_RIGHT: 'ALIGN_RIGHT', ALIGN_CENTER: 'ALIGN_CENTER' },
  TextAreaVariant: { SMALL: 'SMALL', ALIGN_RIGHT: 'ALIGN_RIGHT', ALIGN_CENTER: 'ALIGN_CENTER' },
  TabsVariant: { SMALL: 'SMALL', HIDE_SCROLL_BUTTONS: 'HIDE_SCROLL_BUTTONS', SHOW_SCROLL_BUTTONS: 'SHOW_SCROLL_BUTTONS' },
};
// No theme-neutral equivalent: Aura ignores these, so they are dropped.
const DROP = {
  ButtonVariant: ['ICON'], MenuBarVariant: ['ICON'], GridVariant: ['COMPACT'],
  CheckboxGroupVariant: ['VERTICAL'], RadioGroupVariant: ['VERTICAL'], TabSheetVariant: ['BORDERED'],
  TabsVariant: ['MINIMAL'], TabVariant: ['ICON_ON_TOP'],
};

function walk(dir, out = []) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    if (['node_modules', 'target', '.git', 'generated', 'screenshots'].includes(e.name)) continue;
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walk(p, out); else if (e.name.endsWith('.java')) out.push(p);
  }
  return out;
}

let changed = 0;
for (const f of walk(root)) {
  let s = fs.readFileSync(f, 'utf8');
  const o = s;
  for (const [cls, m] of Object.entries(MAP)) {
    for (const [from, to] of Object.entries(m)) {
      s = s.replace(new RegExp(`\\b${cls}\\.LUMO_${from}\\b`, 'g'), `${cls}.${to}`);
    }
  }
  for (const [cls, names] of Object.entries(DROP)) {
    for (const n of names) {
      const c = `${cls}\\.LUMO_${n}\\b`;
      s = s.replace(new RegExp(`,\\s*${c}`, 'g'), '');
      s = s.replace(new RegExp(`${c}\\s*,\\s*`, 'g'), '');
    }
  }
  if (s !== o) { fs.writeFileSync(f, s); changed++; }
}
console.log('files changed', changed);
