// One-off: let Aura style side-nav items/labels; menu.css keeps only structure (rail, search, footer, badge).
import fs from 'fs';

const f = 'iyen-core/src/main/resources/META-INF/resources/menu.css';
let s = fs.readFileSync(f, 'utf8');
const nl = s.includes('\r\n') ? '\r\n' : '\n';
s = s.replace(/\r\n/g, '\n');

const idx = (needle, from = 0) => {
  const i = s.indexOf(needle, from);
  if (i < 0) throw new Error('missing: ' + needle);
  return i;
};
const blockStart = (title, from = 0) => {
  const t = idx(title, from);
  return s.lastIndexOf('/* ---', t);
};

const a = blockStart('Group section label');
const b = blockStart('Collapsed state  (.sidenav-host--collapsed)');
if (!(a > 0 && b > a)) throw new Error('range');
s = s.slice(0, a) + s.slice(b);

const rep = (from, to) => {
  if (!s.includes(from)) throw new Error('missing: ' + from.slice(0, 60));
  s = s.replace(from, to);
};
rep(
  `    background     : var(--sidenav-bg, #ffffff);
    color          : var(--sidenav-item-color, #20252b);
    border-inline-end: 1px solid var(--sidenav-border, #e3e6e8);
    box-shadow     : var(--sidenav-shadow, none);
`,
  '',
);
rep(
  `    padding   : var(--sidenav-nav-padding, 12px 9px);
    --vaadin-side-nav-background: transparent;
`,
  '',
);
rep(
  `    border-top  : 1px solid var(--sidenav-border, var(--color-border, #dde0e5));
`,
  `    border-top  : 1px solid var(--vaadin-border-color-secondary);
`,
);
rep(`    color         : var(--sidenav-toggle-color, inherit);
`, '');
rep(
  `    background-color : var(--sidenav-toggle-hover-bg,
                       var(--sidenav-item-hover-bg, rgb(0 0 0 / 0.06)));
    color            : var(--sidenav-toggle-hover-color,
                       var(--sidenav-toggle-color, inherit));
`,
  `    background-color : var(--vaadin-background-container);
`,
);
rep(
  `    box-shadow: 0 0 0 2px var(--surface-0, #ffffff),
                0 0 0 4px var(--brand-500, #3b82f6) !important;
    outline: none !important;`,
  `    outline: 2px solid var(--vaadin-focus-ring-color);`,
);
rep(`var(--sidenav-badge-bg, var(--brand-500, #98a0a8))`, `var(--aura-accent-color)`);
rep(`var(--sidenav-badge-color, #ffffff)`, `var(--aura-accent-contrast-color)`);
fs.writeFileSync(f, s.replace(/\n/g, nl), 'utf8');
console.log('ok', s.split('\n').length);
