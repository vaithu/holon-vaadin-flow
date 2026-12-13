// Lightweight Vaadin load generator: one UI per simulated user, ~10 s between actions.
import { createRequire } from 'node:module';
import { writeFileSync } from 'node:fs';
import http from 'node:http';
const { INIT, LIST, OPEN } = createRequire(import.meta.url)('./consts.cjs');

const BASE = new URL(process.env.BASE || 'http://localhost:8090');
const USERS = +(process.env.USERS || 1000);
const RAMP = +(process.env.RAMP || 360) * 1000;
const HOLD = +(process.env.HOLD || 300) * 1000;
const CHURN = process.env.CHURN === '1';
const agent = new http.Agent({ keepAlive: true, maxSockets: 2000 });

const lat = { list: [], action: [] };
let reqs = 0, fails = 0, errs = 0, active = 0;
const failKinds = {};
const sleep = ms => new Promise(r => setTimeout(r, ms));

function call(method, path, cookie, body) {
  return new Promise(resolve => {
    const t = process.hrtime.bigint();
    const req = http.request({ host: BASE.hostname, port: BASE.port, path, method, agent,
      headers: { cookie: cookie || '', 'content-type': 'application/json; charset=UTF-8' } }, res => {
      const chunks = [];
      res.on('data', c => chunks.push(c));
      res.on('end', () => {
        reqs++;
        if (res.statusCode !== 200) {
          fails++;
          const k = res.statusCode + ' ' + (path.match(/v-r=(\w+)/) || [, 'page'])[1];
          failKinds[k] = (failKinds[k] || 0) + 1;
        }
        resolve({ status: res.statusCode, body: Buffer.concat(chunks).toString(), headers: res.headers,
          ms: Number(process.hrtime.bigint() - t) / 1e6 });
      });
    });
    req.setTimeout(60000, () => req.destroy(new Error('timeout')));
    req.on('error', () => { reqs++; fails++; resolve({ status: 0, body: '', headers: {}, ms: 0 }); });
    if (body) req.write(body);
    req.end();
  });
}

async function uidl(s, rpc) {
  const r = await call('POST', '/?v-r=uidl&v-uiId=' + s.uiId, s.cookie,
    JSON.stringify({ csrfToken: s.csrf, rpc, syncId: s.syncId, clientId: s.clientId }));
  if (r.status === 200) {
    s.syncId++;
    const m = r.body.match(/"clientId":(\d+)/);
    if (m) s.clientId = +m[1];
    if (r.body.includes('appError') || r.body.includes('"exception"')) errs++;
  } else errs++;
  return r;
}

async function user(stopAt, mode) {
  const start = Date.now();
  const page = await call('GET', '/crm-customers', '');
  const cookie = (page.headers['set-cookie'] || []).map(c => c.split(';')[0]).join('; ');
  const init = await call('GET', INIT, cookie);
  const key = init.body.match(/"Vaadin-Security-Key":"([^"]+)"/);
  const ui = init.body.match(/"v-uiId":(\d+)/);
  if (!key || !ui) { errs++; return; }
  const s = { cookie, csrf: key[1], uiId: +ui[1], syncId: 0, clientId: 0 };
  active++;
  for (const rpc of LIST) await uidl(s, rpc);
  lat.list.push(Date.now() - start);
  // Churn: each session lives 2-6 minutes, then leaves in one of three ways (see CHURN below).
  const leaveAt = CHURN ? Math.min(stopAt, Date.now() + 120000 + Math.random() * 240000) : stopAt;
  while (Date.now() < leaveAt) {
    await sleep(7000 + Math.random() * 6000);
    const t = Date.now();
    await uidl(s, OPEN[0]);
    for (let i = 1; i < OPEN.length; i++) await uidl(s, OPEN[i]);
    lat.action.push(Date.now() - t);
  }
  if (mode === 'idle') {
    // tab left open: heartbeats only, no user actions. Lifetime is exponential (mean 15 min, capped at the 60 min
    // session timeout), then the tab either closes cleanly or just disappears.
    const life = Math.min(60 * 60000, -Math.log(1 - Math.random()) * 15 * 60000);
    const endAt = Math.min(stopAt, Date.now() + life);
    const closes = Math.random() < .6;
    (async () => {
      while (Date.now() + 120000 < endAt) {
        await sleep(120000);
        await call('POST', '/?v-r=heartbeat&v-uiId=' + s.uiId, s.cookie, '');
      }
      if (closes) {
        await sleep(Math.max(0, endAt - Date.now()));
        await call('POST', '/?v-r=uidl&v-uiId=' + s.uiId, s.cookie,
          JSON.stringify({ csrfToken: s.csrf, rpc: [], syncId: s.syncId, clientId: s.clientId, UNLOAD: true }));
      }
    })();
  }
  if (mode === 'clean') {
    await call('POST', '/?v-r=uidl&v-uiId=' + s.uiId, s.cookie, JSON.stringify({ csrfToken: s.csrf, rpc: [], syncId: s.syncId, clientId: s.clientId, UNLOAD: true }));
  }
  active--;
}

// With CHURN=1, a finished user is replaced by a new one: 60% leave cleanly, 20% vanish (crash), 20% idle until the end.
const fate = () => { const r = Math.random(); return r < .6 ? 'clean' : r < .8 ? 'crash' : 'idle'; };
async function slot(stopAt) {
  do { await user(stopAt, CHURN ? fate() : 'clean'); } while (CHURN && Date.now() < stopAt);
}

const q = (a, p) => { if (!a.length) return 0; const b = [...a].sort((x, y) => x - y); return b[Math.min(b.length - 1, Math.floor(b.length * p))]; };
const t0 = Date.now(), stopAt = t0 + RAMP + HOLD;
const ticker = setInterval(() => {
  console.log(`t=${Math.round((Date.now() - t0) / 1000)}s active=${active} reqs=${reqs} fail=${fails} err=${errs} listp95=${q(lat.list.slice(-500), .95)}ms actp95=${q(lat.action.slice(-2000), .95)}ms`);
}, 30000);

const all = [];
for (let i = 0; i < USERS; i++) { all.push(slot(stopAt)); await sleep(RAMP / USERS); }
await Promise.all(all);
clearInterval(ticker);
const out = { users: USERS, requests: reqs, failed: fails, failKinds, appErrors: errs,
  listLoadMs: { p50: q(lat.list, .5), p95: q(lat.list, .95), p99: q(lat.list, .99), max: q(lat.list, 1) },
  actionMs: { p50: q(lat.action, .5), p95: q(lat.action, .95), p99: q(lat.action, .99), max: q(lat.action, 1) } };
console.log(JSON.stringify(out, null, 1));
writeFileSync(`out-${USERS}.json`, JSON.stringify(out, null, 1));
