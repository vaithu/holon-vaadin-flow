// Fails when a var(--app-*) is read anywhere but never defined. Run from the repo root:
//   node docs/aura-migration/check-app-tokens.mjs
import fs from 'node:fs';
import path from 'node:path';

const roots = ['core/src', 'iyen-core/src', 'demo/src', 'chat/src', 'calendar/src'];
const skip = /node_modules|target/;
const used = new Map();
const defined = new Set();

function walk(dir) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (skip.test(p)) continue;
    if (e.isDirectory()) walk(p);
    else if (/\.(css|java|html|js|ts)$/.test(e.name)) scan(p);
  }
}

function scan(p) {
  const s = fs.readFileSync(p, 'utf8');
  for (const m of s.matchAll(/var\(\s*--app-([a-z0-9-]+)/g)) {
    if (!used.has(m[1])) used.set(m[1], p);
  }
  for (const m of s.matchAll(/--app-([a-z0-9-]+)\s*:/g)) defined.add(m[1]);
  for (const m of s.matchAll(/set\(\s*"--app-([a-z0-9-]+)"/g)) defined.add(m[1]);
}

roots.filter(fs.existsSync).forEach(walk);
const missing = [...used].filter(([k]) => !defined.has(k));
console.log(`app tokens used=${used.size} defined=${defined.size} missing=${missing.length}`);
for (const [k, f] of missing) console.log(`  --app-${k}  (first used in ${f})`);
process.exit(missing.length ? 1 : 0);
