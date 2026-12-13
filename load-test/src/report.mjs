import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const esc = s => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;');

export function writeReport(out, profileName, profile, summary, fails) {
  mkdirSync(out, { recursive: true });
  writeFileSync(join(out, 'report.json'), JSON.stringify({ profileName, profile, summary, failures: fails }, null, 2));
  const rows = Object.entries(summary.steps).map(([k, s]) =>
    '<tr><td>' + k + '</td><td>' + s.count + '</td><td>' + s.failed + '</td><td>' + s.p50 + '</td><td>' + s.p95
    + '</td><td>' + s.p99 + '</td><td>' + s.max + '</td></tr>').join('');
  const u = summary.uidl;
  const verdict = fails.length ? 'FAILED' : 'PASSED';
  const html = [
    '<!doctype html><meta charset="utf-8"><title>Load test ' + profileName + '</title>',
    '<style>body{font:14px system-ui;margin:2rem}table{border-collapse:collapse}td,th{border:1px solid #ccc;padding:4px 10px;text-align:right}td:first-child{text-align:left}.fail{color:#b00020}.ok{color:#1b7f3b}</style>',
    '<h1>Load test: ' + profileName + ' <span class="' + (fails.length ? 'fail' : 'ok') + '">' + verdict + '</span></h1>',
    '<p>' + profile.users + ' users, ' + summary.elapsedSec + 's, ' + summary.iterations + ' iterations, error rate '
      + (summary.errorRate * 100).toFixed(2) + '%</p>',
    '<table><tr><th>Step</th><th>ok</th><th>failed</th><th>p50 ms</th><th>p95 ms</th><th>p99 ms</th><th>max ms</th></tr>' + rows + '</table>',
    '<h3>UIDL requests</h3><p>' + u.count + ' requests, ' + u.requestsPerSec + '/s, p50 ' + u.p50 + 'ms, p95 ' + u.p95
      + 'ms, p99 ' + u.p99 + 'ms, ' + (u.bytes / 1024).toFixed(0) + ' KiB received</p>',
    fails.length ? '<h3 class="fail">Threshold failures</h3><ul>' + fails.map(f => '<li>' + esc(f) + '</li>').join('') + '</ul>' : '',
    summary.errors.length ? '<h3>Errors</h3><pre>' + esc(summary.errors.join('\n')) + '</pre>' : '',
  ].join('\n');
  writeFileSync(join(out, 'report.html'), html);
}
