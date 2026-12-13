import * as fs from 'fs';
import * as path from 'path';
import * as url from 'url';

const HERE = path.dirname(url.fileURLToPath(import.meta.url));
const JAVA_ROOT = path.resolve(HERE, '../../src/main/java');

function walk(dir: string, out: string[] = []): string[] {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walk(p, out);
    else if (e.name.endsWith('.java')) out.push(p);
  }
  return out;
}

/** Every @Route path declared in the demo module, so the suite never drifts from the app. */
export function discoverRoutes(): string[] {
  const routes = new Set<string>();
  const re = /@Route\(\s*(?:value\s*=\s*)?"([^"]*)"/g;
  for (const f of walk(JAVA_ROOT)) {
    const src = fs.readFileSync(f, 'utf8');
    for (const m of src.matchAll(re)) routes.add('/' + m[1]);
  }
  return [...routes].sort();
}

/**
 * Routes whose interesting states are opened from the page itself (dialogs, overlays,
 * notifications). The states spec clicks every button in the view and captures the result.
 */
export const OVERLAY_ROUTES = [
  '/dialog',
  '/alert',
  '/alert-dialog',
  '/alert-modal',
  '/notification',
  '/popover',
  '/context-menu',
  '/sheet',
  '/tooltip',
  '/bulk-item-picker-dialog',
  '/menu-bar',
  '/fab',
];

export const WIDTHS = [
  { name: '375', width: 375, height: 812 },
  { name: '768', width: 768, height: 1024 },
  { name: '1280', width: 1280, height: 800 },
] as const;

export const SCHEMES = ['light', 'dark'] as const;
export type Scheme = (typeof SCHEMES)[number];

export function routeSlug(route: string): string {
  return route === '/' ? 'index' : route.replace(/^\//, '').replace(/[^\w-]+/g, '_');
}
