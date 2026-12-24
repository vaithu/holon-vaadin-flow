// Replays recorded Vaadin UIDL RPCs for one scenario: each virtual user loads the list once, then keeps searching and
// clearing the search in that same UI, like a user working on a screen.
// One HTTP session and one UI per virtual user, held for the whole run. Do not start a new UI or session per
// iteration: abandoned UIs and sessions stay in server memory (up to the session timeout) and make memory figures wrong.
// Env: BASE, SCENARIO (customers|quotations|invoices), VUS, RAMP, HOLD, THINK (seconds), WARMUP (passes before the run, 3)
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend } from 'k6/metrics';

const BASE = __ENV.BASE || 'http://app:8080';
const SCENARIO = __ENV.SCENARIO || 'customers';
const TARGET = +(__ENV.VUS || 10);
const RAMP = __ENV.RAMP || '30s';
const HOLD = __ENV.HOLD || '90s';
const THINK = +(__ENV.THINK || 5);
// the app's vaadin.heartbeatInterval is 120 s (set by DemoLoadTest); beat a little more often
const HEARTBEAT_MS = +(__ENV.HEARTBEAT || 90) * 1000;
const REC = JSON.parse(open(`./rpc/${SCENARIO}.json`));

const listLoad = new Trend('page_load', true);
const searchTime = new Trend('search', true);

export const options = {
  // keep the HTTP session across iterations; by default k6 starts a new one every iteration
  noCookiesReset: true,
  scenarios: {
    users: {
      executor: 'ramping-vus', startVUs: 0, gracefulRampDown: '20s', gracefulStop: '30s',
      stages: [{ duration: RAMP, target: TARGET }, { duration: HOLD, target: TARGET }, { duration: '5s', target: 0 }],
    },
  },
  thresholds: {
    checks: ['rate>0.99'],
    http_req_failed: ['rate<0.01'],
    page_load: ['p(95)<3000'],
    search: ['p(95)<2000'],
  },
};

// each virtual user runs in its own JS runtime, so this is that user's UI
let state = null;
let warming = false;

// Search terms differ per user and per search, so the database is not asked the same question every time.
const TERMS = ['a', 'e', 'i', 'o', 'LT', '00', '1', '7', 'Q', 'C', 'INV', 'an', 'er'];

function randomTerm() {
  return TERMS[Math.floor(Math.random() * TERMS.length)];
}

// Replaces the term the search was recorded with (the value the search field syncs) by another one.
function withTerm(rpcs, term) {
  return JSON.parse(JSON.stringify(rpcs).replace('"property":"value","value":"a"', `"property":"value","value":"${term}"`));
}

// One full pass before the measured run (JIT, class loading, caches, pool), so the first real loads are not cold.
export function setup() {
  warming = true;
  for (let i = 0; i < (+__ENV.WARMUP || 3); i++) {
    state = null;
    if (openScreen()) {
      for (const rpc of withTerm(REC.search, randomTerm())) uidl(rpc);
      for (const rpc of REC.clear) uidl(rpc);
    }
  }
  state = null;
  warming = false;
}

function uidl(rpc) {
  const res = http.post(`${BASE}/?v-r=uidl&v-uiId=${state.uiId}`,
    JSON.stringify({ csrfToken: state.csrf, rpc, syncId: state.syncId, clientId: state.clientId }),
    { headers: { 'Content-Type': 'application/json; charset=UTF-8' } });
  const ok = check(res, {
    'uidl 200': r => r.status === 200,
    'no app error': r => r.status === 200 && r.body.indexOf('appError') < 0 && r.body.indexOf('"exception"') < 0,
    // an expired or closed UI answers 200 with a notice, so without this check lost UIs go unnoticed
    'ui alive': r => r.status === 200 && r.body.indexOf('sessionExpired') < 0 && r.body.indexOf('"resynchronize"') < 0,
  });
  if (res.status === 200) {
    state.syncId++;
    const m = res.body.match(/"clientId":(\d+)/);
    if (m) state.clientId = +m[1];
  }
  return ok;
}

function openScreen() {
  const t = Date.now();
  http.get(`${BASE}/${REC.route}`);
  const init = http.get(BASE + REC.init);
  const key = init.body.match(/"Vaadin-Security-Key":"([^"]+)"/);
  const ui = init.body.match(/"v-uiId":(\d+)/);
  if (!check(init, { 'init ok': r => r.status === 200 && !!key && !!ui })) { return false; }
  state = { csrf: key[1], uiId: +ui[1], syncId: 0, clientId: 0, beatAt: Date.now() };
  for (const rpc of REC.list) uidl(rpc);
  if (!warming) listLoad.add(Date.now() - t);
  return true;
}

function heartbeat() {
  // a real browser pings every heartbeat interval; without it the server drops the UI after three missed beats
  if (state && Date.now() - state.beatAt > HEARTBEAT_MS) {
    const res = http.get(`${BASE}/?v-r=heartbeat&v-uiId=${state.uiId}`);
    check(res, { 'heartbeat 200': r => r.status === 200 });
    state.beatAt = Date.now();
  }
}

export default function () {
  if (!state && !openScreen()) { sleep(5); return; }
  heartbeat();
  sleep(THINK * (0.5 + Math.random()));
  heartbeat();
  const t = Date.now();
  for (const rpc of withTerm(REC.search, randomTerm())) uidl(rpc);
  searchTime.add(Date.now() - t);
  sleep(THINK * (0.5 + Math.random()));
  for (const rpc of REC.clear) uidl(rpc);
}
