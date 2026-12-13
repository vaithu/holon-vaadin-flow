// Samples session, UI and heap metrics from every app instance once a minute (soak test).
import { appendFileSync } from 'node:fs';
const APPS = (process.env.APPS || 'app1,app2,app3,app4').split(',');
const MINUTES = +(process.env.MINUTES || 45);
const num = (t, re) => { const m = t.match(re); return m ? +m[1] : 0; };
const t0 = Date.now();
for (let i = 0; i <= MINUTES; i++) {
  let sessions = 0, uis = 0, heap = 0;
  for (const a of APPS) {
    try {
      const t = await (await fetch(`http://${a}:8080/actuator/prometheus`)).text();
      sessions += num(t, /^tomcat_sessions_active_current_sessions ([\d.]+)/m);
      uis += num(t, /^vaadin_ui_active ([\d.]+)/m);
      heap += [...t.matchAll(/^jvm_memory_used_bytes\{[^}]*area="heap"[^}]*\} ([\d.eE+]+)/gm)].reduce((s, m) => s + +m[1], 0);
    } catch { /* app unavailable */ }
  }
  const line = `min=${Math.round((Date.now() - t0) / 60000)} sessions=${sessions} uis=${uis} heapMB=${Math.round(heap / 1048576)}`;
  console.log(line);
  appendFileSync('soak.log', line + '\n');
  await new Promise(r => setTimeout(r, 60000));
}
