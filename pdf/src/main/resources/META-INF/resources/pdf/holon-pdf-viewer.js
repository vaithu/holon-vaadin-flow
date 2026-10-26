/*
 * Copyright 2016-2017 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */

// ─────────────────────────────────────────────────────────────────────────────
// holon-pdf-viewer
//
// A fully featured PDF viewer custom element built on Mozilla PDF.js.
//
// Rendering, text layer, search and annotation editing are delegated to PDF.js'
// own viewer component library (web/pdf_viewer.mjs: PDFViewer, PDFFindController
// and AnnotationEditorUIManager); this file contributes a Lumo/Aura themed
// toolbar on top of it.
//
// Delivery follows the same model as holon-chartjs: the file is served as a
// plain static resource from META-INF/resources, so consuming applications
// never need a Vite frontend rebuild. PDF.js itself is self-hosted: the build
// bundles the required subset of the pdfjs-dist release into the module jar
// under META-INF/resources/pdfjs, and it is imported lazily from there the
// first time a document is opened.
//
// The component deliberately renders into the light DOM. PDF.js' editor and
// selection handling reach for `document.getSelection()` and document-level
// listeners, which do not behave correctly across a shadow boundary.
// ─────────────────────────────────────────────────────────────────────────────

// PDFViewer hard-fails if the API and viewer builds disagree, so this version
// pins both and must be bumped in lockstep.
const PDFJS_VERSION = '6.4.299';

/** Path of the self-hosted assets bundled into the module jar at build time. */
const BUNDLED_PDFJS_BASE = 'pdfjs';

/** Public CDN, used only when a deployment explicitly opts back in to it. */
const CDN_PDFJS_BASE = `https://cdn.jsdelivr.net/npm/pdfjs-dist@${PDFJS_VERSION}`;

/** Used when neither the component nor the deployment configures a base URL. */
const DEFAULT_PDFJS_BASE = BUNDLED_PDFJS_BASE;

/**
 * Resolves the base URL the PDF.js assets are served from.
 *
 * Precedence: the component's own `pdfJsBaseUrl`, then the deployment-wide
 * `window.Vaadin.holonPdfViewer.baseUrl`, then the copy bundled in the module
 * jar. Relative values are resolved against `document.baseURI`, which Vaadin
 * points at the servlet context root, so the default keeps working when the
 * application is deployed under a non-root context path. The literal value
 * `cdn` selects the public jsDelivr build instead.
 */
function resolvePdfJsBase(configured) {
  const deploymentDefault = globalThis.Vaadin
    && globalThis.Vaadin.holonPdfViewer
    && globalThis.Vaadin.holonPdfViewer.baseUrl;
  let raw = String(configured || deploymentDefault || DEFAULT_PDFJS_BASE).trim();
  if (raw.toLowerCase() === 'cdn') {
    raw = CDN_PDFJS_BASE;
  }
  let resolved = raw;
  if (!/^[a-z][a-z0-9+.-]*:/i.test(raw) && !raw.startsWith('//')) {
    try {
      resolved = new URL(raw, document.baseURI).href;
    } catch (error) {
      console.error('holon-pdf-viewer: invalid PDF.js base URL', raw, error);
      resolved = new URL(DEFAULT_PDFJS_BASE, document.baseURI).href;
    }
  }
  return resolved.replace(/\/+$/, '');
}

const ZOOM_STEPS = [0.25, 0.33, 0.5, 0.67, 0.75, 0.85, 1, 1.25, 1.5, 1.75, 2, 2.5, 3, 4, 5, 10];
const MIN_SCALE = 0.1;
const MAX_SCALE = 10;

const SYMBOLIC_ZOOM = ['auto', 'page-fit', 'page-width', 'page-actual'];

/** Editor tool identifiers exposed to the server side. */
const TOOL_IDS = ['none', 'freetext', 'highlight', 'ink', 'stamp'];

// ─── PDF.js loader (one per base URL) ────────────────────────────────────────
const _pdfjsLoaders = new Map();

/**
 * Serialises loads: pdf_viewer.mjs reads the API off globalThis.pdfjsLib while
 * it is being evaluated, so two different base URLs must never be imported
 * concurrently or they would pick up each other's API build.
 */
let _pdfjsLoadChain = Promise.resolve();

/**
 * PDF.js 6.4 relies on several very recent JavaScript built-ins. The full
 * prebuilt viewer ships its own polyfills; since we import the module builds
 * directly, we have to provide them ourselves, both on the main thread (the
 * EventBus throws on the first listener registration without them) and inside
 * the worker (document saving uses Math.sumPrecise).
 */
const MODERN_JS_POLYFILL = `
for (const ctor of [Map, WeakMap]) {
  const proto = ctor.prototype;
  if (typeof proto.getOrInsert !== 'function') {
    Object.defineProperty(proto, 'getOrInsert', {
      configurable: true, writable: true,
      value: function (key, value) {
        if (this.has(key)) { return this.get(key); }
        this.set(key, value);
        return value;
      }
    });
  }
  if (typeof proto.getOrInsertComputed !== 'function') {
    Object.defineProperty(proto, 'getOrInsertComputed', {
      configurable: true, writable: true,
      value: function (key, callback) {
        if (this.has(key)) { return this.get(key); }
        const value = callback(key);
        this.set(key, value);
        return value;
      }
    });
  }
}
if (typeof Math.sumPrecise !== 'function') {
  Object.defineProperty(Math, 'sumPrecise', {
    configurable: true, writable: true,
    // Neumaier compensated summation: not bit-exact like the native method,
    // but accurate enough for the geometry PDF.js feeds it.
    value: function (values) {
      let sum = 0;
      let compensation = 0;
      for (const raw of values) {
        const value = Number(raw);
        const next = sum + value;
        compensation += Math.abs(sum) >= Math.abs(value)
          ? (sum - next) + value
          : (value - next) + sum;
        sum = next;
      }
      return sum + compensation;
    }
  });
}
if (typeof Promise.withResolvers !== 'function') {
  Object.defineProperty(Promise, 'withResolvers', {
    configurable: true, writable: true,
    value: function () {
      let resolve;
      let reject;
      const promise = new this((res, rej) => { resolve = res; reject = rej; });
      return { promise, resolve, reject };
    }
  });
}
`;

function applyModernJsPolyfill() {
  // eslint-disable-next-line no-new-func
  new Function(MODERN_JS_POLYFILL)();
}

function ensurePdfJs(base) {
  const existing = _pdfjsLoaders.get(base);
  if (existing) {
    return existing;
  }
  const loader = _pdfjsLoadChain.then(() => loadPdfJs(base));
  // Keep the chain alive even if this load fails, so a later base still runs.
  _pdfjsLoadChain = loader.catch(() => undefined);
  _pdfjsLoaders.set(base, loader);
  return loader;
}

async function loadPdfJs(base) {
  applyModernJsPolyfill();

  const pdfjsLib = await import(/* webpackIgnore: true */ `${base}/build/pdf.min.mjs`);

  // A dedicated worker cannot be constructed from a cross-origin URL, so
  // bootstrap it through a same-origin blob module that imports the real
  // worker (cross-origin imports are allowed inside workers). The import must
  // be dynamic: a static one is hoisted above the polyfill, which the worker
  // needs just as much as the main thread.
  const bootstrap = `${MODERN_JS_POLYFILL}\nawait import(${JSON.stringify(`${base}/build/pdf.worker.min.mjs`)});`;
  pdfjsLib.GlobalWorkerOptions.workerSrc =
    URL.createObjectURL(new Blob([bootstrap], { type: 'text/javascript' }));

  // pdf_viewer.mjs resolves the API off globalThis.pdfjsLib at module
  // evaluation time, so it must be published before the import.
  globalThis.pdfjsLib = pdfjsLib;
  const pdfjsViewer = await import(/* webpackIgnore: true */ `${base}/web/pdf_viewer.mjs`);

  return { pdfjsLib, pdfjsViewer };
}

// ─── Inline SVG icons (24x24 viewBox, currentColor stroke) ───────────────────
const ICONS = {
  sidebar: '<path d="M4 4h16v16H4z"/><path d="M10 4v16"/>',
  prev: '<path d="M18 15l-6-6-6 6"/>',
  next: '<path d="M6 9l6 6 6-6"/>',
  zoomIn: '<circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5M11 8v6M8 11h6"/>',
  zoomOut: '<circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5M8 11h6"/>',
  rotateCw: '<path d="M20 12a8 8 0 1 1-2.34-5.66"/><path d="M20 4v5h-5"/>',
  rotateCcw: '<path d="M4 12a8 8 0 1 0 2.34-5.66"/><path d="M4 4v5h5"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5"/>',
  print: '<path d="M6 9V3h12v6"/><path d="M6 18H4v-6a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v6h-2"/><path d="M6 14h12v7H6z"/>',
  download: '<path d="M12 3v12"/><path d="M7 11l5 5 5-5"/><path d="M4 20h16"/>',
  save: '<path d="M5 3h11l3 3v15H5z"/><path d="M8 3v6h7V3"/><path d="M8 21v-7h8v7"/>',
  fullscreen: '<path d="M4 9V4h5"/><path d="M20 9V4h-5"/><path d="M4 15v5h5"/><path d="M20 15v5h-5"/>',
  close: '<path d="M6 6l12 12M18 6L6 18"/>',
  cursor: '<path d="M5 3l6 17 2.5-6.5L20 11z"/>',
  freetext: '<path d="M4 7V5h16v2"/><path d="M12 5v14"/><path d="M9 19h6"/>',
  highlight: '<path d="M4 20h16"/><path d="M8 16l-3 1 1-3 8-8 2 2z"/><path d="M13 5l3 3"/>',
  ink: '<path d="M3 20c3 0 3-3 6-3s3 3 6 3 3-3 6-3"/><path d="M8 13l9-9 3 3-9 9-4 1z"/>',
  image: '<path d="M4 5h16v14H4z"/><circle cx="9" cy="10" r="1.6"/><path d="M4 17l5-5 4 4 3-3 4 4"/>',
  stamp: '<path d="M4 20h16"/><path d="M6 17h12v-3H6z"/><path d="M9 14V9a3 3 0 1 1 6 0v5"/>',
  undo: '<path d="M4 10h9a5 5 0 0 1 0 10H8"/><path d="M4 10l4-4M4 10l4 4"/>',
  redo: '<path d="M20 10h-9a5 5 0 0 0 0 10h5"/><path d="M20 10l-4-4M20 10l-4 4"/>',
  trash: '<path d="M4 7h16"/><path d="M9 7V4h6v3"/><path d="M6 7l1 13h10l1-13"/>'
};

function icon(name) {
  return `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7"
      stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ICONS[name]}</svg>`;
}

// ─── Global stylesheet (light DOM, scoped by the custom element name) ────────
const STYLES = `
holon-pdf-viewer {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  width: 100%;
  min-height: 200px;
  box-sizing: border-box;
  background: var(--holon-pdf-background, var(--lumo-contrast-10pct, var(--vaadin-background-container, #eceff1)));
  color: var(--lumo-body-text-color, var(--vaadin-text-color, #1a1a1a));
  font-family: var(--lumo-font-family, var(--vaadin-font-family, system-ui, sans-serif));
  font-size: var(--lumo-font-size-s, var(--vaadin-font-size-s, 0.875rem));
  border: 1px solid var(--lumo-contrast-10pct, var(--vaadin-border-color, rgba(0,0,0,.12)));
  border-radius: var(--lumo-border-radius-m, var(--vaadin-radius-m, 6px));
}
holon-pdf-viewer[hidden] { display: none !important; }

holon-pdf-viewer .hpv-toolbar,
holon-pdf-viewer .hpv-editbar,
holon-pdf-viewer .hpv-findbar {
  display: flex;
  align-items: center;
  gap: var(--lumo-space-xs, 4px);
  flex: 0 0 auto;
  flex-wrap: wrap;
  padding: 4px 8px;
  background: var(--holon-pdf-toolbar-background, var(--lumo-base-color, var(--vaadin-background-color, #fff)));
  border-bottom: 1px solid var(--lumo-contrast-10pct, var(--vaadin-border-color, rgba(0,0,0,.12)));
}
holon-pdf-viewer .hpv-toolbar[hidden],
holon-pdf-viewer .hpv-editbar[hidden],
holon-pdf-viewer .hpv-findbar[hidden] { display: none; }

holon-pdf-viewer .hpv-group { display: flex; align-items: center; gap: 2px; }
holon-pdf-viewer .hpv-group.right { margin-inline-start: auto; }
holon-pdf-viewer .hpv-spacer { flex: 1 1 auto; }
holon-pdf-viewer .hpv-sep {
  width: 1px; align-self: stretch; margin: 2px 6px;
  background: var(--lumo-contrast-10pct, var(--vaadin-border-color, rgba(0,0,0,.12)));
}
holon-pdf-viewer .hpv-label { opacity: .7; white-space: nowrap; padding-inline: 2px; }

holon-pdf-viewer button.hpv-btn {
  display: inline-flex; align-items: center; justify-content: center;
  width: 2rem; height: 2rem; padding: 0;
  border: none; border-radius: var(--lumo-border-radius-m, var(--vaadin-radius-m, 6px));
  background: transparent; color: inherit; cursor: pointer; font: inherit;
}
holon-pdf-viewer button.hpv-btn svg { width: 1.15rem; height: 1.15rem; }
holon-pdf-viewer button.hpv-btn:hover:not(:disabled) { background: var(--lumo-contrast-5pct, rgba(0,0,0,.05)); }
holon-pdf-viewer button.hpv-btn:active:not(:disabled) { background: var(--lumo-contrast-10pct, rgba(0,0,0,.1)); }
holon-pdf-viewer button.hpv-btn:disabled { opacity: .35; cursor: default; }
holon-pdf-viewer button.hpv-btn[aria-pressed="true"] {
  background: var(--lumo-primary-color-10pct, rgba(0,90,255,.1));
  color: var(--lumo-primary-text-color, var(--vaadin-accent-color, #0a5bd4));
}
holon-pdf-viewer button.hpv-btn:focus-visible,
holon-pdf-viewer .hpv-toolbar input:focus-visible,
holon-pdf-viewer .hpv-editbar input:focus-visible,
holon-pdf-viewer .hpv-findbar input:focus-visible,
holon-pdf-viewer select:focus-visible {
  outline: 2px solid var(--lumo-primary-color-50pct, var(--vaadin-focus-ring-color, #0a5bd4));
  outline-offset: 1px;
}
holon-pdf-viewer [hidden] { display: none !important; }

holon-pdf-viewer .hpv-toolbar input,
holon-pdf-viewer .hpv-editbar input,
holon-pdf-viewer .hpv-findbar input,
holon-pdf-viewer select {
  font: inherit; color: inherit;
  background: var(--lumo-contrast-5pct, rgba(0,0,0,.04));
  border: 1px solid transparent;
  border-radius: var(--lumo-border-radius-m, var(--vaadin-radius-m, 6px));
  height: 2rem; padding: 0 6px; box-sizing: border-box;
}
holon-pdf-viewer input.hpv-page-input { width: 3.5rem; text-align: center; -moz-appearance: textfield; }
holon-pdf-viewer input.hpv-page-input::-webkit-outer-spin-button,
holon-pdf-viewer input.hpv-page-input::-webkit-inner-spin-button { -webkit-appearance: none; margin: 0; }
holon-pdf-viewer select.hpv-zoom { min-width: 6.5rem; }
holon-pdf-viewer input[type="color"] { width: 2rem; padding: 2px; cursor: pointer; }
holon-pdf-viewer input[type="range"] { width: 6rem; background: transparent; }
holon-pdf-viewer .hpv-findbar input[type="search"] { flex: 0 1 18rem; text-align: start; }
holon-pdf-viewer .hpv-findbar label { display: inline-flex; align-items: center; gap: 4px; opacity: .85; }
holon-pdf-viewer .hpv-findbar input[type="checkbox"] { height: auto; width: auto; }
holon-pdf-viewer .hpv-find-status { opacity: .7; white-space: nowrap; margin-inline-start: 4px; }
holon-pdf-viewer .hpv-find-status.not-found { color: var(--lumo-error-text-color, #c0392b); opacity: 1; }

holon-pdf-viewer .hpv-body { display: flex; flex: 1 1 auto; min-height: 0; }

holon-pdf-viewer .hpv-sidebar {
  flex: 0 0 11rem; overflow: auto; box-sizing: border-box; padding: 8px;
  min-height: 0;
  background: var(--lumo-contrast-5pct, rgba(0,0,0,.04));
  border-inline-end: 1px solid var(--lumo-contrast-10pct, var(--vaadin-border-color, rgba(0,0,0,.12)));
}
holon-pdf-viewer .hpv-thumb {
  display: block; width: 100%; margin-bottom: 8px; padding: 2px;
  border: 2px solid transparent; border-radius: 4px;
  background: #fff; cursor: pointer; box-sizing: border-box;
}
holon-pdf-viewer .hpv-thumb canvas { display: block; width: 100%; height: auto; }
holon-pdf-viewer .hpv-thumb span { display: block; text-align: center; font-size: .75em; opacity: .7; }
holon-pdf-viewer .hpv-thumb[aria-current="true"] {
  border-color: var(--lumo-primary-color, var(--vaadin-accent-color, #0a5bd4));
}

/* PDFViewer requires an absolutely positioned scroll container. */
holon-pdf-viewer .hpv-main { position: relative; flex: 1 1 auto; min-width: 0; min-height: 0; }
holon-pdf-viewer .hpv-container { position: absolute; inset: 0; overflow: auto; }

holon-pdf-viewer .hpv-status {
  position: absolute; inset: 0; display: flex; align-items: center; justify-content: center;
  padding: 1rem; text-align: center; pointer-events: none; z-index: 5;
  background: var(--holon-pdf-background, var(--lumo-contrast-10pct, rgba(236,239,241,.85)));
}
holon-pdf-viewer .hpv-status.error { color: var(--lumo-error-text-color, #c0392b); }

@media (max-width: 640px) {
  holon-pdf-viewer .hpv-sidebar { position: absolute; z-index: 4; height: 100%; }
  holon-pdf-viewer select.hpv-zoom { min-width: 5rem; }
}

@media print { holon-pdf-viewer { display: none !important; } }
`;

let _componentStylesInjected = false;
const _pdfJsStylesInjected = new Set();

/** Injects the component stylesheet; base-independent, so done exactly once. */
function ensureComponentStyles() {
  if (_componentStylesInjected) {
    return;
  }
  _componentStylesInjected = true;
  const style = document.createElement('style');
  style.textContent = STYLES;
  document.head.append(style);
}

/**
 * Injects pdf_viewer.css for a given base. It carries the canonical page /
 * text-layer / annotation-layer / annotation-editor-layer rules, so
 * re-implementing them would break on upgrade.
 */
function ensurePdfJsStyles(base) {
  if (_pdfJsStylesInjected.has(base)) {
    return;
  }
  _pdfJsStylesInjected.add(base);
  const link = document.createElement('link');
  link.rel = 'stylesheet';
  link.href = `${base}/web/pdf_viewer.css`;
  document.head.append(link);
}

// ─── Predefined stamp rendering ──────────────────────────────────────────────

const STAMP_PRESETS = {
  paid: { label: 'PAID', color: '#1b7f3b' },
  approved: { label: 'APPROVED', color: '#0a5bd4' },
  rejected: { label: 'REJECTED', color: '#c0392b' },
  draft: { label: 'DRAFT', color: '#7a7a7a' },
  confidential: { label: 'CONFIDENTIAL', color: '#b8860b' }
};

/**
 * Renders a classic rubber-stamp badge to a PNG blob, used to inject the
 * predefined stamps through PDF.js' image-stamp editor.
 */
function renderStampImage(label, color) {
  const text = String(label || '').toUpperCase();
  const fontSize = 64;
  const padding = 28;
  const borderWidth = 7;

  const measureCanvas = document.createElement('canvas');
  const measureContext = measureCanvas.getContext('2d');
  measureContext.font = `bold ${fontSize}px system-ui, "Segoe UI", Arial, sans-serif`;
  const textWidth = Math.ceil(measureContext.measureText(text).width);

  const width = textWidth + padding * 2 + borderWidth * 2;
  const height = fontSize + padding + borderWidth * 2;

  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  const context = canvas.getContext('2d');

  context.strokeStyle = color;
  context.fillStyle = color;
  context.lineWidth = borderWidth;
  const radius = 14;
  const inset = borderWidth / 2;
  context.beginPath();
  context.roundRect(inset, inset, width - borderWidth, height - borderWidth, radius);
  context.stroke();

  context.font = `bold ${fontSize}px system-ui, "Segoe UI", Arial, sans-serif`;
  context.textAlign = 'center';
  context.textBaseline = 'middle';
  context.fillText(text, width / 2, height / 2 + 2);

  return new Promise((resolve, reject) => {
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('Stamp rasterization failed'))), 'image/png');
  });
}

// ─────────────────────────────────────────────────────────────────────────────

class HolonPdfViewer extends HTMLElement {

  constructor() {
    super();

    this._pdfjs = null;
    this._pdfjsViewer = null;
    this._pdfDoc = null;
    this._loadingTask = null;
    this._pdfViewer = null;
    this._eventBus = null;
    this._linkService = null;
    this._findController = null;
    this._uiManager = null;

    /** Monotonic token used to discard results of superseded loads. */
    this._loadToken = 0;
    this._built = false;

    this._pageCount = 0;
    this._currentPage = 1;
    this._zoom = 'auto';
    this._rotation = 0;
    this._thumbEls = [];
    this._thumbToken = 0;

    this._findCaseSensitive = false;
    this._findQuery = '';

    this._tool = 'none';
    this._dirty = false;

    // Mirrored configuration.
    this._src = null;
    this._fileName = 'document.pdf';
    this._saveTarget = null;
    this._pdfJsBaseUrl = null;
    this._resolvedBase = null;
    this._toolbar = true;
    this._sidebarEnabled = true;
    this._zoomEnabled = true;
    this._rotateEnabled = true;
    this._searchEnabled = true;
    this._printEnabled = true;
    this._downloadEnabled = true;
    this._fullscreenEnabled = true;
    this._annotationsEnabled = false;
    this._saveEnabled = false;
    this._stampPresets = ['paid', 'approved', 'rejected'];
    this._sidebarOpen = false;
    this._i18n = {};

    this._loadScheduled = false;
  }

  // ───────────────────────────────────────────────────────────────────────
  // Custom element lifecycle
  // ───────────────────────────────────────────────────────────────────────

  static get observedAttributes() {
    // Flow registers DownloadHandler / UploadHandler as attributes.
    return ['src', 'file-name', 'save-target'];
  }

  attributeChangedCallback(name, oldValue, newValue) {
    if (oldValue === newValue) {
      return;
    }
    if (name === 'src') {
      this.src = newValue;
    } else if (name === 'file-name') {
      this.fileName = newValue;
    } else if (name === 'save-target') {
      this.saveTarget = newValue;
    }
  }

  connectedCallback() {
    ensureComponentStyles();
    this._build();
    for (const name of ['src', 'fileName', 'saveTarget', 'pdfJsBaseUrl', 'toolbarVisible', 'sidebarEnabled',
      'zoomEnabled', 'rotateEnabled', 'searchEnabled', 'printEnabled', 'downloadEnabled', 'fullscreenEnabled',
      'annotationsEnabled', 'saveEnabled', 'stampPresets', 'sidebarOpen', 'zoom', 'rotation', 'page',
      'tool', 'i18n']) {
      this._upgradeProperty(name);
    }
    if (this._src && !this._pdfDoc) {
      this._scheduleLoad();
    }
  }

  disconnectedCallback() {
    this._destroyDocument();
  }

  _upgradeProperty(propertyName) {
    if (!Object.prototype.hasOwnProperty.call(this, propertyName)) {
      return;
    }
    const value = this[propertyName];
    delete this[propertyName];
    this[propertyName] = value;
  }

  // ───────────────────────────────────────────────────────────────────────
  // DOM construction
  // ───────────────────────────────────────────────────────────────────────

  _build() {
    if (this._built) {
      return;
    }
    this._built = true;

    this.innerHTML = `
      <div class="hpv-toolbar" role="toolbar">
        <div class="hpv-group">
          <button class="hpv-btn" data-id="sidebarToggle" aria-pressed="false">${icon('sidebar')}</button>
          <span class="hpv-sep"></span>
          <button class="hpv-btn" data-id="prev">${icon('prev')}</button>
          <button class="hpv-btn" data-id="next">${icon('next')}</button>
          <input class="hpv-page-input" data-id="pageInput" type="number" min="1" value="1" inputmode="numeric">
          <span class="hpv-label" data-id="pageCount">/ 0</span>
        </div>
        <div class="hpv-group">
          <button class="hpv-btn" data-id="zoomOut">${icon('zoomOut')}</button>
          <select class="hpv-zoom" data-id="zoomSelect"></select>
          <button class="hpv-btn" data-id="zoomIn">${icon('zoomIn')}</button>
          <span class="hpv-sep" data-id="sepRotate"></span>
          <button class="hpv-btn" data-id="rotateCcw">${icon('rotateCcw')}</button>
          <button class="hpv-btn" data-id="rotateCw">${icon('rotateCw')}</button>
        </div>
        <div class="hpv-group right">
          <button class="hpv-btn" data-id="findToggle" aria-pressed="false">${icon('search')}</button>
          <button class="hpv-btn" data-id="editToggle" aria-pressed="false">${icon('ink')}</button>
          <span class="hpv-sep"></span>
          <button class="hpv-btn" data-id="print">${icon('print')}</button>
          <button class="hpv-btn" data-id="download">${icon('download')}</button>
          <button class="hpv-btn" data-id="save">${icon('save')}</button>
          <button class="hpv-btn" data-id="fullscreen">${icon('fullscreen')}</button>
        </div>
      </div>

      <div class="hpv-editbar" hidden>
        <div class="hpv-group">
          <button class="hpv-btn" data-id="toolNone" data-tool="none" aria-pressed="true">${icon('cursor')}</button>
          <button class="hpv-btn" data-id="toolFreetext" data-tool="freetext" aria-pressed="false">${icon('freetext')}</button>
          <button class="hpv-btn" data-id="toolHighlight" data-tool="highlight" aria-pressed="false">${icon('highlight')}</button>
          <button class="hpv-btn" data-id="toolInk" data-tool="ink" aria-pressed="false">${icon('ink')}</button>
          <button class="hpv-btn" data-id="toolStamp" data-tool="stamp" aria-pressed="false">${icon('image')}</button>
        </div>
        <span class="hpv-sep"></span>
        <div class="hpv-group" data-id="paramsGroup">
          <input type="color" data-id="editorColor" value="#c0392b">
          <input type="range" data-id="editorSize" min="1" max="100" value="10">
          <span class="hpv-label" data-id="editorSizeLabel"></span>
        </div>
        <span class="hpv-sep"></span>
        <div class="hpv-group">
          <span class="hpv-label" data-id="stampsLabel"></span>
          <select data-id="stampSelect"></select>
          <button class="hpv-btn" data-id="stampApply">${icon('stamp')}</button>
        </div>
        <span class="hpv-spacer"></span>
        <div class="hpv-group">
          <button class="hpv-btn" data-id="undo">${icon('undo')}</button>
          <button class="hpv-btn" data-id="redo">${icon('redo')}</button>
          <button class="hpv-btn" data-id="deleteSelected">${icon('trash')}</button>
        </div>
      </div>

      <div class="hpv-findbar" hidden>
        <input type="search" data-id="findInput" autocomplete="off">
        <button class="hpv-btn" data-id="findPrev">${icon('prev')}</button>
        <button class="hpv-btn" data-id="findNext">${icon('next')}</button>
        <label><input type="checkbox" data-id="findCase"><span data-id="findCaseLabel"></span></label>
        <span class="hpv-find-status" data-id="findStatus"></span>
        <span class="hpv-spacer"></span>
        <button class="hpv-btn" data-id="findClose">${icon('close')}</button>
      </div>

      <div class="hpv-body">
        <aside class="hpv-sidebar" data-id="sidebar" hidden><div data-id="thumbs"></div></aside>
        <div class="hpv-main">
          <div class="hpv-container" data-id="container" tabindex="0">
            <div class="pdfViewer" data-id="viewer"></div>
          </div>
          <div class="hpv-status" data-id="status" hidden></div>
        </div>
      </div>
    `;

    this._el = {};
    for (const node of this.querySelectorAll('[data-id]')) {
      this._el[node.dataset.id] = node;
    }
    this._el.toolbar = this.querySelector('.hpv-toolbar');
    this._el.editbar = this.querySelector('.hpv-editbar');
    this._el.findbar = this.querySelector('.hpv-findbar');

    this._wireEvents();
    this._applyI18n();
    this._rebuildZoomOptions();
    this._rebuildStampOptions();
    this._applyVisibility();
    this._updateToolbarState();
  }

  _wireEvents() {
    const el = this._el;

    // The host is a clipped (overflow:hidden) box that must never scroll: the
    // browser can still scroll it programmatically when something inside gets
    // focus, which would silently push the current page out of view.
    this.addEventListener('scroll', () => {
      if (this.scrollTop !== 0) this.scrollTop = 0;
      if (this.scrollLeft !== 0) this.scrollLeft = 0;
    });

    el.sidebarToggle.addEventListener('click', () => this.toggleSidebar());
    el.prev.addEventListener('click', () => this.previousPage());
    el.next.addEventListener('click', () => this.nextPage());
    el.pageInput.addEventListener('change', () => {
      const value = Number.parseInt(el.pageInput.value, 10);
      if (Number.isFinite(value)) {
        this.goToPage(value);
      } else {
        el.pageInput.value = String(this._currentPage);
      }
    });

    el.zoomIn.addEventListener('click', () => this.zoomIn());
    el.zoomOut.addEventListener('click', () => this.zoomOut());
    el.zoomSelect.addEventListener('change', () => this.setZoom(el.zoomSelect.value));
    el.rotateCw.addEventListener('click', () => this.rotate(90));
    el.rotateCcw.addEventListener('click', () => this.rotate(-90));

    el.findToggle.addEventListener('click', () => this.toggleFindBar());
    el.findClose.addEventListener('click', () => this.toggleFindBar(false));
    el.findInput.addEventListener('input', () => this._dispatchFind(''));
    el.findInput.addEventListener('keydown', (event) => {
      if (event.key === 'Enter') {
        event.preventDefault();
        this._dispatchFind('again', event.shiftKey);
      } else if (event.key === 'Escape') {
        this.toggleFindBar(false);
      }
    });
    el.findCase.addEventListener('change', () => {
      this._findCaseSensitive = el.findCase.checked;
      this._dispatchFind('casesensitivitychange');
    });
    el.findPrev.addEventListener('click', () => this._dispatchFind('again', true));
    el.findNext.addEventListener('click', () => this._dispatchFind('again', false));

    el.editToggle.addEventListener('click', () => this.toggleEditBar());
    for (const button of this.querySelectorAll('[data-tool]')) {
      button.addEventListener('click', () => this.setTool(button.dataset.tool));
    }
    el.editorColor.addEventListener('input', () => this._applyEditorParams());
    el.editorSize.addEventListener('input', () => this._applyEditorParams());
    el.stampApply.addEventListener('click', () => this.addStamp(el.stampSelect.value));
    el.undo.addEventListener('click', () => this._uiManager && this._uiManager.undo());
    el.redo.addEventListener('click', () => this._uiManager && this._uiManager.redo());
    el.deleteSelected.addEventListener('click', () => this._uiManager && this._uiManager.delete());

    el.print.addEventListener('click', () => this.print());
    el.download.addEventListener('click', () => this.download());
    el.save.addEventListener('click', () => this.save());
    el.fullscreen.addEventListener('click', () => this.toggleFullscreen());

    el.container.addEventListener('wheel', (event) => {
      if (!(event.ctrlKey || event.metaKey) || !this._zoomEnabled) {
        return;
      }
      event.preventDefault();
      if (event.deltaY < 0) {
        this.zoomIn();
      } else if (event.deltaY > 0) {
        this.zoomOut();
      }
    }, { passive: false });

    this.addEventListener('keydown', (event) => this._onKeyDown(event));
  }

  _onKeyDown(event) {
    const key = event.key;
    const accel = event.ctrlKey || event.metaKey;
    if (accel && key.toLowerCase() === 'f' && this._searchEnabled) {
      event.preventDefault();
      this.toggleFindBar(true);
    } else if (accel && (key === '+' || key === '=')) {
      event.preventDefault();
      this.zoomIn();
    } else if (accel && key === '-') {
      event.preventDefault();
      this.zoomOut();
    } else if (accel && key === '0') {
      event.preventDefault();
      this.setZoom(1);
    } else if (accel && key.toLowerCase() === 's' && this._saveEnabled) {
      event.preventDefault();
      this.save();
    }
  }

  // ───────────────────────────────────────────────────────────────────────
  // Properties (written by Flow via Element.setProperty / setAttribute)
  // ───────────────────────────────────────────────────────────────────────

  set src(value) {
    const next = (value === undefined || value === null || value === '') ? null : String(value);
    if (next === this._src) {
      return;
    }
    this._src = next;
    this._scheduleLoad();
  }
  get src() { return this._src; }

  set fileName(value) { this._fileName = value || 'document.pdf'; }
  get fileName() { return this._fileName; }

  set saveTarget(value) {
    this._saveTarget = (value === undefined || value === null || value === '') ? null : String(value);
  }
  get saveTarget() { return this._saveTarget; }

  /**
   * Overrides where the PDF.js assets are fetched from, for deployments that
   * self-host them instead of using the public CDN. Changing it reloads the
   * document, since the engine itself has to be re-imported.
   */
  set pdfJsBaseUrl(value) {
    const next = (value === undefined || value === null || value === '') ? null : String(value);
    if (next === this._pdfJsBaseUrl) {
      return;
    }
    this._pdfJsBaseUrl = next;
    if (this._src) {
      this._scheduleLoad();
    }
  }
  get pdfJsBaseUrl() { return this._pdfJsBaseUrl; }

  set toolbarVisible(value) { this._toolbar = value !== false; this._applyVisibility(); }
  get toolbarVisible() { return this._toolbar; }

  set sidebarEnabled(value) { this._sidebarEnabled = value !== false; this._applyVisibility(); }
  get sidebarEnabled() { return this._sidebarEnabled; }

  set zoomEnabled(value) { this._zoomEnabled = value !== false; this._applyVisibility(); }
  get zoomEnabled() { return this._zoomEnabled; }

  set rotateEnabled(value) { this._rotateEnabled = value !== false; this._applyVisibility(); }
  get rotateEnabled() { return this._rotateEnabled; }

  set searchEnabled(value) { this._searchEnabled = value !== false; this._applyVisibility(); }
  get searchEnabled() { return this._searchEnabled; }

  set printEnabled(value) { this._printEnabled = value !== false; this._applyVisibility(); }
  get printEnabled() { return this._printEnabled; }

  set downloadEnabled(value) { this._downloadEnabled = value !== false; this._applyVisibility(); }
  get downloadEnabled() { return this._downloadEnabled; }

  set fullscreenEnabled(value) { this._fullscreenEnabled = value !== false; this._applyVisibility(); }
  get fullscreenEnabled() { return this._fullscreenEnabled; }

  set saveEnabled(value) { this._saveEnabled = value === true; this._applyVisibility(); }
  get saveEnabled() { return this._saveEnabled; }

  /**
   * Annotation editing can only be switched on while the document is being
   * opened, so flipping this property reloads the document.
   */
  set annotationsEnabled(value) {
    const next = value === true;
    if (next === this._annotationsEnabled) {
      return;
    }
    this._annotationsEnabled = next;
    this._applyVisibility();
    if (this._pdfDoc) {
      this._scheduleLoad();
    }
  }
  get annotationsEnabled() { return this._annotationsEnabled; }

  set stampPresets(value) {
    let parsed = value;
    if (typeof value === 'string') {
      try {
        parsed = JSON.parse(value);
      } catch (error) {
        console.error('holon-pdf-viewer: invalid stampPresets JSON', error);
        return;
      }
    }
    this._stampPresets = Array.isArray(parsed) ? parsed : [];
    this._rebuildStampOptions();
  }
  get stampPresets() { return this._stampPresets; }

  set sidebarOpen(value) { this.toggleSidebar(value !== false); }
  get sidebarOpen() { return this._sidebarOpen; }

  set zoom(value) { this.setZoom(value); }
  get zoom() { return this._zoom; }

  set rotation(value) { this.setRotation(value); }
  get rotation() { return this._rotation; }

  set page(value) { this.goToPage(value); }
  get page() { return this._currentPage; }

  set tool(value) { this.setTool(value); }
  get tool() { return this._tool; }

  set i18n(value) {
    let parsed = value;
    if (typeof value === 'string') {
      try {
        parsed = JSON.parse(value);
      } catch (error) {
        console.error('holon-pdf-viewer: invalid i18n JSON', error);
        return;
      }
    }
    this._i18n = parsed || {};
    if (this._built) {
      this._applyI18n();
      this._rebuildZoomOptions();
      this._rebuildStampOptions();
    }
  }
  get i18n() { return this._i18n; }

  // ───────────────────────────────────────────────────────────────────────
  // i18n / toolbar state
  // ───────────────────────────────────────────────────────────────────────

  _t(key, fallback) {
    const value = this._i18n ? this._i18n[key] : null;
    return (value === undefined || value === null || value === '') ? fallback : value;
  }

  _applyI18n() {
    const el = this._el;
    const tip = (node, key, fallback) => {
      if (!node) {
        return;
      }
      const text = this._t(key, fallback);
      node.title = text;
      node.setAttribute('aria-label', text);
    };
    tip(el.sidebarToggle, 'thumbnails', 'Toggle thumbnails');
    tip(el.prev, 'previousPage', 'Previous page');
    tip(el.next, 'nextPage', 'Next page');
    tip(el.pageInput, 'pageNumber', 'Page number');
    tip(el.zoomIn, 'zoomIn', 'Zoom in');
    tip(el.zoomOut, 'zoomOut', 'Zoom out');
    tip(el.zoomSelect, 'zoom', 'Zoom');
    tip(el.rotateCw, 'rotateClockwise', 'Rotate clockwise');
    tip(el.rotateCcw, 'rotateCounterclockwise', 'Rotate counterclockwise');
    tip(el.findToggle, 'find', 'Find in document');
    tip(el.editToggle, 'annotate', 'Annotate');
    tip(el.print, 'print', 'Print');
    tip(el.download, 'download', 'Download');
    tip(el.save, 'save', 'Save annotations');
    tip(el.fullscreen, 'fullscreen', 'Toggle full screen');
    tip(el.findPrev, 'findPrevious', 'Find previous');
    tip(el.findNext, 'findNext', 'Find next');
    tip(el.findClose, 'close', 'Close');
    tip(el.toolNone, 'toolSelect', 'Select');
    tip(el.toolFreetext, 'toolFreeText', 'Add text');
    tip(el.toolHighlight, 'toolHighlight', 'Highlight text');
    tip(el.toolInk, 'toolDraw', 'Draw');
    tip(el.toolStamp, 'toolImage', 'Add image');
    tip(el.stampApply, 'addStamp', 'Apply stamp');
    tip(el.stampSelect, 'stamp', 'Stamp');
    tip(el.editorColor, 'color', 'Colour');
    tip(el.editorSize, 'thickness', 'Size');
    tip(el.undo, 'undo', 'Undo');
    tip(el.redo, 'redo', 'Redo');
    tip(el.deleteSelected, 'deleteAnnotation', 'Delete selection');
    el.findInput.placeholder = this._t('findPlaceholder', 'Find in document…');
    el.findCaseLabel.textContent = this._t('matchCase', 'Match case');
    el.stampsLabel.textContent = this._t('stamps', 'Stamp');
    el.toolbar.setAttribute('aria-label', this._t('toolbar', 'PDF viewer toolbar'));
    el.editbar.setAttribute('aria-label', this._t('annotationToolbar', 'Annotation toolbar'));
    this._updatePageIndicator();
  }

  _applyVisibility() {
    if (!this._built) {
      return;
    }
    const el = this._el;
    el.toolbar.hidden = !this._toolbar;
    el.sidebarToggle.hidden = !this._sidebarEnabled;
    el.zoomIn.hidden = el.zoomOut.hidden = el.zoomSelect.hidden = !this._zoomEnabled;
    el.rotateCw.hidden = el.rotateCcw.hidden = el.sepRotate.hidden = !this._rotateEnabled;
    el.findToggle.hidden = !this._searchEnabled;
    el.editToggle.hidden = !this._annotationsEnabled;
    el.print.hidden = !this._printEnabled;
    el.download.hidden = !this._downloadEnabled;
    el.save.hidden = !this._saveEnabled;
    el.fullscreen.hidden = !this._fullscreenEnabled;
    if (!this._sidebarEnabled && this._sidebarOpen) {
      this.toggleSidebar(false);
    }
    if (!this._searchEnabled) {
      this.toggleFindBar(false);
    }
    if (!this._annotationsEnabled) {
      this.toggleEditBar(false);
    }
  }

  _rebuildZoomOptions() {
    const select = this._el.zoomSelect;
    const options = [
      ['auto', this._t('zoomAuto', 'Automatic')],
      ['page-fit', this._t('zoomPageFit', 'Page fit')],
      ['page-width', this._t('zoomPageWidth', 'Page width')],
      ['page-actual', this._t('zoomActual', 'Actual size')]
    ];
    select.innerHTML = '';
    for (const [value, label] of options) {
      select.append(new Option(label, value));
    }
    for (const step of ZOOM_STEPS) {
      select.append(new Option(`${Math.round(step * 100)}%`, String(step)));
    }
    this._syncZoomSelect();
  }

  _rebuildStampOptions() {
    if (!this._built) {
      return;
    }
    const select = this._el.stampSelect;
    select.innerHTML = '';
    for (const preset of this._stampPresets) {
      const key = String(preset);
      const known = STAMP_PRESETS[key.toLowerCase()];
      const label = this._t(`stamp.${key.toLowerCase()}`, known ? known.label : key.toUpperCase());
      select.append(new Option(label, key));
    }
    const empty = this._stampPresets.length === 0;
    this._el.stampSelect.hidden = empty;
    this._el.stampApply.hidden = empty;
    this._el.stampsLabel.hidden = empty;
  }

  _syncZoomSelect() {
    const select = this._el.zoomSelect;
    const value = typeof this._zoom === 'number' ? String(this._zoom) : this._zoom;
    const known = Array.from(select.options).some((option) => option.value === value);
    if (!known && typeof this._zoom === 'number') {
      select.append(new Option(`${Math.round(this._zoom * 100)}%`, value));
    }
    select.value = value;
  }

  _updatePageIndicator() {
    const el = this._el;
    el.pageInput.value = String(this._currentPage || 1);
    el.pageInput.max = String(this._pageCount || 1);
    el.pageCount.textContent = `${this._t('of', '/')} ${this._pageCount || 0}`;
    el.prev.disabled = this._currentPage <= 1;
    el.next.disabled = !this._pageCount || this._currentPage >= this._pageCount;
    el.pageInput.disabled = !this._pageCount;
    for (const [index, thumb] of this._thumbEls.entries()) {
      thumb.setAttribute('aria-current', String(index + 1 === this._currentPage));
    }
  }

  _updateToolbarState() {
    const el = this._el;
    const hasDoc = !!this._pdfDoc;
    el.zoomIn.disabled = el.zoomOut.disabled = el.zoomSelect.disabled = !hasDoc;
    el.rotateCw.disabled = el.rotateCcw.disabled = !hasDoc;
    el.print.disabled = el.download.disabled = el.findToggle.disabled = !hasDoc;
    el.editToggle.disabled = !hasDoc || !this._uiManager;
    el.save.disabled = !hasDoc || !this._saveTarget;
    this._updatePageIndicator();
  }

  _setStatus(message, isError) {
    const status = this._el.status;
    status.textContent = message || '';
    status.classList.toggle('error', !!isError);
    status.hidden = !message;
  }

  // ───────────────────────────────────────────────────────────────────────
  // Document loading
  // ───────────────────────────────────────────────────────────────────────

  _scheduleLoad() {
    if (!this.isConnected || this._loadScheduled) {
      return;
    }
    this._loadScheduled = true;
    Promise.resolve().then(() => {
      this._loadScheduled = false;
      this.reload();
    });
  }

  /** Opens (or re-opens) the current {@code src}. Also callable from the server. */
  async reload() {
    this._loadScheduled = false;
    this._build();
    const token = ++this._loadToken;

    this._destroyDocument();

    if (!this._src) {
      this._setStatus('');
      this._updateToolbarState();
      return;
    }

    this._setStatus(this._t('loading', 'Loading document…'), false);

    const base = resolvePdfJsBase(this._pdfJsBaseUrl);
    this._resolvedBase = base;
    ensurePdfJsStyles(base);

    let modules;
    try {
      modules = await ensurePdfJs(base);
    } catch (error) {
      console.error(`holon-pdf-viewer: could not load PDF.js from ${base}`, error);
      this._setStatus(this._t('loadError', 'Could not load the PDF rendering engine.'), true);
      this._fire('pdf-error', { message: String(error) });
      return;
    }
    if (token !== this._loadToken) {
      return;
    }
    const { pdfjsLib, pdfjsViewer } = modules;
    this._pdfjs = pdfjsLib;
    this._pdfjsViewer = pdfjsViewer;

    try {
      this._createViewer();

      this._loadingTask = pdfjsLib.getDocument({
        url: this._src,
        cMapUrl: `${base}/cmaps/`,
        cMapPacked: true,
        standardFontDataUrl: `${base}/standard_fonts/`,
        wasmUrl: `${base}/wasm/`,
        iccUrl: `${base}/iccs/`,
        withCredentials: true
      });
      const pdfDoc = await this._loadingTask.promise;
      if (token !== this._loadToken) {
        await pdfDoc.destroy();
        return;
      }

      this._pdfDoc = pdfDoc;
      this._pageCount = pdfDoc.numPages;
      this._currentPage = 1;
      this._dirty = false;

      this._pdfViewer.setDocument(pdfDoc);
      this._linkService.setDocument(pdfDoc, null);

      this._setStatus('');
      this._updateToolbarState();
      this._fire('document-loaded', { pages: this._pageCount });
      if (this._sidebarOpen) {
        this._buildThumbnails();
      }
    } catch (error) {
      if (token !== this._loadToken) {
        return;
      }
      console.error('holon-pdf-viewer: failed to open document', error);
      this._setStatus(this._t('documentError', 'The document could not be opened.'), true);
      this._fire('pdf-error', { message: String(error && error.message ? error.message : error) });
    }
  }

  _createViewer() {
    const { pdfjsLib, pdfjsViewer } = { pdfjsLib: this._pdfjs, pdfjsViewer: this._pdfjsViewer };
    const { AnnotationEditorType, AnnotationMode } = pdfjsLib;

    const eventBus = new pdfjsViewer.EventBus();
    const linkService = new pdfjsViewer.PDFLinkService({ eventBus });
    const findController = new pdfjsViewer.PDFFindController({ eventBus, linkService });

    const pdfViewer = new pdfjsViewer.PDFViewer({
      container: this._el.container,
      viewer: this._el.viewer,
      eventBus,
      linkService,
      findController,
      textLayerMode: 1,
      annotationMode: AnnotationMode.ENABLE_FORMS,
      // The editor UI manager is only created when the mode is not DISABLE,
      // which is why toggling annotationsEnabled reloads the document.
      annotationEditorMode: this._annotationsEnabled ? AnnotationEditorType.NONE : AnnotationEditorType.DISABLE
    });
    linkService.setViewer(pdfViewer);

    this._eventBus = eventBus;
    this._linkService = linkService;
    this._findController = findController;
    this._pdfViewer = pdfViewer;
    this._uiManager = null;

    eventBus.on('pagesinit', () => {
      pdfViewer.currentScaleValue = typeof this._zoom === 'number' ? this._zoom : this._zoom;
      if (this._rotation) {
        pdfViewer.pagesRotation = this._rotation;
      }
      if (this._currentPage > 1) {
        pdfViewer.currentPageNumber = this._currentPage;
      }
    });

    eventBus.on('pagechanging', (event) => {
      if (event.pageNumber === this._currentPage) {
        return;
      }
      this._currentPage = event.pageNumber;
      this._updatePageIndicator();
      this._scrollThumbIntoView(event.pageNumber);
      this._fire('page-changed', { page: event.pageNumber });
    });

    eventBus.on('scalechanging', (event) => {
      this._zoom = SYMBOLIC_ZOOM.includes(event.presetValue) ? event.presetValue : event.scale;
      this._syncZoomSelect();
      this._fire('zoom-changed', { zoom: String(this._zoom), scale: event.scale });
    });

    eventBus.on('rotationchanging', (event) => {
      this._rotation = ((event.pagesRotation % 360) + 360) % 360;
      this._fire('rotation-changed', { rotation: this._rotation });
    });

    eventBus.on('annotationeditoruimanager', (event) => {
      this._uiManager = event.uiManager;
      this._updateToolbarState();
      this._applyEditorParams();
    });

    eventBus.on('editingstateschanged', (event) => {
      const details = event.details || {};
      this._el.undo.disabled = !details.hasSomethingToUndo;
      this._el.redo.disabled = !details.hasSomethingToRedo;
      this._el.deleteSelected.disabled = !details.hasSelectedEditor;
      const dirty = !details.isEmpty;
      if (dirty !== this._dirty) {
        this._dirty = dirty;
        this._fire('annotations-changed', { dirty });
      }
    });

    eventBus.on('switchannotationeditormode', (event) => this.setTool(this._toolIdOf(event.mode)));

    eventBus.on('updatefindmatchescount', (event) => this._updateFindStatus(event));
    eventBus.on('updatefindcontrolstate', (event) => this._updateFindStatus(event));
  }

  _destroyDocument() {
    this._thumbToken++;
    if (this._pdfViewer) {
      try {
        this._pdfViewer.setDocument(null);
        this._pdfViewer.cleanup();
      } catch {
        // the viewer may already be torn down
      }
    }
    if (this._linkService) {
      try {
        this._linkService.setDocument(null);
      } catch {
        // ignore
      }
    }
    if (this._loadingTask) {
      this._loadingTask.destroy().catch(() => { /* already torn down */ });
      this._loadingTask = null;
    }
    this._pdfDoc = null;
    this._pdfViewer = null;
    this._eventBus = null;
    this._linkService = null;
    this._findController = null;
    this._uiManager = null;
    this._pageCount = 0;
    this._currentPage = 1;
    this._thumbEls = [];
    if (this._built) {
      this._el.thumbs.replaceChildren();
      this._el.viewer.replaceChildren();
    }
  }

  // ───────────────────────────────────────────────────────────────────────
  // Navigation / zoom / rotation
  // ───────────────────────────────────────────────────────────────────────

  goToPage(pageNumber) {
    const requested = Math.round(Number(pageNumber));
    const target = Math.min(Math.max(1, Number.isFinite(requested) ? requested : 1), this._pageCount || 1);
    if (this._pdfViewer && this._pdfDoc) {
      // Assigning the same number is a no-op for the mirrored state but still
      // re-aligns the page with the top of the viewport, which is what a user
      // expects when picking a page they are already partially looking at.
      // Let the resulting "pagechanging" event be the single source of truth,
      // otherwise the mirrored value would already match and the server-side
      // page-changed event would be suppressed.
      this._pdfViewer.currentPageNumber = target;
    } else {
      this._currentPage = target;
      this._updatePageIndicator();
    }
  }

  nextPage() { this.goToPage(this._currentPage + 1); }

  previousPage() { this.goToPage(this._currentPage - 1); }

  setZoom(value) {
    let next = value;
    if (typeof next === 'string' && !SYMBOLIC_ZOOM.includes(next)) {
      const numeric = Number.parseFloat(next);
      if (Number.isFinite(numeric)) {
        next = next.trim().endsWith('%') ? numeric / 100 : numeric;
      }
    }
    if (typeof next === 'number') {
      if (!Number.isFinite(next)) {
        return;
      }
      next = Math.min(MAX_SCALE, Math.max(MIN_SCALE, next));
    } else if (!SYMBOLIC_ZOOM.includes(next)) {
      return;
    }
    this._zoom = next;
    if (this._pdfViewer && this._pdfDoc) {
      // PDFViewer accepts both the symbolic names and a numeric string.
      this._pdfViewer.currentScaleValue = typeof next === 'number' ? String(next) : next;
    }
    this._syncZoomSelect();
  }

  zoomIn() {
    const current = this._pdfViewer ? this._pdfViewer.currentScale : (typeof this._zoom === 'number' ? this._zoom : 1);
    const next = ZOOM_STEPS.find((step) => step > current + 0.0001);
    this.setZoom(next !== undefined ? next : Math.min(MAX_SCALE, current * 1.1));
  }

  zoomOut() {
    const current = this._pdfViewer ? this._pdfViewer.currentScale : (typeof this._zoom === 'number' ? this._zoom : 1);
    const candidates = ZOOM_STEPS.filter((step) => step < current - 0.0001);
    const next = candidates.length ? candidates[candidates.length - 1] : Math.max(MIN_SCALE, current / 1.1);
    this.setZoom(next);
  }

  setRotation(degrees) {
    const normalized = ((Math.round(Number(degrees) / 90) * 90) % 360 + 360) % 360;
    this._rotation = normalized;
    if (this._pdfViewer && this._pdfDoc) {
      this._pdfViewer.pagesRotation = normalized;
      if (this._sidebarOpen) {
        this._buildThumbnails();
      }
    }
  }

  rotate(delta) { this.setRotation(this._rotation + Number(delta || 0)); }

  // ───────────────────────────────────────────────────────────────────────
  // Thumbnails sidebar
  // ───────────────────────────────────────────────────────────────────────

  toggleSidebar(force) {
    this._build();
    const open = force === undefined ? !this._sidebarOpen : !!force;
    if (open && !this._sidebarEnabled) {
      return;
    }
    this._sidebarOpen = open;
    this._el.sidebar.hidden = !open;
    this._el.sidebarToggle.setAttribute('aria-pressed', String(open));
    if (open && this._pdfDoc && !this._thumbEls.length) {
      this._buildThumbnails();
    }
  }

  async _buildThumbnails() {
    const token = ++this._thumbToken;
    const host = this._el.thumbs;
    host.replaceChildren();
    this._thumbEls = [];

    for (let number = 1; number <= this._pageCount; number += 1) {
      const button = document.createElement('button');
      button.className = 'hpv-thumb';
      button.type = 'button';
      button.setAttribute('aria-label', `${this._t('page', 'Page')} ${number}`);
      const canvas = document.createElement('canvas');
      const label = document.createElement('span');
      label.textContent = String(number);
      button.append(canvas, label);
      button.addEventListener('click', () => this.goToPage(number));
      host.append(button);
      this._thumbEls.push(button);

      try {
        const pdfPage = await this._pdfDoc.getPage(number);
        if (token !== this._thumbToken) {
          return;
        }
        const base = pdfPage.getViewport({ scale: 1, rotation: this._rotation });
        const viewport = pdfPage.getViewport({ scale: 150 / base.width, rotation: this._rotation });
        canvas.width = Math.floor(viewport.width);
        canvas.height = Math.floor(viewport.height);
        await pdfPage.render({
          canvasContext: canvas.getContext('2d', { alpha: false }),
          viewport
        }).promise;
      } catch (error) {
        console.error(`holon-pdf-viewer: thumbnail failed for page ${number}`, error);
      }
      if (token !== this._thumbToken) {
        return;
      }
    }
    this._updatePageIndicator();
  }

  _scrollThumbIntoView(pageNumber) {
    if (!this._sidebarOpen) {
      return;
    }
    const thumb = this._thumbEls[pageNumber - 1];
    if (thumb) {
      thumb.scrollIntoView({ block: 'nearest' });
    }
  }

  // ───────────────────────────────────────────────────────────────────────
  // Find
  // ───────────────────────────────────────────────────────────────────────

  toggleFindBar(force) {
    this._build();
    const open = force === undefined ? this._el.findbar.hidden : !!force;
    if (open && !this._searchEnabled) {
      return;
    }
    this._el.findbar.hidden = !open;
    this._el.findToggle.setAttribute('aria-pressed', String(open));
    if (open) {
      this._el.findInput.focus();
      this._el.findInput.select();
    } else if (this._eventBus) {
      this._eventBus.dispatch('findbarclose', { source: this });
      this._el.findStatus.textContent = '';
      this._el.findStatus.classList.remove('not-found');
    }
  }

  /** Public entry point also usable from the server side. */
  find(query) {
    this.toggleFindBar(true);
    this._el.findInput.value = query || '';
    this._dispatchFind('');
  }

  _dispatchFind(type, findPrevious) {
    if (!this._eventBus || !this._pdfDoc) {
      return;
    }
    const query = this._el.findInput.value || '';
    this._findQuery = query;
    if (!query.trim()) {
      this._eventBus.dispatch('findbarclose', { source: this });
      this._el.findStatus.textContent = '';
      this._el.findStatus.classList.remove('not-found');
      return;
    }
    this._eventBus.dispatch('find', {
      source: this,
      type,
      query,
      caseSensitive: this._findCaseSensitive,
      entireWord: false,
      highlightAll: true,
      findPrevious: !!findPrevious,
      matchDiacritics: false
    });
  }

  _updateFindStatus(event) {
    const status = this._el.status && this._el.findStatus;
    if (!status) {
      return;
    }
    const counts = event.matchesCount || { current: 0, total: 0 };
    const FindState = this._pdfjsViewer ? this._pdfjsViewer.FindState : null;

    if (FindState && event.state === FindState.NOT_FOUND) {
      status.textContent = this._t('notFound', 'Phrase not found');
      status.classList.add('not-found');
    } else if (FindState && event.state === FindState.PENDING) {
      status.textContent = this._t('searching', 'Searching…');
      status.classList.remove('not-found');
    } else if (counts.total > 0) {
      status.textContent = `${counts.current} ${this._t('ofMatches', 'of')} ${counts.total}`;
      status.classList.remove('not-found');
    } else {
      status.textContent = '';
      status.classList.remove('not-found');
    }

    this._fire('search-result', {
      query: this._findQuery,
      matches: counts.total || 0,
      current: counts.current || 0,
      page: this._currentPage
    });
  }

  // ───────────────────────────────────────────────────────────────────────
  // Annotation editing
  // ───────────────────────────────────────────────────────────────────────

  toggleEditBar(force) {
    this._build();
    const open = force === undefined ? this._el.editbar.hidden : !!force;
    if (open && !this._annotationsEnabled) {
      return;
    }
    this._el.editbar.hidden = !open;
    this._el.editToggle.setAttribute('aria-pressed', String(open));
    if (!open) {
      this.setTool('none');
    }
  }

  _editorTypeOf(toolId) {
    const types = this._pdfjs ? this._pdfjs.AnnotationEditorType : null;
    if (!types) {
      return null;
    }
    switch (toolId) {
    case 'freetext': return types.FREETEXT;
    case 'highlight': return types.HIGHLIGHT;
    case 'ink': return types.INK;
    case 'stamp': return types.STAMP;
    case 'none':
    default: return types.NONE;
    }
  }

  _toolIdOf(mode) {
    const types = this._pdfjs ? this._pdfjs.AnnotationEditorType : null;
    if (!types) {
      return 'none';
    }
    switch (mode) {
    case types.FREETEXT: return 'freetext';
    case types.HIGHLIGHT: return 'highlight';
    case types.INK: return 'ink';
    case types.STAMP: return 'stamp';
    default: return 'none';
    }
  }

  /**
   * Activates an annotation tool. Accepts {@code none}, {@code freetext},
   * {@code highlight}, {@code ink} or {@code stamp}.
   */
  setTool(toolId) {
    const id = TOOL_IDS.includes(toolId) ? toolId : 'none';
    if (!this._pdfViewer || !this._uiManager) {
      this._tool = id;
      return;
    }
    const mode = this._editorTypeOf(id);
    if (mode === null) {
      return;
    }
    try {
      this._pdfViewer.annotationEditorMode = { mode };
    } catch (error) {
      console.error('holon-pdf-viewer: could not switch annotation tool', error);
      return;
    }
    this._tool = id;
    for (const button of this.querySelectorAll('[data-tool]')) {
      button.setAttribute('aria-pressed', String(button.dataset.tool === id));
    }
    if (id !== 'none') {
      this.toggleEditBar(true);
    }
    this._updateParamsVisibility();
    this._applyEditorParams();
    this._fire('tool-changed', { tool: id });
  }

  _updateParamsVisibility() {
    const showParams = this._tool === 'freetext' || this._tool === 'ink' || this._tool === 'highlight';
    this._el.paramsGroup.hidden = !showParams;
    this._el.editorSize.hidden = this._tool === 'none';
    if (this._tool === 'freetext') {
      this._el.editorSize.min = '5';
      this._el.editorSize.max = '100';
    } else {
      this._el.editorSize.min = '1';
      this._el.editorSize.max = '20';
    }
    this._el.editorSizeLabel.textContent = this._el.editorSize.value;
  }

  _applyEditorParams() {
    if (!this._uiManager || !this._pdfjs) {
      return;
    }
    const params = this._pdfjs.AnnotationEditorParamsType;
    const color = this._el.editorColor.value;
    const size = Number.parseInt(this._el.editorSize.value, 10);
    this._el.editorSizeLabel.textContent = String(size);
    try {
      switch (this._tool) {
      case 'freetext':
        this._uiManager.updateParams(params.FREETEXT_COLOR, color);
        this._uiManager.updateParams(params.FREETEXT_SIZE, size);
        break;
      case 'ink':
        this._uiManager.updateParams(params.INK_COLOR, color);
        this._uiManager.updateParams(params.INK_THICKNESS, size);
        break;
      case 'highlight':
        this._uiManager.updateParams(params.HIGHLIGHT_COLOR, color);
        this._uiManager.updateParams(params.HIGHLIGHT_THICKNESS, size);
        break;
      default:
        break;
      }
    } catch (error) {
      console.error('holon-pdf-viewer: could not apply annotation parameters', error);
    }
  }

  /**
   * Drops a predefined rubber-stamp badge (PAID, APPROVED, …) onto the current
   * page as a real image annotation, so it survives {@link #save}/{@link #download}.
   *
   * @param preset a key of the built-in presets, or any free text to stamp
   * @param color optional CSS colour overriding the preset colour
   */
  async addStamp(preset, color) {
    if (!this._uiManager || !this._pdfViewer) {
      console.warn('holon-pdf-viewer: annotation editing is not enabled');
      return;
    }
    const key = String(preset || '').toLowerCase();
    const known = STAMP_PRESETS[key];
    const label = known ? known.label : String(preset || '').toUpperCase();
    if (!label) {
      return;
    }
    const stampColor = color || (known ? known.color : this._el.editorColor.value);

    try {
      // The image-stamp editor must own the current layer before an image can
      // be handed to it.
      this.setTool('stamp');
      await new Promise((resolve) => requestAnimationFrame(resolve));

      const blob = await renderStampImage(label, stampColor);
      const file = new File([blob], `${key || 'stamp'}.png`, { type: 'image/png' });
      const dataTransfer = new DataTransfer();
      dataTransfer.items.add(file);

      // AnnotationEditorUIManager#drop routes image MIME types to the stamp
      // editor; this is the only supported path for inserting one programmatically.
      this._uiManager.drop({
        dataTransfer,
        preventDefault() { /* synthetic */ },
        stopPropagation() { /* synthetic */ }
      });
      this._fire('stamp-added', { stamp: String(preset), page: this._currentPage });
    } catch (error) {
      console.error('holon-pdf-viewer: could not add the stamp', error);
      this._fire('pdf-error', { message: String(error && error.message ? error.message : error) });
    }
  }

  /** Discards every unsaved annotation by re-opening the document. */
  discardAnnotations() {
    this.reload();
  }

  // ───────────────────────────────────────────────────────────────────────
  // Save / download / print / fullscreen
  // ───────────────────────────────────────────────────────────────────────

  /** Serializes the document including the edited annotations. */
  async _serialize() {
    if (!this._pdfDoc) {
      return null;
    }
    // saveDocument() merges the annotation storage back into the PDF; plain
    // getData() would drop every edit.
    const data = this._annotationsEnabled ? await this._pdfDoc.saveDocument() : await this._pdfDoc.getData();
    return new Blob([data], { type: 'application/pdf' });
  }

  /**
   * Uploads the annotated document to the server endpoint published through the
   * {@code save-target} attribute.
   */
  async save() {
    if (!this._pdfDoc) {
      return;
    }
    if (!this._saveTarget) {
      console.warn('holon-pdf-viewer: no save target configured');
      return;
    }
    const previous = this._el.status.textContent;
    this._setStatus(this._t('saving', 'Saving…'), false);
    try {
      const blob = await this._serialize();
      const body = new FormData();
      body.append('file', blob, this._fileName || 'document.pdf');
      const response = await fetch(this._saveTarget, { method: 'POST', body, credentials: 'same-origin' });
      if (!response.ok) {
        throw new Error(`Save request failed with HTTP ${response.status}`);
      }
      this._setStatus(previous || '', false);
      this._dirty = false;
      this._fire('annotations-saved', { fileName: this._fileName, size: blob.size });
    } catch (error) {
      console.error('holon-pdf-viewer: save failed', error);
      this._setStatus(this._t('saveError', 'The document could not be saved.'), true);
      this._fire('pdf-error', { message: String(error && error.message ? error.message : error) });
    }
  }

  /** Downloads the document, annotations included. */
  async download() {
    if (!this._pdfDoc) {
      return;
    }
    try {
      const blob = await this._serialize();
      const url = URL.createObjectURL(blob);
      const anchor = document.createElement('a');
      anchor.href = url;
      anchor.download = this._fileName || 'document.pdf';
      anchor.style.display = 'none';
      document.body.append(anchor);
      anchor.click();
      anchor.remove();
      setTimeout(() => URL.revokeObjectURL(url), 10000);
      this._fire('downloaded', { fileName: this._fileName });
    } catch (error) {
      console.error('holon-pdf-viewer: download failed', error);
      this._fire('pdf-error', { message: String(error && error.message ? error.message : error) });
    }
  }

  /**
   * Prints the document by rasterising every page at 150 DPI into a hidden
   * same-origin frame. Annotations are rendered from the annotation storage, so
   * unsaved edits are included.
   */
  async print() {
    if (!this._pdfDoc) {
      return;
    }
    const previous = this._el.status.textContent;
    this._setStatus(this._t('preparingPrint', 'Preparing print…'), false);

    const iframe = document.createElement('iframe');
    iframe.setAttribute('aria-hidden', 'true');
    iframe.style.cssText = 'position:fixed;right:0;bottom:0;width:1px;height:1px;border:0;opacity:0;';
    document.body.append(iframe);

    try {
      const doc = iframe.contentDocument;
      const printScale = 150 / 72;
      const annotationMode = this._pdfjs.AnnotationMode.ENABLE_STORAGE;

      const first = await this._pdfDoc.getPage(1);
      const firstViewport = first.getViewport({ scale: 1, rotation: this._rotation });
      const landscape = firstViewport.width > firstViewport.height;

      doc.open();
      doc.write(`<!DOCTYPE html><html><head><meta charset="utf-8"><title>${this._escapeHtml(this._fileName)}</title>
        <style>
          @page { size: ${landscape ? 'landscape' : 'portrait'}; margin: 0; }
          html, body { margin: 0; padding: 0; }
          img { display: block; width: 100%; page-break-after: always; break-after: page; }
          img:last-child { page-break-after: auto; break-after: auto; }
        </style></head><body></body></html>`);
      doc.close();

      for (let number = 1; number <= this._pageCount; number += 1) {
        const pdfPage = await this._pdfDoc.getPage(number);
        const viewport = pdfPage.getViewport({ scale: printScale, rotation: this._rotation });
        const canvas = doc.createElement('canvas');
        canvas.width = Math.floor(viewport.width);
        canvas.height = Math.floor(viewport.height);
        const context = canvas.getContext('2d', { alpha: false });
        context.fillStyle = '#ffffff';
        context.fillRect(0, 0, canvas.width, canvas.height);
        await pdfPage.render({ canvasContext: context, viewport, annotationMode }).promise;

        const img = doc.createElement('img');
        img.src = canvas.toDataURL('image/jpeg', 0.92);
        await new Promise((resolve) => {
          img.onload = resolve;
          img.onerror = resolve;
          doc.body.append(img);
        });
        canvas.width = 0;
        canvas.height = 0;
      }

      this._setStatus(previous || '', false);
      iframe.contentWindow.focus();
      iframe.contentWindow.print();
      this._fire('printed', { pages: this._pageCount });
    } catch (error) {
      console.error('holon-pdf-viewer: printing failed', error);
      this._setStatus(this._t('printError', 'The document could not be printed.'), true);
      this._fire('pdf-error', { message: String(error && error.message ? error.message : error) });
    } finally {
      // Safari aborts the job if the frame disappears while the dialog is open.
      setTimeout(() => iframe.remove(), 1000);
    }
  }

  toggleFullscreen(force) {
    const isFullscreen = document.fullscreenElement === this;
    const next = force === undefined ? !isFullscreen : !!force;
    if (next && !isFullscreen) {
      const request = this.requestFullscreen || this.webkitRequestFullscreen;
      if (request) {
        Promise.resolve(request.call(this)).catch((error) =>
          console.error('holon-pdf-viewer: fullscreen request rejected', error));
      }
    } else if (!next && isFullscreen) {
      document.exitFullscreen().catch(() => { /* already exited */ });
    }
  }

  // ───────────────────────────────────────────────────────────────────────
  // Helpers
  // ───────────────────────────────────────────────────────────────────────

  _escapeHtml(value) {
    return String(value || '').replace(/[&<>"']/g, (char) => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    })[char]);
  }

  _fire(type, detail) {
    this.dispatchEvent(new CustomEvent(type, { detail, bubbles: false, composed: false }));
  }
}

if (!customElements.get('holon-pdf-viewer')) {
  customElements.define('holon-pdf-viewer', HolonPdfViewer);
}
