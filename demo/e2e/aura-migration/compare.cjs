// Pixel-compares two screenshot phases (PNG decoder bundled with Playwright).
//   node e2e/aura-migration/compare.cjs <reference-phase> <candidate-phase> [maxDiffRatio]
// A pixel counts as different when any RGB channel differs by more than 16/255.
const fs = require('fs');
const path = require('path');

const [a, b, ratioArg] = process.argv.slice(2);
const maxRatio = Number(ratioArg || 0.001);
const root = path.join(__dirname, '..', 'screenshots');
const { PNG } = require(path.resolve(__dirname, '../../node_modules/playwright-core/lib/utilsBundle.js'));

function walk(dir, out = []) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walk(p, out);
    else if (e.name.endsWith('.png')) out.push(path.relative(path.join(root, b), p));
  }
  return out;
}

const read = (f) => PNG.sync.read(fs.readFileSync(f));
let same = 0;
const diffs = [];
for (const rel of walk(path.join(root, b))) {
  const fa = path.join(root, a, rel);
  if (!fs.existsSync(fa)) { diffs.push({ rel, note: `missing in ${a}` }); continue; }
  const x = read(fa), y = read(path.join(root, b, rel));
  if (x.width !== y.width || x.height !== y.height) { diffs.push({ rel, note: `size ${x.width}x${x.height} vs ${y.width}x${y.height}` }); continue; }
  let n = 0;
  for (let i = 0; i < x.data.length; i += 4) {
    if (Math.abs(x.data[i] - y.data[i]) > 16 || Math.abs(x.data[i + 1] - y.data[i + 1]) > 16 || Math.abs(x.data[i + 2] - y.data[i + 2]) > 16) n++;
  }
  const r = n / (x.width * x.height);
  if (r <= maxRatio) same++;
  else diffs.push({ rel, note: `${n} px (${(r * 100).toFixed(2)}%)`, r });
}
console.log(`${a} vs ${b}: within tolerance=${same}, differing=${diffs.length} (maxDiffRatio=${maxRatio})`);
diffs.sort((p, q) => (q.r || 1) - (p.r || 1)).forEach((d) => console.log(`  ${d.rel}  ${d.note}`));
