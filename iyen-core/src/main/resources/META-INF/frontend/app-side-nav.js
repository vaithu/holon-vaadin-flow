/**
 * <app-side-nav> — the application navigation drawer, rendered entirely in the browser from a JSON model.
 *
 * Why it exists: a Flow SideNav keeps one server-side component per item (plus one per icon), for every UI, so a
 * menu of a hundred entries costs tens of kilobytes of server heap per user. The menu is the same for every user, so
 * here the server holds one element and one shared JSON string, and the browser builds the official
 * <vaadin-side-nav> from it. Active-item highlighting, parent auto-expansion, keyboard use and link navigation are
 * the web component's own.
 *
 * The element is the .sidenav-host: it renders into its light DOM, so every selector of menu.css applies unchanged
 * (search field, collapse toggle, item parts, theme classes, collapsed state).
 *
 * ── Properties (set from Java, see AppSideNav) ──────────────────────────────────────────────────────────────
 *   model              JSON array of { label, path?, icon?, src?, children?: [...] }
 *                      icon: a custom icon-set name; src: an SVG URL such as "assets/lucide/house.svg"
 *   brand              text shown above the menu (optional)
 *   footer             text shown below the menu (optional)
 *   searchPlaceholder  shows a filter field when set
 *   collapsible        shows the collapse toggle at the bottom
 */
import '@vaadin/side-nav/src/vaadin-side-nav.js';
import '@vaadin/side-nav/src/vaadin-side-nav-item.js';
import '@vaadin/text-field/src/vaadin-text-field.js';
import '@vaadin/button/src/vaadin-button.js';
import '@vaadin/icon/src/vaadin-icon.js';
import '@vaadin/tooltip/src/vaadin-tooltip.js';

class AppSideNav extends HTMLElement {
  constructor() {
    super();
    this._model = '[]';
    this._brand = null;
    this._footer = null;
    this._searchPlaceholder = null;
    this._collapsible = false;
    this._navLabel = null;
    this._collapseLabel = 'Collapse navigation';
    this._expandLabel = 'Expand navigation';
    this._tips = [];
    this._entries = [];
    this._autoExpanded = new Set();
    this._scheduled = false;
    this._filterTimer = null;
  }

  set navLabel(value) { this._navLabel = value; this._schedule(); }
  get navLabel() { return this._navLabel; }
  set collapseLabel(value) { this._collapseLabel = value; this._schedule(); }
  get collapseLabel() { return this._collapseLabel; }
  set expandLabel(value) { this._expandLabel = value; this._schedule(); }
  get expandLabel() { return this._expandLabel; }

  set model(value) { this._model = value || '[]'; this._schedule(); }
  get model() { return this._model; }
  set brand(value) { this._brand = value; this._schedule(); }
  get brand() { return this._brand; }
  set footer(value) { this._footer = value; this._schedule(); }
  get footer() { return this._footer; }
  set searchPlaceholder(value) { this._searchPlaceholder = value; this._schedule(); }
  get searchPlaceholder() { return this._searchPlaceholder; }
  set collapsible(value) { this._collapsible = !!value; this._schedule(); }
  get collapsible() { return this._collapsible; }
  set sections(value) { this._sections = !!value; this._schedule(); }
  get sections() { return this._sections; }

  connectedCallback() {
    // Values the server set before this class was defined sit on the element as own properties and would shadow
    // the accessors above: move them back through the setters.
    ['model', 'brand', 'footer', 'searchPlaceholder', 'collapsible', 'sections', 'collapsed', 'navLabel', 'collapseLabel',
      'expandLabel'].forEach(name => {
      if (Object.prototype.hasOwnProperty.call(this, name)) {
        const value = this[name];
        delete this[name];
        this[name] = value;
      }
    });
    this.classList.add('sidenav-host');
    this._onNavigate = () => setTimeout(() => this._syncCurrent(), 0);
    ['vaadin-router-go', 'vaadin-navigated', 'popstate'].forEach(n => window.addEventListener(n, this._onNavigate));
    this._schedule();
  }

  disconnectedCallback() {
    if (this._onNavigate) {
      ['vaadin-router-go', 'vaadin-navigated', 'popstate'].forEach(n => window.removeEventListener(n, this._onNavigate));
    }
  }

  // Highlights the item for the current URL and opens its parents. Without an exact match the closest item is
  // used: the one whose path is the longest prefix of the URL (first one on a tie), so /quotations/new keeps
  // "Quotations" selected.
  _syncCurrent() {
    const norm = p => { const s = p.replace(/\/+$/, ''); return s === '' ? '/' : s; };
    const here = norm(location.pathname);
    if (this._forced) { this._forced.removeAttribute('current'); this._forced = null; }
    let exact = null, best = null, bestLength = -1;
    this.querySelectorAll('vaadin-side-nav-item[path]').forEach(el => {
      let p;
      try { p = norm(new URL(el.getAttribute('path'), document.baseURI).pathname); } catch (e) { return; }
      if (p === here) { if (!exact) exact = el; return; }
      if (p !== '/' && here.startsWith(p + '/') && p.length > bestLength) { best = el; bestLength = p.length; }
    });
    const target = exact || best;
    if (!target) return;
    if (!exact) { target.setAttribute('current', ''); this._forced = target; }
    for (let a = target.parentElement; a && a !== this; a = a.parentElement) {
      if (a.localName === 'vaadin-side-nav-item') a.setAttribute('expanded', '');
      else if (a.localName === 'vaadin-side-nav') a.removeAttribute('collapsed');
    }
  }

  // Several properties arrive together from the server: build once, after all of them are set.
  _schedule() {
    if (!this.isConnected || this._scheduled) return;
    this._scheduled = true;
    queueMicrotask(() => {
      this._scheduled = false;
      this._render();
    });
  }

  _render() {
    let items = [];
    try { items = JSON.parse(this._model); } catch (e) { console.error('app-side-nav: invalid model', e); }
    this._entries = [];
    this._tooltips([], false);
    this._autoExpanded.clear();
    this.textContent = '';

    if (this._brand) {
      const brand = document.createElement('span');
      brand.className = 'sidenav-brand';
      brand.textContent = this._brand;
      this.append(brand);
    }
    if (this._searchPlaceholder) {
      const search = document.createElement('vaadin-text-field');
      search.className = 'sidenav-search';
      search.setAttribute('placeholder', this._searchPlaceholder);
      search.setAttribute('clear-button-visible', '');
      const glass = document.createElement('vaadin-icon');
      glass.slot = 'prefix';
      glass.setAttribute('src', 'assets/lucide/search.svg');
      search.append(glass);
      search.addEventListener('input', () => this._filterSoon(search.value));
      search.addEventListener('value-changed', () => this._filterSoon(search.value));
      this.append(search);
    }
    const nav = document.createElement('vaadin-side-nav');
    if (this._navLabel) nav.setAttribute('aria-label', this._navLabel);
    let scroller = nav;
    if (this._sections) {
      // Aura layout: every top-level entry with children becomes its own collapsible, labelled <vaadin-side-nav>.
      scroller = document.createElement('div');
      scroller.className = 'sidenav-sections';
      scroller.setAttribute('role', 'navigation');
      if (this._navLabel) scroller.setAttribute('aria-label', this._navLabel);
      let plain = null;
      items.forEach(it => {
        if (it.children && it.children.length) {
          plain = null;
          scroller.append(this._section(it));
        } else {
          if (!plain) { plain = document.createElement('vaadin-side-nav'); scroller.append(plain); }
          this._entries.push(this._item(it, plain, false));
        }
      });
    } else {
      items.forEach(it => this._entries.push(this._item(it, nav, false)));
    }
    this.append(scroller);
    if (this._footer) {
      const footer = document.createElement('div');
      footer.className = 'sidenav-footer';
      footer.textContent = this._footer;
      this.append(footer);
    }
    if (this._collapsible) {
      const toggle = document.createElement('vaadin-button');
      toggle.className = 'sidenav-collapse-toggle';
      this._toggle = toggle;
      this._syncToggle();
      const chevron = document.createElement('vaadin-icon');
      chevron.setAttribute('src', 'assets/lucide/chevron-left.svg');
      toggle.append(chevron);
      toggle.addEventListener('click', () => this._toggleCollapsed());
      this.append(toggle);
    }
    // A re-render keeps the collapsed state: the class lives on the host, only the tooltips need re-applying.
    if (this.collapsed) this._tooltips(this._entries, true);
    this._onNavigate();
  }

  _section(it) {
    const nav = document.createElement('vaadin-side-nav');
    const heading = document.createElement('span');
    heading.slot = 'label';
    heading.textContent = it.label;
    nav.append(heading);
    nav.setAttribute('collapsible', '');
    const here = location.pathname;
    const active = (it.children || []).some(c => c.path != null && new URL(c.path, document.baseURI).pathname === here);
    nav.toggleAttribute('collapsed', !active);
    const entry = { el: nav, section: true, label: String(it.label).toLowerCase(), title: String(it.label), children: [] };
    (it.children || []).forEach(c => entry.children.push(this._item(c, nav, false)));
    this._entries.push(entry);
    return nav;
  }

  _item(it, parent, isChild) {
    const el = document.createElement('vaadin-side-nav-item');
    if (it.path != null) el.setAttribute('path', it.path);
    if (isChild) el.slot = 'children';
    el.append(document.createTextNode(it.label));
    if (it.icon || it.src) {
      const glyph = document.createElement('vaadin-icon');
      glyph.slot = 'prefix';
      if (it.icon) glyph.setAttribute('icon', it.icon); else glyph.setAttribute('src', it.src);
      el.append(glyph);
    }
    const entry = { el, label: String(it.label).toLowerCase(), title: String(it.label), children: [] };
    if (it.aria) el.setAttribute('aria-label', it.aria);
    (it.children || []).forEach(c => entry.children.push(this._item(c, el, true)));
    parent.append(el);
    return entry;
  }

  // ── filter ────────────────────────────────────────────────────────────────────────────────────────────────
  _filterSoon(text) {
    clearTimeout(this._filterTimer);
    this._filterTimer = setTimeout(() => this._filter((text || '').trim().toLowerCase()), 150);
  }

  _filter(text) {
    this._entries.forEach(e => this._filterEntry(e, text));
    if (!text) {
      this._autoExpanded.forEach(el => {
        if (el.localName === 'vaadin-side-nav') el.setAttribute('collapsed', '');
        else el.removeAttribute('expanded');
      });
      this._autoExpanded.clear();
    }
  }

  _filterEntry(entry, text) {
    let childMatches = false;
    entry.children.forEach(c => { if (this._filterEntry(c, text)) childMatches = true; });
    const visible = !text || entry.label.includes(text) || childMatches;
    entry.el.toggleAttribute('hidden', !visible);
    if (text && childMatches) {
      const closed = entry.section ? entry.el.hasAttribute('collapsed') : !entry.el.hasAttribute('expanded');
      if (closed) {
        if (entry.section) entry.el.removeAttribute('collapsed'); else entry.el.setAttribute('expanded', '');
        this._autoExpanded.add(entry.el);
      }
    }
    return visible;
  }

  // ── collapse to an icon rail: the host class narrows the nav, the layout class narrows the drawer ─────────
  _toggleCollapsed() {
    this.collapsed = !this.classList.contains('sidenav-host--collapsed');
  }

  // Programmatic collapse (see AppSideNav#setCollapsed). Only the icon is visible when collapsed, so each
  // item carries its label as a tooltip then.
  set collapsed(value) {
    const collapsed = !!value;
    this.classList.toggle('sidenav-host--collapsed', collapsed);
    const layout = this.closest('vaadin-app-layout');
    if (layout) layout.classList.toggle('sidenav-collapsed', collapsed);
    // The icon rail has no section labels: open every section so its icons show, then restore on expand.
    if (collapsed) {
      this._railOpened = this._entries.filter(e => e.section && e.el.hasAttribute('collapsed')).map(e => e.el);
      this._railOpened.forEach(el => el.removeAttribute('collapsed'));
    } else if (this._railOpened) {
      this._railOpened.forEach(el => el.setAttribute('collapsed', ''));
      this._railOpened = null;
    }
    this._tooltips(this._entries, collapsed);
    this._syncToggle();
  }
  get collapsed() { return this.classList.contains('sidenav-host--collapsed'); }

  _syncToggle() {
    if (!this._toggle) return;
    this._toggle.setAttribute('aria-label', this.collapsed ? this._expandLabel : this._collapseLabel);
    this._toggle.setAttribute('aria-expanded', String(!this.collapsed));
  }

  // The rail shows icons only: a vaadin-tooltip per item names each one on hover and keyboard focus.
  _tooltips(entries, on) {
    this._tips.forEach(t => t.remove());
    this._tips = [];
    if (!on) return;
    const walk = list => list.forEach(e => {
      if (!e.section) {
        const tip = document.createElement('vaadin-tooltip');
        tip.setAttribute('position', 'end');
        tip.text = e.title;
        tip.target = e.el;
        this.append(tip);
        this._tips.push(tip);
      }
      walk(e.children);
    });
    walk(entries);
  }
}

if (!customElements.get('app-side-nav')) {
  customElements.define('app-side-nav', AppSideNav);
}
