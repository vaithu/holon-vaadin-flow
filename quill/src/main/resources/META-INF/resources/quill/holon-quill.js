/*
 * holon-quill: Vaadin Flow custom element wrapping Quill 2 (BSD-3-Clause),
 * which is vendored next to this file (quill.js, quill.snow.css).
 *
 * Light DOM on purpose: Quill's snow theme stylesheet targets global class
 * names (.ql-toolbar, .ql-editor ...) and is loaded once via @StyleSheet.
 */
const BASIC_SETS = {
  basic: [
    ['bold', 'italic', 'underline'],
    [{ list: 'ordered' }, { list: 'bullet' }],
    ['link', 'clean']
  ],
  minimal: [['bold', 'italic', 'underline']]
};

function toolbarFor(preset, colors) {
  if (BASIC_SETS[preset]) { return BASIC_SETS[preset]; }
  return [
    ['undo', 'redo'],
    ['bold', 'italic', 'underline', 'strike'],
    [{ header: 1 }, { header: 2 }, { header: 3 }],
    [{ script: 'sub' }, { script: 'super' }],
    [{ list: 'ordered' }, { list: 'bullet' }, { indent: '-1' }, { indent: '+1' }],
    [{ color: colors }, { background: colors }],
    [{ align: '' }, { align: 'center' }, { align: 'right' }],
    ['image', 'link'],
    ['blockquote', 'code-block'],
    ['clean']
  ];
}

// Same keys as Vaadin's RichTextEditorI18n, mapped to the toolbar control they label.
const TOOLTIPS = {
  undo: ['.ql-undo', 'Undo'],
  redo: ['.ql-redo', 'Redo'],
  bold: ['.ql-bold', 'Bold'],
  italic: ['.ql-italic', 'Italic'],
  underline: ['.ql-underline', 'Underline'],
  strike: ['.ql-strike', 'Strike through'],
  h1: ['.ql-header[value="1"]', 'Heading 1'],
  h2: ['.ql-header[value="2"]', 'Heading 2'],
  h3: ['.ql-header[value="3"]', 'Heading 3'],
  subscript: ['.ql-script[value="sub"]', 'Subscript'],
  superscript: ['.ql-script[value="super"]', 'Superscript'],
  listOrdered: ['.ql-list[value="ordered"]', 'Ordered list'],
  listBullet: ['.ql-list[value="bullet"]', 'Bullet list'],
  outdent: ['.ql-indent[value="-1"]', 'Decrease indent'],
  indent: ['.ql-indent[value="+1"]', 'Increase indent'],
  color: ['.ql-color', 'Text color'],
  background: ['.ql-background', 'Background color'],
  alignLeft: ['.ql-align[value=""]', 'Left align'],
  alignCenter: ['.ql-align[value="center"]', 'Center align'],
  alignRight: ['.ql-align[value="right"]', 'Right align'],
  image: ['.ql-image', 'Image'],
  link: ['.ql-link', 'Link'],
  blockquote: ['.ql-blockquote', 'Blockquote'],
  codeBlock: ['.ql-code-block', 'Code block'],
  clean: ['.ql-clean', 'Clear formatting']
};

// Output alignment as text-align styles (the format Vaadin's Rich Text Editor uses) instead of ql-align-* classes.
window.Quill.register(window.Quill.import('attributors/style/align'), true);
Object.assign(window.Quill.import('ui/icons'), {
  undo: '<svg viewbox="0 0 18 18"><polygon class="ql-fill ql-stroke" points="6 10 4 12 2 10 6 10"></polygon>'
    + '<path class="ql-stroke" d="M8.09,13.91A4.6,4.6,0,0,0,9,14,5,5,0,1,0,4,9"></path></svg>',
  redo: '<svg viewbox="0 0 18 18"><polygon class="ql-fill ql-stroke" points="12 10 14 12 16 10 12 10"></polygon>'
    + '<path class="ql-stroke" d="M9.91,13.91A4.6,4.6,0,0,1,9,14a5,5,0,1,1,5-5"></path></svg>'
});

const LAYOUT_STYLE_ID = 'holon-quill-layout';
if (!document.getElementById(LAYOUT_STYLE_ID)) {
  const style = document.createElement('style');
  style.id = LAYOUT_STYLE_ID;
  style.textContent = `
    holon-quill { display: flex; flex-direction: column; min-height: 10rem; max-width: 100%; box-sizing: border-box; }
    holon-quill .ql-toolbar { flex: none; }
    holon-quill .ql-container { flex: 1 1 auto; min-height: 0; font: inherit; color: inherit; }
    holon-quill .ql-editor { color: inherit; }
    holon-quill[readonly] .ql-toolbar { display: none; }
    holon-quill[theme~="no-border"] .ql-toolbar,
    holon-quill[theme~="no-border"] .ql-container { border-width: 0; }
    holon-quill[theme~="compact"] .ql-toolbar { padding: 2px 4px; }
    holon-quill[theme~="compact"] .ql-toolbar button { width: 24px; height: 22px; padding: 2px 4px; }
    holon-quill[theme~="compact"] .ql-editor { padding: 6px 10px; font-size: 0.875em; }
  `;
  document.head.appendChild(style);
}

const DEFAULT_DELAY_MS = 250;
const EMPTY_DELTA = '[{"insert":"\\n"}]';

class HolonQuill extends HTMLElement {
  constructor() {
    super();
    this._quill = null;
    this._value = '';
    this._readonly = false;
    this._placeholder = '';
    this._toolbar = 'full';
    this._colors = [];
    this._i18n = {};
    this._mode = 'lazy';
    this._delay = DEFAULT_DELAY_MS;
    this._deltaSync = false;
    this._timer = null;
    this._dirty = false;
    this._lastEmitted = '';
  }

  get value() { return this._value; }
  set value(v) {
    v = v == null ? '' : String(v);
    if (v === this._value) { return; }
    this._value = v;
    this._lastEmitted = v;
    this._renderValue();
  }

  get delta() { return this._quill ? JSON.stringify(this._quill.getContents().ops) : EMPTY_DELTA; }
  set delta(d) {
    if (!this._quill || !d || d === this.delta) { return; }
    this._quill.setContents(JSON.parse(d), 'silent');
    this._dirty = true;
    this._flush();
  }

  get deltaSync() { return this._deltaSync; }
  set deltaSync(s) {
    this._deltaSync = !!s;
    if (this._deltaSync) { this._emitDelta(); }
  }

  get readonly() { return this._readonly; }
  set readonly(r) {
    this._readonly = !!r;
    this.toggleAttribute('readonly', this._readonly);
    if (this._quill) { this._quill.enable(!this._readonly); }
  }

  get placeholder() { return this._placeholder; }
  set placeholder(p) {
    this._placeholder = p || '';
    if (this._quill) { this._quill.root.setAttribute('data-placeholder', this._placeholder); }
  }

  get toolbar() { return this._toolbar; }
  set toolbar(t) {
    t = t || 'full';
    if (t === this._toolbar) { return; }
    this._toolbar = t;
    if (this._quill) { this._build(); }
  }

  get colorOptions() { return JSON.stringify(this._colors); }
  set colorOptions(c) {
    this._colors = c ? JSON.parse(c) : [];
    if (this._quill) { this._build(); }
  }

  get i18n() { return JSON.stringify(this._i18n); }
  set i18n(i) {
    this._i18n = i ? JSON.parse(i) : {};
    if (this._quill) { this._applyTooltips(); }
  }

  get valueChangeMode() { return this._mode; }
  set valueChangeMode(m) { this._mode = (m || 'lazy').toLowerCase(); }

  get valueChangeTimeout() { return this._delay; }
  set valueChangeTimeout(t) { this._delay = Number(t) >= 0 ? Number(t) : DEFAULT_DELAY_MS; }

  connectedCallback() {
    // Properties set by Flow before the element was upgraded shadow the accessors.
    ['value', 'readonly', 'placeholder', 'toolbar', 'colorOptions', 'i18n', 'valueChangeMode',
      'valueChangeTimeout', 'deltaSync'].forEach((p) => {
      if (Object.prototype.hasOwnProperty.call(this, p)) {
        const v = this[p];
        delete this[p];
        this[p] = v;
      }
    });
    if (!this._quill) { this._build(); }
  }

  disconnectedCallback() {
    this._flush();
  }

  _build() {
    this._dirty = this._dirty || this._timer !== null;
    this._flush();
    this.textContent = '';
    const editorEl = document.createElement('div');
    this.append(editorEl);
    this._quill = new window.Quill(editorEl, {
      theme: 'snow',
      modules: {
        history: { userOnly: true },
        toolbar: {
          container: toolbarFor(this._toolbar, this._colors),
          handlers: {
            undo() { this.quill.history.undo(); },
            redo() { this.quill.history.redo(); }
          }
        }
      },
      readOnly: this._readonly,
      placeholder: this._placeholder
    });
    this._quill.on('text-change', (delta, old, source) => {
      if (source === 'user') { this._scheduleChange(); }
    });
    this._quill.root.addEventListener('blur', () => this._flush());
    this._applyTooltips();
    this._renderValue();
  }

  _applyTooltips() {
    const bar = this.querySelector('.ql-toolbar');
    if (!bar) { return; }
    Object.keys(TOOLTIPS).forEach((key) => {
      const [selector, fallback] = TOOLTIPS[key];
      const text = this._i18n[key] || fallback;
      bar.querySelectorAll(selector).forEach((el) => {
        el.setAttribute('title', text);
        el.setAttribute('aria-label', text);
      });
    });
  }

  _renderValue() {
    if (!this._quill) { return; }
    if (this._currentHtml() !== this._value) {
      this._quill.setContents(this._quill.clipboard.convert({ html: this._value }), 'silent');
    }
    this._emitDelta();
  }

  _currentHtml() {
    const q = this._quill;
    if (!q || q.getLength() <= 1 && !q.root.querySelector('img,video,iframe')) { return ''; }
    return q.getSemanticHTML().replace(/&nbsp;/g, ' ');
  }

  _emitDelta() {
    if (this._deltaSync && this._quill) {
      this.dispatchEvent(new CustomEvent('delta-changed', { detail: { value: this.delta } }));
    }
  }

  _scheduleChange() {
    this._dirty = true;
    clearTimeout(this._timer);
    this._timer = null;
    if (this._mode === 'on_blur' || this._mode === 'on_change') { return; }
    if (this._mode === 'eager') {
      this._flush();
    } else {
      this._timer = setTimeout(() => this._flush(), this._delay);
    }
  }

  _flush() {
    clearTimeout(this._timer);
    this._timer = null;
    if (!this._dirty) { return; }
    this._dirty = false;
    const html = this._currentHtml();
    this._emitDelta();
    if (html === this._lastEmitted) { return; }
    this._lastEmitted = html;
    this._value = html;
    this.dispatchEvent(new CustomEvent('value-changed', { detail: { value: html } }));
  }

  focus() {
    if (this._quill) { this._quill.focus(); }
  }
}

if (!customElements.get('holon-quill')) {
  customElements.define('holon-quill', HolonQuill);
}
