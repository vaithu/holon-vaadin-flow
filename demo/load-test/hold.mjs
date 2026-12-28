// Opens N sessions on one screen and leaves them open (no unload): node hold.mjs <name> <path> <users>
import { createRequire } from 'node:module';
import http from 'node:http';
const [name, path, N] = [process.argv[2], process.argv[3], +process.argv[4]];
const { INIT, LIST } = createRequire(import.meta.url)(`./consts-${name}.cjs`);
const SKIP = process.env.SHELL_SKIP ? '&shellSkip=' + process.env.SHELL_SKIP : '';
const agent = new http.Agent({ keepAlive: true, maxSockets: 64 });
const call = (method, p, cookie, body) => new Promise(resolve => {
  const req = http.request({ host: '127.0.0.1', port: 8090, path: p, method, agent,
    headers: { cookie: cookie || '', 'content-type': 'application/json; charset=UTF-8' } }, res => {
    const c = []; res.on('data', d => c.push(d));
    res.on('end', () => resolve({ status: res.statusCode, body: Buffer.concat(c).toString(), headers: res.headers }));
  });
  req.on('error', () => resolve({ status: 0, body: '', headers: {} }));
  if (body) req.write(body); req.end();
});
let ok = 0, bad = 0;
async function one() {
  const page = await call('GET', path, '');
  const cookie = (page.headers['set-cookie'] || []).map(c => c.split(';')[0]).join('; ');
  const init = await call('GET', INIT, cookie);
  const key = init.body.match(/"Vaadin-Security-Key":"([^"]+)"/), ui = init.body.match(/"v-uiId":(\d+)/);
  if (!key || !ui) { bad++; return; }
  const s = { syncId: 0, clientId: 0 };
  for (const rpc of LIST) {
    const r = await call('POST', '/?v-r=uidl&v-uiId=' + ui[1] + SKIP, cookie,
      JSON.stringify({ csrfToken: key[1], rpc, syncId: s.syncId, clientId: s.clientId }));
    if (r.status !== 200 || r.body.includes('appError')) { bad++; return; }
    s.syncId++; const m = r.body.match(/"clientId":(\d+)/); if (m) s.clientId = +m[1];
  }
  ok++;
}
let next = 0;
await Promise.all(Array.from({ length: 24 }, async () => { while (next++ < N) await one(); }));
console.log(`${name}: ok=${ok} bad=${bad}`);
