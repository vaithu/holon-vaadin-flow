// One-off: reduces vaadin-shell-theme.css to Aura-derived tokens + type/surface utilities.
import fs from 'fs';

const f = 'core/src/main/resources/META-INF/resources/vaadin-shell-theme.css';
const src = fs.readFileSync(f, 'utf8');
const lines = src.split('\n');
const find = (re, from = 0) => {
  for (let i = from; i < lines.length; i++) if (re.test(lines[i])) return i;
  throw new Error('anchor not found: ' + re);
};
// header comment line that precedes a "N. TITLE" line
const start = (re) => find(re) - 1;

const s1b = start(/^\s+1b\. APP TOKENS/);
const s2 = start(/^\s+2\. APP LAYOUT/);
const s7 = start(/^\s+7\. TYPOGRAPHY/);
const s8 = start(/^\s+8\. MENU BAR/);
if (!(s1b < s2 && s2 < s7 && s7 < s8)) throw new Error('anchor order');

const head = fs.readFileSync('docs/aura-migration/shell-head.css', 'utf8');
let tokens = lines.slice(s1b, s2).join('\n');
const map = [
  [/--app-font-family:\s+var\(--font-body\);/, '--app-font-family:           var(--aura-font-family);'],
  [/--app-font-size-xs:\s+[^;]+;/, '--app-font-size-xs:          var(--aura-font-size-xs);'],
  [/--app-font-size-s:\s+[^;]+;/, '--app-font-size-s:           var(--aura-font-size-s);'],
  [/--app-font-size-m:\s+[^;]+;/, '--app-font-size-m:           var(--aura-font-size-m);'],
  [/--app-font-size-l:\s+[^;]+;/, '--app-font-size-l:           var(--aura-font-size-l);'],
  [/--app-font-size-xl:\s+[^;]+;/, '--app-font-size-xl:          var(--aura-font-size-xl);'],
  [/--app-primary-text-color:\s+var\(--brand-700\);/, '--app-primary-text-color:    var(--aura-accent-text-color);'],
];
for (const [re, to] of map) {
  if (!re.test(tokens)) throw new Error('token line missing: ' + re);
  tokens = tokens.replace(re, to);
}
const out = head + '\n' + tokens.replace(':root,\n[theme~="dark"] {', ':root,\n[theme~="dark"],\nvaadin-app-layout::part(content) {') + '\n' + lines.slice(s7, s8).join('\n') + '\n';
fs.writeFileSync(f, out, 'utf8');
console.log('lines', lines.length, '->', out.split('\n').length);
