/**
 * SVG rendering and layout: Java owns the graph, Holon components, text and state. The same node tree reflows
 * without a server round-trip when its available width or orientation changes.
 */
class WorkflowDiagramElement extends HTMLElement {
  static get observedAttributes() {
    return ['orientation'];
  }

  connectedCallback() {
    this._schedule = () => {
      if (!this._frame) {
        this._frame = requestAnimationFrame(() => {
          this._frame = 0;
          this._layout();
        });
      }
    };
    this._resize = new ResizeObserver(this._schedule);
    this._resize.observe(this);
    this._observedNodes = [];
    this._mutations = new MutationObserver(this._schedule);
    this._mutations.observe(this, { childList: true });
    this._phone = matchMedia('(max-width: 767px)');
    this._phone.addEventListener('change', this._schedule);
    this._schedule();
  }

  disconnectedCallback() {
    this._resize.disconnect();
    this._mutations.disconnect();
    this._phone.removeEventListener('change', this._schedule);
    cancelAnimationFrame(this._frame);
    this._frame = 0;
  }

  attributeChangedCallback() {
    this._schedule?.();
  }

  _layout() {
    const canvas = this.querySelector('.workflow-diagram__canvas');
    const viewport = this.querySelector('.workflow-diagram__viewport');
    const connectorHost = canvas?.querySelector('.workflow-diagram__connectors');
    if (connectorHost && !connectorHost.querySelector('svg')) {
      const svgNamespace = 'http://www.w3.org/2000/svg';
      const svg = document.createElementNS(svgNamespace, 'svg');
      svg.classList.add('workflow-diagram__links');
      svg.setAttribute('aria-hidden', 'true');
      this.querySelectorAll('.workflow-diagram__relationships [data-source]').forEach(link => {
        const group = document.createElementNS(svgNamespace, 'g');
        group.classList.add('workflow-diagram__link', `workflow-diagram__link--${link.dataset.tone}`);
        const line = document.createElementNS(svgNamespace, 'path');
        line.classList.add('workflow-diagram__line');
        if (link.dataset.dashed === 'true') line.classList.add('workflow-diagram__line--dashed');
        const arrow = document.createElementNS(svgNamespace, 'path');
        arrow.classList.add('workflow-diagram__arrow');
        group.append(line, arrow);
        svg.append(group);
      });
      connectorHost.append(svg);
    }
    const svg = connectorHost?.querySelector('svg');
    if (!svg || !this.clientWidth) return;
    const vertical = this._phone.matches || this.clientWidth < 768 || this.getAttribute('orientation') === 'vertical';
    const orientation = vertical ? 'vertical' : 'horizontal';
    if (this.dataset.layout !== orientation) {
      viewport.scrollLeft = 0;
      this.dataset.layout = orientation;
    }
    const nodes = [...canvas.querySelectorAll('.workflow-diagram__node')];
    if (nodes.length !== this._observedNodes.length || nodes.some((node, index) => node !== this._observedNodes[index])) {
      this._observedNodes.forEach(node => this._resize.unobserve(node));
      this._observedNodes = nodes;
      nodes.forEach(node => this._resize.observe(node));
    }
    const verticalWidth = Math.min(480, viewport.clientWidth);
    const cardWidth = vertical ? Math.max(1, Math.min(360, verticalWidth - 48)) : 184;
    nodes.forEach(node => { node.style.width = `${cardWidth}px`; });
    const labelElements = [...canvas.querySelectorAll('.workflow-diagram__label')];
    if (vertical) {
      labelElements.forEach(label => { label.style.maxWidth = `${cardWidth}px`; });
    }
    const gap = Math.max(64, ...labelElements.map(label => label.offsetHeight + 32));
    const positions = new Map();
    let top = 24;
    let width = vertical ? verticalWidth : 24;
    let height = 24;
    nodes.forEach((node, index) => {
      const x = vertical ? (width - cardWidth) / 2 : Number(node.dataset.x);
      const y = vertical ? top : Number(node.dataset.y);
      const h = node.offsetHeight;
      node.style.left = `${x}px`;
      node.style.top = `${y}px`;
      positions.set(node.dataset.nodeId, { x, y, w: cardWidth, h, index });
      top += h + gap;
      width = Math.max(width, x + cardWidth + 24);
      height = Math.max(height, y + h + 24);
    });
    canvas.style.width = `${width}px`;
    canvas.style.height = `${height}px`;
    svg.setAttribute('width', width);
    svg.setAttribute('height', height);
    svg.setAttribute('viewBox', `0 0 ${width} ${height}`);
    const labels = new Map(labelElements
      .map(label => [Number(label.dataset.linkIndex), label]));
    const links = [...this.querySelectorAll('.workflow-diagram__relationships [data-source]')];
    [...svg.children].forEach((group, index) => {
      const link = links[index];
      const source = positions.get(link?.dataset.source);
      const target = positions.get(link?.dataset.target);
      if (!source || !target) return;
      let path, arrow, lx, ly;
      let labelWidth = cardWidth;
      if (vertical) {
        const sx = source.x + source.w / 2;
        const sy = source.y + source.h;
        const tx = target.x + target.w / 2;
        const ty = target.y;
        if (target.index === source.index + 1) {
          path = `M${sx} ${sy} L${tx} ${ty - 10}`;
        } else {
          // Skips, branches and loops stay in the right gutter, never through unrelated cards.
          const gutter = width - 8 - (index % 3) * 5;
          path = `M${sx} ${sy} L${sx} ${sy + 18} L${gutter} ${sy + 18} L${gutter} ${ty - 18} L${tx} ${ty - 18} L${tx} ${ty - 10}`;
        }
        arrow = `M${tx} ${ty} L${tx - 6} ${ty - 10} L${tx + 6} ${ty - 10} Z`;
        lx = target.index === source.index + 1 ? sx : tx;
        ly = target.index === source.index + 1 ? sy + gap / 2 : ty - gap / 2;
      } else {
        const bottom = link.dataset.bottomExit === 'true';
        const sx = source.x + (bottom ? source.w / 2 : source.w);
        let sy = source.y + (bottom ? source.h : source.h / 2);
        const tx = target.x;
        let ty = target.y + target.h / 2;
        const overlapTop = Math.max(source.y, target.y);
        const overlapBottom = Math.min(source.y + source.h, target.y + target.h);
        if (!bottom && tx > sx && overlapBottom > overlapTop) {
          sy = ty = (overlapTop + overlapBottom) / 2;
        }
        if (tx < sx && !bottom) {
          const gutter = height - 16;
          path = `M${sx} ${sy} L${sx + 16} ${sy} L${sx + 16} ${gutter} L${tx - 16} ${gutter} L${tx - 16} ${ty} L${tx - 10} ${ty}`;
          ly = gutter;
        } else {
          const midpoint = (sx + tx - 10) / 2;
          path = bottom
            ? `M${sx} ${sy} L${sx} ${ty} L${tx - 10} ${ty}`
            : sy === ty
              ? `M${sx} ${sy} L${tx - 10} ${ty}`
              : `M${sx} ${sy} L${midpoint} ${sy} L${midpoint} ${ty} L${tx - 10} ${ty}`;
          ly = bottom ? ty : (sy + ty) / 2;
        }
        arrow = `M${tx} ${ty} L${tx - 10} ${ty - 6} L${tx - 10} ${ty + 6} Z`;
        lx = (sx + tx) / 2;
        labelWidth = bottom || tx < sx ? 180 : Math.max(24, tx - sx - 8);
        const label = labels.get(index);
        if (label && !bottom && tx > sx) {
          label.style.maxWidth = '180px';
          if (label.offsetWidth > labelWidth) {
            labelWidth = 180;
            ly = Math.max(label.offsetHeight / 2 + 4,
              Math.min(source.y, target.y) - label.offsetHeight / 2 - 8);
          }
        }
      }
      group.querySelector('.workflow-diagram__line').setAttribute('d', path);
      group.querySelector('.workflow-diagram__arrow').setAttribute('d', arrow);
      const label = labels.get(index);
      if (label) {
        label.style.left = `${lx}px`;
        label.style.top = `${ly}px`;
        label.style.maxWidth = `${labelWidth}px`;
      }
    });
  }
}

if (!customElements.get('workflow-diagram')) {
  customElements.define('workflow-diagram', WorkflowDiagramElement);
}
