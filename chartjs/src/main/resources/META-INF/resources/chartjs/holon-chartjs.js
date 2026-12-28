// ─── CDN loader (singleton) ───────────────────────────────────────────────────
// Chart.js is loaded once from CDN and cached; subsequent calls reuse the same
// promise so the <script> tag is never injected more than once.
const CHART_JS_CDN = 'https://cdn.jsdelivr.net/npm/chart.js@4.6.3/dist/chart.umd.min.js';
let _chartJsReady = null;

function ensureChartJs() {
  if (_chartJsReady) {
    return _chartJsReady;
  }
  _chartJsReady = new Promise((resolve, reject) => {
    if (window.Chart) {
      resolve(window.Chart);
      return;
    }
    const script = document.createElement('script');
    script.src = CHART_JS_CDN;
    script.onload = () => resolve(window.Chart);
    script.onerror = (err) => reject(new Error(`Failed to load Chart.js from CDN: ${err}`));
    document.head.appendChild(script);
  });
  return _chartJsReady;
}

const VAADIN_SERIES_PALETTE = [
  '#2f7ed8',
  '#0d233a',
  '#8bbc21',
  '#910000',
  '#1aadce',
  '#492970',
  '#f28f43',
  '#77a1e5',
  '#c42525',
  '#a6c96a'
];

// ─── Shadow-DOM CSS ──────────────────────────────────────────────────────────
// :host must be display:block so that percentage heights on children resolve
// against the explicit width/height Vaadin places on the host element via
// inline style (e.g. style="width:600px;height:600px").
// Without this the container div has height:0 → canvas height:0 → invisible.
//
// max-width:100% ensures the host never overflows its layout parent.  When the
// viewport is narrower than any explicit pixel width (e.g. on mobile), the host
// shrinks to fit, which shrinks the inner div (width:100%), which triggers
// Chart.js's ResizeObserver so the canvas is re-drawn at the correct size.
// Without this, responsive:true in Chart.js has no effect on mobile because
// the container never changes size and the ResizeObserver never fires.
const SHADOW_STYLES = `
  :host { display: block; overflow: hidden; max-width: 100%; }
  div   { width: 100%; height: 100%; position: relative; overflow: hidden; }
`;

class HolonChartJs extends HTMLElement {
  constructor() {
    super();

    // ── instance state ─────────────���────────────────────────────────────────
    this._chart = null;
    this._renderScheduled = false;

    // Data held as plain instance fields – NOT as HTML attributes.
    // Vaadin Flow's setProperty() calls the JS property setter which stores
    // the value here and schedules a microtask render (Lit-style batching).
    this._chartType = null;
    this._dataJson = null;
    this._optionsJson = null;
    this._themeFrame = null;
    this._themeSignature = '';
    this._themeObserver = new MutationObserver(() => this._scheduleThemeRefresh());
    this._stylesheetLoaded = event => {
      if (event.target instanceof HTMLLinkElement && event.target.rel === 'stylesheet') {
        this._scheduleThemeRefresh();
      }
    };

    // ── shadow DOM ─────────────────────────��────────────────────────────────
    const root = this.attachShadow({ mode: 'open' });

    const style = document.createElement('style');
    style.textContent = SHADOW_STYLES;

    this._container = document.createElement('div');
    this._canvas = document.createElement('canvas');
    this._container.appendChild(this._canvas);

    root.appendChild(style);
    root.appendChild(this._container);
  }

  // ── lifecycle ──────────────────────────────────────────────────────────────

  connectedCallback() {
    this._themeObserver.observe(document.documentElement, { attributes: true });
    this._themeObserver.observe(document.head, { childList: true, subtree: true, attributes: true,
      attributeFilter: ['href', 'media', 'disabled'] });
    document.addEventListener('load', this._stylesheetLoaded, true);
    // Handle the case where Vaadin set properties before the custom-element
    // class was registered (the "upgrade" timing problem).
    this._upgradePredefinedProperties();
    // Schedule a render; if properties are already present (upgrade case or
    // re-attach) the chart is built in the next microtask.
    this._scheduleRender();
  }

  disconnectedCallback() {
    this._themeObserver.disconnect();
    document.removeEventListener('load', this._stylesheetLoaded, true);
    cancelAnimationFrame(this._themeFrame);
    this._themeFrame = null;
    this._destroyChart();
  }

  // ── property accessors ────────────────────────────────────────────────────
  // Vaadin Flow calls `element.setProperty("chartType", …)` which invokes
  // these setters.  We store values locally and schedule a batched render so
  // that all three properties are applied before the chart is (re-)created.

  set chartType(value) {
    this._chartType = value;
    this._scheduleRender();
  }

  get chartType() {
    return this._chartType;
  }

  set dataJson(value) {
    this._dataJson = value;
    this._scheduleRender();
  }

  get dataJson() {
    return this._dataJson;
  }

  set optionsJson(value) {
    this._optionsJson = (value == null || value === '') ? null : value;
    this._scheduleRender();
  }

  get optionsJson() {
    return this._optionsJson;
  }

  // ── render scheduling (microtask batching) ────────────────────────────────

  /**
   * Schedule a single refreshChart() call at end of the current microtask
   * queue.  Multiple property writes in the same synchronous JS task therefore
   * trigger only ONE chart build.
   */
  _scheduleRender() {
    if (!this.isConnected || this._renderScheduled) {
      return;
    }
    this._renderScheduled = true;
    Promise.resolve().then(() => {
      if (this._renderScheduled) {
        this._renderScheduled = false;
        this.refreshChart();
      }
    });
  }

  // ── property-upgrade helper ─────────────────────────────────────────────────

  _upgradePredefinedProperties() {
    this._upgradeProperty('chartType');
    this._upgradeProperty('dataJson');
    this._upgradeProperty('optionsJson');
  }

  /**
   * If Vaadin set a property as an own property on the element before the
   * custom-element class was registered, that own property shadows the
   * prototype setter.  Delete + re-assign funnels the value through the setter.
   */
  _upgradeProperty(propertyName) {
    if (!Object.prototype.hasOwnProperty.call(this, propertyName)) {
      return;
    }
    const value = this[propertyName];
    delete this[propertyName];
    this[propertyName] = value;
  }

  // ── public render API (also called via callJsFunction from Java) ──────────

  async refreshChart() {
    // Cancel any microtask render that is already queued – this call IS the
    // render (prevents a double-render when callJsFunction + microtask race).
    this._renderScheduled = false;

    const chartType = this._chartType;
    const dataJson = this._dataJson;
    const optionsJson = this._optionsJson;

    if (!chartType || !dataJson) {
      return;
    }

    let Chart;
    try {
      Chart = await ensureChartJs();
    } catch (err) {
      // eslint-disable-next-line no-console
      console.error('holon-chartjs: could not load Chart.js from CDN', err);
      return;
    }

    const parsedData = this._tryParseJson(dataJson, 'data');
    if (parsedData === null) {
      return;
    }

    const parsedOptions = optionsJson ? this._tryParseJson(optionsJson, 'options') : undefined;
    if (optionsJson && parsedOptions === null) {
      return;
    }

    this._themeSignature = this._readThemeSignature();
    this._applyDefaultPalette(parsedData, chartType);
    const effectiveOptions = this._mergeVaadinLikeDefaults(parsedOptions || {});

    this._destroyChart();

    const context = this._canvas.getContext('2d');
    this._chart = new Chart(context, {
      type: chartType,
      data: parsedData,
      options: effectiveOptions
    });
  }

  // Resolve CSS Color 4 values through canvas: Chart.js's colour helper expects sRGB.
  _themeColor(token) {
    const value = getComputedStyle(this).getPropertyValue(token).trim();
    if (!value) {
      return undefined;
    }
    const probe = document.createElement('span');
    probe.style.color = `var(${token})`;
    probe.hidden = true;
    this.shadowRoot.appendChild(probe);
    const color = getComputedStyle(probe).color;
    probe.remove();
    const context = document.createElement('canvas').getContext('2d');
    context.fillStyle = color;
    context.fillRect(0, 0, 1, 1);
    const [red, green, blue, alpha] = context.getImageData(0, 0, 1, 1).data;
    return alpha === 255
      ? `#${[red, green, blue].map(channel => channel.toString(16).padStart(2, '0')).join('')}`
      : `rgba(${red}, ${green}, ${blue}, ${alpha / 255})`;
  }

  _palette() {
    const tokens = ['--brand-text', '--brand-700', '--ok', '--warn', '--accent-violet',
      '--err', '--brand-300', '--brand-900', '--ok-dark', '--warn-text'];
    return tokens.map((token, index) =>
      this._themeColor(`--chart-series-${index + 1}`) || this._themeColor(token) || VAADIN_SERIES_PALETTE[index]);
  }

  _readThemeSignature() {
    const style = getComputedStyle(this);
    return JSON.stringify([this._palette(), this._themeColor('--text-secondary'),
      this._themeColor('--zinc-200'), style.fontFamily, style.getPropertyValue('--native-font')]);
  }

  _scheduleThemeRefresh() {
    if (!this.isConnected || this._themeFrame !== null) {
      return;
    }
    this._themeFrame = requestAnimationFrame(() => {
      this._themeFrame = null;
      const signature = this._readThemeSignature();
      if (!this._chart || signature === this._themeSignature) {
        return;
      }
      this._themeSignature = signature;
      const source = this._tryParseJson(this._dataJson, 'data');
      const options = this._optionsJson ? this._tryParseJson(this._optionsJson, 'options') : {};
      if (source === null || options === null) {
        return;
      }
      const themed = structuredClone(source);
      this._applyDefaultPalette(themed, this._chartType);
      this._chart.data.datasets.forEach((dataset, index) => {
        for (const property of ['backgroundColor', 'borderColor']) {
          if (source.datasets[index]?.[property] === undefined && themed.datasets[index]) {
            dataset[property] = themed.datasets[index][property];
          }
        }
      });
      this._chart.options = this._mergeVaadinLikeDefaults(options);
      this._chart.update('none');
    });
  }

  _applyDefaultPalette(data, chartType) {
    if (!data || !Array.isArray(data.datasets)) {
      return;
    }
    const pieLike = chartType === 'pie' || chartType === 'doughnut' || chartType === 'polarArea';
    const palette = this._palette();
    data.datasets.forEach((dataset, datasetIndex) => {
      if (!dataset) {
        return;
      }
      const baseColor = palette[datasetIndex % palette.length];
      const points = Array.isArray(dataset.data) && dataset.data.length > 0 ? dataset.data.length : 1;
      if (dataset.backgroundColor === undefined) {
        dataset.backgroundColor = pieLike
          ? this._paletteSeries(points, 0.65)
          : this._toRgba(baseColor, 0.65);
      }
      if (dataset.borderColor === undefined) {
        dataset.borderColor = pieLike
          ? this._paletteSeries(points, 1)
          : baseColor;
      }
      if (dataset.borderWidth === undefined) {
        dataset.borderWidth = 1;
      }
    });
  }

  _mergeVaadinLikeDefaults(options) {
    const target = options || {};
    const text = this._themeColor('--text-secondary');
    const grid = this._themeColor('--zinc-200');
    if (text) {
      this._setDefaultNested(target, ['color'], text);
      this._setDefaultNested(target, ['plugins', 'legend', 'labels', 'color'], text);
      this._setDefaultNested(target, ['plugins', 'title', 'color'], text);
    }
    const style = getComputedStyle(this);
    this._setDefaultNested(target, ['font', 'family'],
      style.getPropertyValue('--native-font').trim() || style.fontFamily);
    const cartesian = ['bar', 'line', 'scatter', 'bubble'].includes(this._chartType);
    const scales = target.scales || (cartesian ? { x: {}, y: {} } : {});
    for (const [id, scale] of Object.entries(scales)) {
      if (scale === false) {
        continue;
      }
      if (text) {
        this._setDefaultNested(target, ['scales', id, 'ticks', 'color'], text);
        this._setDefaultNested(target, ['scales', id, 'title', 'color'], text);
      }
      if (grid) {
        this._setDefaultNested(target, ['scales', id, 'grid', 'color'], grid);
        this._setDefaultNested(target, ['scales', id, 'border', 'color'], grid);
      }
    }
    this._setDefaultNested(target, ['responsive'], true);
    this._setDefaultNested(target, ['maintainAspectRatio'], false);
    this._setDefaultNested(target, ['plugins', 'legend', 'display'], true);
    this._setDefaultNested(target, ['plugins', 'tooltip', 'mode'], 'index');
    this._setDefaultNested(target, ['plugins', 'tooltip', 'intersect'], false);
    this._setDefaultNested(target, ['interaction', 'mode'], 'index');
    this._setDefaultNested(target, ['interaction', 'intersect'], false);
    return target;
  }

  _setDefaultNested(target, path, value) {
    let current = target;
    for (let i = 0; i < path.length - 1; i += 1) {
      const segment = path[i];
      if (current[segment] === undefined) {
        current[segment] = {};
      } else if (typeof current[segment] !== 'object' || current[segment] === null || Array.isArray(current[segment])) {
        return;
      }
      current = current[segment];
    }
    const leaf = path[path.length - 1];
    if (current[leaf] === undefined) {
      current[leaf] = value;
    }
  }

  _paletteSeries(size, alpha) {
    const result = [];
    const palette = this._palette();
    for (let i = 0; i < size; i += 1) {
      const color = palette[i % palette.length];
      result.push(this._toRgba(color, alpha));
    }
    return result;
  }

  _toRgba(hex, alpha) {
    const normalized = (hex || '').replace('#', '');
    const expanded = normalized.length === 3
      ? normalized.split('').map((segment) => segment + segment).join('')
      : normalized;
    if (!/^[\da-fA-F]{6}$/.test(expanded)) {
      return hex;
    }
    const red = Number.parseInt(expanded.substring(0, 2), 16);
    const green = Number.parseInt(expanded.substring(2, 4), 16);
    const blue = Number.parseInt(expanded.substring(4, 6), 16);
    return `rgba(${red}, ${green}, ${blue}, ${alpha})`;
  }

  _tryParseJson(value, name) {
    try {
      return JSON.parse(value);
    } catch (error) {
      // eslint-disable-next-line no-console
      console.error(`Invalid Chart.js ${name} JSON for holon-chartjs`, error);
      return null;
    }
  }

  _destroyChart() {
    if (this._chart) {
      this._chart.destroy();
      this._chart = null;
    }
  }
}

if (!customElements.get('holon-chartjs')) {
  customElements.define('holon-chartjs', HolonChartJs);
}
