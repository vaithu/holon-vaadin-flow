// Reusable CSS usage audit. Run from repo root: node docs/aura-migration/audit-css.mjs
// Writes docs/aura-migration/css-audit-table.md and css-audit.json.
//
// Heuristics:
//  - A class selector is "used" if its name appears literally in any Java/HTML/JS/TS source.
//  - "dynamic" if only its prefix (up to the last '-') appears, i.e. probably built by concatenation.
//  - A rule is "used" if at least one selector in its list has all classes used/dynamic (or has no class at all).
//  - Rules with no class (tag, :root, ::part, attribute selectors) are treated as used (structural).
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const SKIP = /[\\/](node_modules|target|test-results|playwright-report|\.git|\.vaadin|\.idea|generated|tasks|dev-bundle)[\\/]/;

function walk(dir, out = []) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (SKIP.test(p + path.sep)) continue;
    if (e.isDirectory()) walk(p, out);
    else out.push(p);
  }
  return out;
}

const all = walk(root);
const cssFiles = all.filter((f) => f.endsWith('.css') && !/[\\/]docs[\\/]/.test(f));
const srcFiles = all.filter((f) => /\.(java|html|js|ts|tsx|jsx|properties|xml)$/.test(f) && !/[\\/]e2e[\\/]/.test(f) && !/package-lock/.test(f));
const texts = new Map();
let corpus = '';
for (const f of srcFiles) {
  const t = fs.readFileSync(f, 'utf8');
  texts.set(f, t);
  corpus += '\n' + t;
}

const stripComments = (s) => s.replace(/\/\*[\s\S]*?\*\//g, '');

function parseRules(css) {
  const rules = [];
  const src = stripComments(css);
  let i = 0;
  const parseBlock = (end) => {
    while (i < end) {
      const open = src.indexOf('{', i);
      if (open === -1 || open >= end) break;
      const semi = src.indexOf(';', i);
      if (semi !== -1 && semi < open && src.slice(i, semi).trim().startsWith('@')) {
        i = semi + 1;
        continue;
      }
      const prelude = src.slice(i, open).trim();
      let depth = 1;
      let j = open + 1;
      while (j < src.length && depth > 0) {
        if (src[j] === '{') depth++;
        else if (src[j] === '}') depth--;
        j++;
      }
      if (prelude.startsWith('@')) {
        if (/^@(media|supports|layer|container|scope)/.test(prelude)) {
          i = open + 1;
          parseBlock(j - 1);
        }
      } else {
        rules.push({ prelude });
      }
      i = j;
    }
  };
  parseBlock(src.length);
  return rules;
}

const classRe = /\.(-?[_a-zA-Z][\w-]*)/g;
const cache = new Map();
function classStatus(name) {
  if (cache.has(name)) return cache.get(name);
  let s = 'unused';
  if (corpus.includes(name)) s = 'used';
  else {
    const cut = name.lastIndexOf('-');
    if (cut > 2 && corpus.includes(name.slice(0, cut + 1))) s = 'dynamic';
  }
  cache.set(name, s);
  return s;
}

const rows = [];
for (const f of cssFiles) {
  const rel = path.relative(root, f).replace(/\\/g, '/');
  const css = fs.readFileSync(f, 'utf8');
  const rules = parseRules(css);
  let used = 0,
    dynamic = 0;
  const unusedSel = [];
  for (const r of rules) {
    let ruleUsed = false,
      ruleDyn = false;
    for (const s of r.prelude.split(',').map((x) => x.trim())) {
      const classes = [...s.matchAll(classRe)].map((m) => m[1]).filter((c) => !/^\d/.test(c));
      if (classes.length === 0) {
        ruleUsed = true;
        continue;
      }
      const st = classes.map(classStatus);
      if (st.every((x) => x !== 'unused')) {
        ruleUsed = true;
        if (st.includes('dynamic')) ruleDyn = true;
      }
    }
    if (ruleUsed) {
      used++;
      if (ruleDyn) dynamic++;
    } else unusedSel.push(r.prelude.replace(/\s+/g, ' ').slice(0, 100));
  }
  const total = rules.length;
  const lumoVars = new Set([...css.matchAll(/--lumo-[\w-]+/g)].map((m) => m[0]));
  const lumoUses = (css.match(/--lumo-[\w-]+/g) || []).length;
  const base = path.basename(f);
  const refs = [];
  for (const [sf, t] of texts) {
    if (!t.includes(base)) continue;
    t.split('\n').forEach((line, n) => {
      if (line.includes(base)) {
        refs.push({
          file: path.relative(root, sf).replace(/\\/g, '/'),
          line: n + 1,
          commented: /^\s*(\/\/|\*|<!--)/.test(line),
          kind: /@StyleSheet/.test(line) ? 'StyleSheet' : /@CssImport/.test(line) ? 'CssImport' : 'other',
        });
      }
    });
  }
  const live = refs.filter((r) => !r.commented);
  const unused = total - used;
  let verdict;
  if (live.length === 0) verdict = 'DELETE (never loaded)';
  else if (total > 0 && unused === total) verdict = 'DELETE (all selectors unused)';
  else if (lumoUses > 0 && total > 0 && lumoUses / total > 0.5) verdict = 'MIGRATE';
  else if (unused > 0) verdict = 'TRIM';
  else if (lumoUses > 0) verdict = 'MIGRATE';
  else verdict = 'KEEP';
  rows.push({ file: rel, bytes: css.length, total, used, unused, dynamic, lumoVars: lumoVars.size, lumoUses, live: live.length, commented: refs.length - live.length, loadedBy: [...new Set(live.map((r) => r.kind))].join('/'), verdict, unusedSel: unusedSel.slice(0, 60) });
}

rows.sort((a, b) => a.file.localeCompare(b.file));
fs.writeFileSync(path.join(root, 'docs/aura-migration/css-audit.json'), JSON.stringify(rows, null, 1));

const sum = (k) => rows.reduce((a, r) => a + r[k], 0);
const counts = {};
for (const r of rows) {
  const k = r.verdict.split(' ')[0];
  counts[k] = (counts[k] || 0) + 1;
}
let md = '# CSS audit (Lumo -> Aura migration, Phase 0)\n\n';
md += 'Generated by `node docs/aura-migration/audit-css.mjs` (re-runnable; re-run after every phase).\n\n';
md += '**Method.** Every CSS file under the repo (excluding `node_modules`, `target`, `test-results`, `tasks/`) is parsed into qualified rules. ';
md += 'A class selector counts as *used* when its name appears literally in any Java/HTML/JS/TS/properties/XML source, and as *dynamic-risk* when only its prefix appears (class built by concatenation). ';
md += 'A rule is *used* if at least one selector of its list has only used/dynamic classes, or has no class (tag, `:root`, `::part`, attribute selectors are treated as structural = used). ';
md += 'A file is *loaded* if a non-commented line in a source file mentions its file name (`@StyleSheet`/`@CssImport`/other). ';
md += 'Verdicts: DELETE = never loaded or every selector unused; MIGRATE = more than half the rules reference `--lumo-*`; TRIM = has unused rules; KEEP = nothing to do. ';
md += 'This is a static heuristic: unused-rule lists must be reviewed before deletion (Phase 1), and "never loaded" files must be confirmed against runtime (`link rel=stylesheet` in Playwright).\n\n';
md += `**Totals.** Files: ${rows.length}; rules: ${sum('total')}; unused rules: ${sum('unused')}; \`--lumo-*\` references: ${sum('lumoUses')} (distinct tokens per file in table).\n\n`;
md += '**Verdict counts.** ' + Object.entries(counts).map(([k, v]) => `${k}=${v}`).join(', ') + '\n\n';
md += '| File | Rules | Used | Unused | Dyn-risk | --lumo-* (distinct/uses) | Live refs (loader) | Verdict |\n|---|---:|---:|---:|---:|---|---|---|\n';
for (const r of rows) md += `| ${r.file} | ${r.total} | ${r.used} | ${r.unused} | ${r.dynamic} | ${r.lumoVars}/${r.lumoUses} | ${r.live}${r.loadedBy ? ' (' + r.loadedBy + ')' : ''}${r.commented ? ` +${r.commented} commented` : ''} | ${r.verdict} |\n`;
md += '\n## Unused selectors per file (candidates for Phase 1)\n\n';
for (const r of rows.filter((x) => x.unused > 0 && x.verdict.startsWith('TRIM'))) {
  md += `<details><summary>${r.file} (${r.unused})</summary>\n\n` + r.unusedSel.map((s) => `- \`${s.replace(/`/g, "'")}\``).join('\n') + (r.unused > r.unusedSel.length ? `\n- ... ${r.unused - r.unusedSel.length} more (see css-audit.json)` : '') + '\n\n</details>\n\n';
}
fs.writeFileSync(path.join(root, 'docs/aura-migration/css-audit.md'), md);
console.log(md.split('\n').slice(8, 12).join('\n'));
