export class Metrics {
  constructor() {
    this.steps = new Map();
    this.uidl = [];
    this.uidlBytes = 0;
    this.errors = [];
    this.iterations = 0;
  }

  addStep(key, ms, ok) {
    const s = this.steps.get(key) || { ok: [], failed: 0 };
    if (ok) s.ok.push(ms); else s.failed++;
    this.steps.set(key, s);
  }
}

export const percentile = (arr, p) => {
  if (!arr.length) return null;
  const a = [...arr].sort((x, y) => x - y);
  return a[Math.min(a.length - 1, Math.floor(a.length * p))];
};

const stat = a => ({
  count: a.length,
  min: a.length ? Math.min(...a) : null,
  mean: a.length ? Math.round(a.reduce((x, y) => x + y, 0) / a.length) : null,
  p50: percentile(a, 0.5),
  p95: percentile(a, 0.95),
  p99: percentile(a, 0.99),
  max: a.length ? Math.max(...a) : null,
});

export function summarize(m, elapsedSec) {
  const steps = {};
  let total = 0;
  let failed = 0;
  for (const [k, v] of m.steps) {
    steps[k] = { ...stat(v.ok), failed: v.failed };
    total += v.ok.length + v.failed;
    failed += v.failed;
  }
  return {
    elapsedSec,
    iterations: m.iterations,
    errorRate: total ? failed / total : 0,
    steps,
    uidl: { ...stat(m.uidl), requestsPerSec: +(m.uidl.length / elapsedSec).toFixed(2), bytes: m.uidlBytes },
    errors: m.errors.slice(0, 20),
  };
}

export function evaluate(summary, thresholds = {}) {
  const fails = [];
  if (thresholds.errorRateMax != null && summary.errorRate > thresholds.errorRateMax) {
    fails.push('error rate ' + (summary.errorRate * 100).toFixed(1) + '% > ' + (thresholds.errorRateMax * 100).toFixed(1) + '%');
  }
  for (const [k, t] of Object.entries(thresholds.steps || {})) {
    const s = summary.steps[k];
    if (!s || !s.count) { fails.push(k + ': no successful samples'); continue; }
    for (const p of ['p50', 'p95', 'p99', 'max']) {
      if (t[p] != null && s[p] > t[p]) fails.push(k + ' ' + p + ' ' + s[p] + 'ms > ' + t[p] + 'ms');
    }
  }
  return fails;
}
