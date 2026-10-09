# BPMN Visual Designer in Vaadin Flow — Research & Integration Plan

**Project:** holon-vaadin-flow
**Target stack:** Vaadin **25.3.0**, Java **25**, Spring Boot 3.x, Holon Platform 12.x
**Goal:** A visual BPMN 2.0 process designer inside a Vaadin Flow view, whose output drives an
automated workflow (process execution) engine.

> Status: **Phases 1 and 5 implemented, production-hardened, and building green.**
> `iyen-bpmn` provides `BpmnDesigner`, `BpmnViewer`, `BpmnValidator`, `BpmnValidationIssue`,
> `BpmnElement`, `BpmnMarker`, `BpmnDiagrams`, the client module, 42 unit tests, and a README.
> Registered in the root POM, the BOM and the demo application (`/bpmn`, five examples).
>
> **Verified by a real Maven build** (`mvn -pl iyen-bpmn install`): `BUILD SUCCESS`, compiled with
> `javac release 25`, **Tests run: 42, Failures: 0, Errors: 0**, JaCoCo analysed 15 classes, JAR
> installed to the local repository. The client module also passes `node --check`.
>
> §8 (licensing), §10 (prior art) and all npm versions **verified against live sources on
> 2026-09-30**. Pin: **`bpmn-js` 18.30.1**.
>
> **Out of scope for this module:** process *execution* (Phases 2–4 below). It needs a datasource,
> an engine dependency and a transaction strategy, and belongs in a separate `iyen-bpmn-flowable`
> module. Everything in `iyen-bpmn` works without an engine.

---

## 1. What bpmn-js actually is

| Fact | Detail |
|---|---|
| Vendor | [bpmn.io](https://bpmn.io) (Camunda), open source |
| License | **MIT** for `bpmn-js` itself. The **bpmn.io logo/watermark attribution requirement applies** — see §8 |
| npm | `bpmn-js` (current major **v18.x** `<verify>`) |
| Type | **Plain ES-module JS library** — *not* a Web Component, *not* React |
| Mount model | `new BpmnModeler({ container: someDivElement })` — it takes over a `<div>` and renders SVG |
| Input/Output | BPMN 2.0 **XML** in, BPMN 2.0 XML (or SVG) out |
| Renderer | `diagram-js` + `didi` DI container; everything is a pluggable module |

### The three entry points

| Class | Import path | Use for |
|---|---|---|
| `Viewer` | `bpmn-js/lib/Viewer` | Read-only render (reports, audit trail) |
| `NavigatedViewer` | `bpmn-js/lib/NavigatedViewer` | Read-only + pan/zoom (runtime monitoring overlays) |
| `Modeler` | `bpmn-js/lib/Modeler` | **Full editing** — palette, context pad, undo/redo |

### Required CSS (easy to forget → invisible diagram)

```js
import 'bpmn-js/dist/assets/diagram-js.css';
import 'bpmn-js/dist/assets/bpmn-js.css';                       // modeler-only styles
import 'bpmn-js/dist/assets/bpmn-font/css/bpmn-embedded.css';   // icon font, embedded = no extra font fetch
```

### Core runtime API (the only parts we need to wrap)

```js
await modeler.importXML(xml);              // -> { warnings }
const { xml } = await modeler.saveXML({ format: true });
const { svg } = await modeler.saveSVG();

modeler.get('canvas').zoom('fit-viewport');
modeler.get('canvas').addMarker(elementId, 'highlight');   // runtime state overlay
modeler.get('eventBus').on('commandStack.changed', cb);    // = "diagram is dirty"
modeler.get('eventBus').on('selection.changed', cb);
modeler.get('eventBus').on('element.click', cb);
modeler.get('elementRegistry').get(id);
modeler.get('modeling').updateProperties(element, { name: 'x' });
modeler.get('overlays').add(elementId, { html, position });  // badges, e.g. token counts
modeler.destroy();
```

### Properties panel (the right-hand side editor)

Separate packages:

| Package | Purpose |
|---|---|
| `@bpmn-io/properties-panel` | Generic panel framework (**Preact**-based, bundles its own Preact) |
| `bpmn-js-properties-panel` | BPMN-aware property groups |
| `camunda-bpmn-moddle` | Moddle descriptor for the `camunda:` XML namespace (Camunda 7) |
| `zeebe-bpmn-moddle` | Moddle descriptor for `zeebe:` (Camunda 8) |

Wire-up:

```js
import BpmnModeler from 'bpmn-js/lib/Modeler';
import {
  BpmnPropertiesPanelModule,
  BpmnPropertiesProviderModule,
  CamundaPlatformPropertiesProviderModule
} from 'bpmn-js-properties-panel';
import camundaModdleDescriptor from 'camunda-bpmn-moddle/resources/camunda.json';
import '@bpmn-io/properties-panel/assets/properties-panel.css';

const modeler = new BpmnModeler({
  container: canvasDiv,
  propertiesPanel: { parent: panelDiv },
  additionalModules: [
    BpmnPropertiesPanelModule,
    BpmnPropertiesProviderModule,
    CamundaPlatformPropertiesProviderModule
  ],
  moddleExtensions: { camunda: camundaModdleDescriptor }
});
```

> **Preact caveat:** `@bpmn-io/properties-panel` ships Preact. It coexists with Vaadin's React 19
> (Vaadin 25 loads React for Hilla/react-adapter) because they are separate bundles, but Vite must
> not be told to alias `react` → `preact/compat`. Do not add any `preact/compat` alias to
> `vite.config.ts`. This is the **single highest-risk item** — see Phase 0 spike in §6.

---

## 2. How this maps onto Vaadin Flow

### Integration path: **custom Web Component wrapper**, not React adapter

The `third-party-components` skill defines two paths. bpmn-js exports **neither** a custom element
nor a React component, so:

- ❌ **Path 2 (`ReactAdapterComponent`)** — wrong. bpmn-js is not React; wrapping it in a React
  component adds a re-render lifecycle that fights bpmn-js's own imperative DOM ownership.
- ✅ **Path 1 (Web Component)** — correct, *but we must author the custom element ourselves*:
  a thin `customElements.define('holon-bpmn-designer', ...)` shim that creates the container
  `<div>`s, instantiates `BpmnModeler`, and exposes methods/events.

This is **exactly the pattern already used by the `calendar` module** in this repo for FullCalendar 6,
which is also a plain imperative JS library. That module is the template to copy.

### Precedent in this repo

| Module | Library | Pattern | Frontend file location |
|---|---|---|---|
| `calendar` | FullCalendar 6 | `@NpmPackage` × N + `@JsModule("./vaadin-calendar-element.js")`, light-DOM custom element, Vite-bundled | `calendar/src/main/resources/META-INF/frontend/` |
| `chartjs` | Chart.js 4 | `@JavaScript("context://chartjs/holon-chartjs.js")`, CDN loader, shadow DOM | `chartjs/src/main/resources/META-INF/resources/chartjs/` |

**Recommendation: follow the `calendar` pattern.**
- `META-INF/frontend/` + `@NpmPackage` → Vite bundles it, no CDN at runtime (offline/air-gapped safe,
  CSP-friendly, version-pinned, works in Vaadin 25 production bundle).
- **Light DOM, not shadow DOM.** bpmn-js injects styles globally and measures the container with
  `getBoundingClientRect`; the properties panel also expects document-level CSS. Shadow DOM would
  require manually adopting 3 stylesheets into the root. The calendar module already chose light DOM
  for the same reason.

### ⚠️ Vaadin 25 production bundle note

Adding `@NpmPackage`/`@JsModule` outside the default bundle forces a **custom frontend bundle build**
(Node.js required at build time). This repo already does that for `calendar`, so the toolchain exists
(`README_NODEJS_SETUP.md`, `vite.config.ts` present at root).

### ⚠️ Sizing note

bpmn-js needs a container with a **resolved, non-zero height**. Inside Vaadin layouts:
- Set `designer.setSizeFull()` and ensure every ancestor has a definite height.
- Call `canvas.zoom('fit-viewport')` **after** first layout, not inside `connectedCallback` — use a
  `ResizeObserver` (see JS sketch in §5).
- See the `vaadin-layouts` skill: `HorizontalLayout` children default to `flex-shrink: 1` and will
  collapse the canvas.

---

## 3. "Automatic workflow" — the execution side

The designer produces BPMN 2.0 XML. Something must **execute** it. This is a separate, larger
decision than the editor.

### There is currently **no** workflow/BPMN/process code anywhere in this repo
(verified: no matches for `bpmn|workflow|process engine|flowable|camunda|activiti`). Greenfield.

### Engine options

| Option | Model | XML namespace | Fit for this repo |
|---|---|---|---|
| **Flowable 7** | **Embedded** in Spring Boot, JPA/JDBC datasource | `flowable:` | ✅ **Recommended.** Same JVM/datasource as Holon Datastore; no extra infrastructure; `flowable-spring-boot-starter-process`. Verify Java 25 support. |
| **Camunda 7 (Community)** | Embedded | `camunda:` | ⚠️ Best bpmn-js tooling alignment (`camunda-bpmn-moddle` is first-party), but Camunda 7 community is in end-of-life wind-down. Check support horizon. |
| **Camunda 8 / Zeebe** | **Remote** cluster (gRPC) | `zeebe:` | ❌ for now — requires operating a Zeebe cluster; heavy for a component library. |
| **Activiti 8** | Embedded | `activiti:` | Viable but smaller community than Flowable. |
| **Custom lightweight interpreter** | In-house | custom | Only if you need a handful of node types. Underestimating BPMN semantics (gateways, events, compensation, multi-instance) is a classic trap. |

### The namespace/moddle gap (important)

`bpmn-js-properties-panel` ships first-party providers for **Camunda 7** and **Camunda 8** only.
For **Flowable** you need either:
1. A **custom moddle descriptor JSON** (declare the `flowable:` namespace and its attributes —
   `flowable:class`, `flowable:delegateExpression`, `flowable:expression`, `flowable:assignee`,
   `flowable:formKey`, `flowable:exclusive`, …), plus a **custom properties provider** module; or
2. Model with the `camunda:` namespace and **transform** `camunda:` → `flowable:` server-side on save
   (Flowable historically tolerates `activiti:`, not `camunda:` — do not rely on pass-through); or
3. Skip the bpmn-js properties panel entirely and build the **property editor in Vaadin Java**
   (`PropertyInputForm` / `EntityPanelForm`) driven by the selected element id.

> **Option 3 is strongly worth considering for this project.** It keeps all business-config logic in
> Java/Holon (validation, I18N, Datastore-backed pickers for service beans, role lists), avoids the
> Preact bundle entirely, and matches this repo's existing architecture. bpmn-js then only does
> *shapes and connections*; Vaadin does *properties*. The Java side reads/writes element properties
> via `modeling.updateProperties(...)` through `callJsFunction`.

---

## 4. Module layout (as implemented)

Module **`iyen-bpmn`**, following the `iyen-core` conventions (groupId `com.iyensoft.vaadin`):

```
iyen-bpmn/
├── pom.xml                       com.iyensoft.vaadin:iyen-bpmn
│                                 Automatic-Module-Name: com.iyensoft.vaadin.flow.bpmn
└── src/main/
    ├── java/com/iyensoft/vaadin/flow/bpmn/
    │   ├── BpmnDiagrams.java          ✅ empty-diagram template + cheap XML inspection
    │   ├── BpmnMarker.java            ✅ runtime state markers (ACTIVE/COMPLETED/FAILED/…)
    │   ├── AbstractBpmnComponent.java ⏳ shared import/export/zoom/marker plumbing
    │   ├── BpmnDesigner.java          ⏳ @Tag("iyen-bpmn-designer") — bpmn-js Modeler
    │   ├── BpmnViewer.java            ⏳ @Tag("iyen-bpmn-viewer")   — NavigatedViewer + overlays
    │   └── BpmnElement.java           ⏳ selected-element value object
    └── resources/META-INF/frontend/
        ├── iyen-bpmn-designer.js      ⏳ custom element wrapping BpmnModeler
        └── iyen-bpmn-viewer.js        ⏳ custom element wrapping NavigatedViewer
```

Registered in the root `pom.xml` `<modules>` (after `iyen-core`) and in both the root
`<dependencyManagement>` and `bom/pom.xml`.

> The Java snippets in §5 predate the naming decision and still say `workflow` / `holon-bpmn-designer`.
> The implemented code uses `iyen-bpmn` / `iyen-bpmn-designer`; treat §5 as illustrative.

---

## 5. Reference implementation sketch

### 5.1 Java — `BpmnDesigner.java`

```java
package com.holonplatform.vaadin.flow.workflow;

import com.vaadin.flow.component.*;
import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.NpmPackage;
import com.vaadin.flow.shared.Registration;

import java.util.concurrent.CompletableFuture;

/**
 * Server-side Vaadin Flow component wrapping bpmn-js {@code Modeler}.
 */
@Tag("holon-bpmn-designer")
@NpmPackage(value = "bpmn-js", version = "18.30.1")           // verified 2026-09-30
@JsModule("./holon-bpmn-designer.js")
public class BpmnDesigner extends Component implements HasSize, HasStyle {

    private static final String EMPTY_DIAGRAM = """
        <?xml version="1.0" encoding="UTF-8"?>
        <bpmn:definitions xmlns:bpmn="http://www.omg.org/spec/BPMN/20100524/MODEL"
                          xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                          xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                          id="Definitions_1" targetNamespace="http://holon-platform.com/bpmn">
          <bpmn:process id="Process_1" isExecutable="true">
            <bpmn:startEvent id="StartEvent_1"/>
          </bpmn:process>
          <bpmndi:BPMNDiagram id="BPMNDiagram_1">
            <bpmndi:BPMNPlane id="BPMNPlane_1" bpmnElement="Process_1">
              <bpmndi:BPMNShape id="_BPMNShape_StartEvent_2" bpmnElement="StartEvent_1">
                <dc:Bounds x="180" y="100" width="36" height="36"/>
              </bpmndi:BPMNShape>
            </bpmndi:BPMNPlane>
          </bpmndi:BPMNDiagram>
        </bpmn:definitions>
        """;

    public BpmnDesigner() {
        setSizeFull();
    }

    /** Load a BPMN 2.0 XML diagram into the modeler. */
    public void setDiagram(String bpmnXml) {
        getElement().callJsFunction("importDiagram",
                bpmnXml == null || bpmnXml.isBlank() ? EMPTY_DIAGRAM : bpmnXml);
    }

    /** Asynchronously fetch the current diagram as BPMN 2.0 XML. */
    public CompletableFuture<String> getDiagram() {
        return getElement().callJsFunction("exportXml").toCompletableFuture(String.class);
    }

    /** Asynchronously fetch the current diagram as SVG (for thumbnails/printing). */
    public CompletableFuture<String> getDiagramSvg() {
        return getElement().callJsFunction("exportSvg").toCompletableFuture(String.class);
    }

    public void zoomToFit()      { getElement().callJsFunction("zoomToFit"); }
    public void undo()           { getElement().callJsFunction("undo"); }
    public void redo()           { getElement().callJsFunction("redo"); }
    public void setReadOnly(boolean ro) { getElement().setProperty("readOnly", ro); }

    /** Update a single BPMN attribute on an element, server-driven. */
    public void updateProperty(String elementId, String name, String value) {
        getElement().callJsFunction("updateProperty", elementId, name, value);
    }

    // ── Events ────────────────────────────────────────────────────────────

    @DomEvent("bpmn-ready")
    public static class DiagramReadyEvent extends ComponentEvent<BpmnDesigner> {
        public DiagramReadyEvent(BpmnDesigner src, boolean fromClient) { super(src, fromClient); }
    }

    /** Fired on every command-stack change — i.e. the diagram became dirty. */
    @DomEvent("bpmn-changed")
    public static class DiagramChangedEvent extends ComponentEvent<BpmnDesigner> {
        public DiagramChangedEvent(BpmnDesigner src, boolean fromClient) { super(src, fromClient); }
    }

    @DomEvent("bpmn-selection")
    public static class ElementSelectedEvent extends ComponentEvent<BpmnDesigner> {
        private final String elementId, elementType, json;
        public ElementSelectedEvent(BpmnDesigner src, boolean fromClient,
                @EventData("event.detail.id")   String elementId,
                @EventData("event.detail.type") String elementType,
                @EventData("JSON.stringify(event.detail.properties)") String json) {
            super(src, fromClient);
            this.elementId = elementId; this.elementType = elementType; this.json = json;
        }
        public String getElementId()   { return elementId; }
        /** e.g. {@code bpmn:ServiceTask}. */
        public String getElementType() { return elementType; }
        public String getPropertiesJson() { return json; }
    }

    public Registration addDiagramReadyListener(ComponentEventListener<DiagramReadyEvent> l) {
        return addListener(DiagramReadyEvent.class, l);
    }
    public Registration addDiagramChangedListener(ComponentEventListener<DiagramChangedEvent> l) {
        return addListener(DiagramChangedEvent.class, l);
    }
    public Registration addElementSelectedListener(ComponentEventListener<ElementSelectedEvent> l) {
        return addListener(ElementSelectedEvent.class, l);
    }
}
```

> Note the `@EventData("JSON.stringify(...)")` trick — already used by `VaadinCalendar` in this repo
> to move complex payloads across the wire as a string.

### 5.2 JS — `holon-bpmn-designer.js`

```js
/**
 * holon-bpmn-designer.js
 * Light-DOM custom element wrapping bpmn-js Modeler.
 * Bundled by Vite via @NpmPackage on BpmnDesigner.java — no CDN at runtime.
 */
import BpmnModeler from 'bpmn-js/lib/Modeler';

import 'bpmn-js/dist/assets/diagram-js.css';
import 'bpmn-js/dist/assets/bpmn-js.css';
import 'bpmn-js/dist/assets/bpmn-font/css/bpmn-embedded.css';
import './holon-bpmn-designer.css';

class HolonBpmnDesigner extends HTMLElement {

  connectedCallback() {
    if (this._modeler) return;                 // guard re-attach (Vaadin may move the element)

    this.classList.add('holon-bpmn-designer');
    this._canvasEl = document.createElement('div');
    this._canvasEl.className = 'holon-bpmn-canvas';
    this.appendChild(this._canvasEl);

    this._modeler = new BpmnModeler({ container: this._canvasEl });

    const bus = this._modeler.get('eventBus');

    bus.on('commandStack.changed', () => {
      if (this.readOnly) return;
      this.dispatchEvent(new CustomEvent('bpmn-changed'));
    });

    bus.on('selection.changed', (e) => {
      const el = e.newSelection && e.newSelection[0];
      if (!el) return;
      const bo = el.businessObject || {};
      this.dispatchEvent(new CustomEvent('bpmn-selection', {
        detail: {
          id: el.id,
          type: el.type,
          properties: { name: bo.name || '', documentation: (bo.documentation?.[0]?.text) || '' }
        }
      }));
    });

    // fit only once the element has a real size
    this._ro = new ResizeObserver(() => {
      if (this.offsetHeight > 0 && !this._fitted) { this._fitted = true; this.zoomToFit(); }
    });
    this._ro.observe(this);
  }

  disconnectedCallback() {
    this._ro?.disconnect();
    this._modeler?.destroy();
    this._modeler = null;
    this._fitted = false;
  }

  // ── methods called from Java via callJsFunction ─────────────────────────

  async importDiagram(xml) {
    try {
      await this._modeler.importXML(xml);
      this.zoomToFit();
      this.dispatchEvent(new CustomEvent('bpmn-ready'));
    } catch (err) {
      console.error('[holon-bpmn] import failed', err);
    }
  }

  async exportXml() {
    const { xml } = await this._modeler.saveXML({ format: true });
    return xml;
  }

  async exportSvg() {
    const { svg } = await this._modeler.saveSVG();
    return svg;
  }

  zoomToFit() { this._modeler?.get('canvas').zoom('fit-viewport'); }
  undo()      { this._modeler?.get('commandStack').undo(); }
  redo()      { this._modeler?.get('commandStack').redo(); }

  updateProperty(elementId, name, value) {
    const el = this._modeler.get('elementRegistry').get(elementId);
    if (el) this._modeler.get('modeling').updateProperties(el, { [name]: value });
  }

  /** Runtime highlighting for the monitoring view. */
  markElements(ids, cssClass) {
    const canvas = this._modeler.get('canvas');
    (ids || []).forEach(id => canvas.addMarker(id, cssClass));
  }
}

customElements.define('holon-bpmn-designer', HolonBpmnDesigner);
```

`holon-bpmn-designer.css`:

```css
/* `position: relative` is REQUIRED: the bpmn.io watermark is appended to this
   container with inline `position:absolute; bottom:15px; right:15px; z-index:100`.
   Without it the logo anchors to an unrelated ancestor. See §8.7. */
.holon-bpmn-designer { display: block; position: relative; width: 100%; height: 100%; min-height: 400px; }
.holon-bpmn-canvas   { width: 100%; height: 100%; }

/* WATERMARK NO-GO ZONE — keep the bottom-right ~80x45px clear, and keep every
   overlay below z-index:100. Toolbars go top-left. See §8.7. */

/* runtime overlays */
.holon-bpmn-designer .djs-element.active   .djs-visual > :nth-child(1) { stroke: #1a73e8 !important; stroke-width: 4px !important; }
.holon-bpmn-designer .djs-element.completed .djs-visual > :nth-child(1) { stroke: #0b8043 !important; }
.holon-bpmn-designer .djs-element.failed    .djs-visual > :nth-child(1) { stroke: #d50000 !important; }
```

### 5.3 Usage in a Vaadin view

```java
@Route("workflow/designer")
public class ProcessDesignerView extends VerticalLayout {

    private final BpmnDesigner designer = new BpmnDesigner();
    private final ProcessDefinitionService service;

    public ProcessDesignerView(ProcessDefinitionService service) {
        this.service = service;
        setSizeFull();
        setPadding(false);
        setSpacing(false);

        Button save = new Button("Save & deploy", e -> save());
        HorizontalLayout toolbar = new HorizontalLayout(
                save,
                new Button("Undo", e -> designer.undo()),
                new Button("Redo", e -> designer.redo()),
                new Button("Fit",  e -> designer.zoomToFit()));

        designer.setSizeFull();
        designer.addElementSelectedListener(e ->
                openPropertyEditor(e.getElementId(), e.getElementType()));

        add(toolbar, designer);
        expand(designer);                        // critical: give the canvas real height

        designer.setDiagram(service.loadXml("Process_1"));
    }

    private void save() {
        designer.getDiagram().thenAccept(xml ->
                getUI().ifPresent(ui -> ui.access(() -> {
                    service.deploy(xml);          // -> Flowable RepositoryService
                    Notification.show("Deployed");
                })));
    }

    private void openPropertyEditor(String id, String type) {
        // Holon PropertyInputForm driven by the element type — see §3, option 3
    }
}
```

> `getDiagram()` resolves on a **non-UI thread**; always re-enter via `ui.access(...)`.

---

## 6. Phased plan

### Phase 0 — De-risking spike (½ day) ← **do this first**
1. Create the `iyen-bpmn` module skeleton + `BpmnDesigner` + JS element, **no properties panel**.
2. Run `mvn -pl iyen-bpmn -am install` then start the `demo` app; confirm:
   - the Vite bundle builds with `bpmn-js` (Vaadin 25 custom bundle regeneration),
   - the palette renders, shapes are draggable,
   - `exportXml()` round-trips to the server.

> Originally this phase also had to gate on the Preact/React-19 question. Per §10.3 that is no longer
> needed — we follow Jmix and build the property editor in Java, so `bpmn-js-properties-panel` never
> enters the bundle.

### Phase 1 — Designer component
- `BpmnDesigner`, `BpmnViewer`, events, read-only mode, SVG export, i18n of the palette.
- Unit tests with the repo's existing AssertJ/Mockito setup; browserless UI test per the
  `holon-vaadin-test` skill.

### Phase 2 — Persistence (Holon)
- `ProcessDefinition` JavaBean + `BeanPropertySet` + Datastore service
  (id, key, name, version, bpmnXml `CLOB`, svg, createdBy, createdAt, deployed).
- Flyway migration per the `flyway-migration` skill.
- `PropertyListing` of definitions + "Edit" → designer (Two-View / MasterDetailLayout pattern).

### Phase 3 — Execution engine
- Add Flowable 7 Spring Boot starter; deploy the saved XML via `RepositoryService`.
- Map BPMN service tasks → Spring beans (`flowable:delegateExpression="${myBean}"`).
- Map user tasks → a Vaadin task inbox view backed by `TaskService`.

### Phase 4 — Monitoring / "automatic workflow" UX
- `BpmnViewer` + `markElements(activeActivityIds, 'active')` to show live token position.
- Overlays with counts; incident badges.
- Process instance list, history, retry/cancel actions.

### Phase 5 — Polish
- Import/export `.bpmn` files (Vaadin `Upload` / `Anchor` + `StreamResource`).
- Server-side XML validation before deploy (reject non-executable / unmapped service tasks).
- Diff/versioning, SVG thumbnails in the listing.

---

## 7. Key risks

| Risk | Mitigation |
|---|---|
| **Scope creep** — Jmix BPM is a multi-year commercially-funded add-on (§10.1 lesson 4) | Restricted palette (start/end, user task, service task, exclusive gateway). Ship the designer before the engine. |
| ~~Preact (properties panel) vs React 19~~ → **avoided by design** | Superseded by §10.3: use a Holon `PropertyInputForm` property editor instead of `bpmn-js-properties-panel`. No Preact in the bundle. |
| Zero-height container → blank canvas | `expand()`/`setSizeFull()` on all ancestors + `ResizeObserver`-driven `fit-viewport`. |
| Vaadin 25 production bundle rebuild | Node.js toolchain already required by this repo (`README_NODEJS_SETUP.md`). Budget for longer CI builds. |
| ~~Flowable vs `camunda:` namespace mismatch~~ → **resolved** | Java-side property editor writes `flowable:` attributes directly; no moddle descriptor needed (§10.1 lesson 2). |
| Large diagrams over the wire | XML is transferred as a string via `callJsFunction`; cap size, consider `@Push`-free lazy save. |
| Java 25 + Flowable 7 compatibility | Verify in Phase 3 spike; the repo already targets Java 25 which is ahead of most engine test matrices. |
| bpmn.io attribution | Lower risk than first assessed — Jmix ships bpmn-js commercially with the watermark intact (§10.1 lesson 3). Keep `.bjs-powered-by` visible; get legal sign-off. |

---

## 8. Licensing

> ✅ **Verified 2026-09-30** against https://bpmn.io/license/ and the npm registry
> (`registry.npmjs.org/<pkg>/latest`). This section previously contained estimates; it now quotes the
> licence and reports the `license` field each package actually publishes.

### 8.1 This project

`holon-vaadin-flow` is **Apache License 2.0** (root `LICENSE`). Apache-2.0 can consume MIT and
MIT-like dependencies without friction; the analysis below is about *obligations*, not compatibility.

### 8.2 Verified licences of the dependency tree

| Package | Version | `license` field | Note |
|---|---|---|---|
| **`bpmn-js`** | **18.30.1** | **`SEE LICENSE IN LICENSE`** | ⚠️ **Custom licence** — MIT grant **+ watermark clause**. Not declared MIT |
| `diagram-js` | 15.27.3 | MIT | The renderer core is plain MIT |
| `bpmn-moddle` | 10.3.1 | MIT | |
| **`bpmn-font`** | **0.13.0** | **SIL** | ⚠️ SIL Open Font License, **not MIT** — corrects an earlier claim here |
| `moddle`, `moddle-xml`, `min-dash`, `min-dom`, `tiny-svg`, `didi`, `path-intersection` | — | MIT | Transitive |
| `bpmn-js-properties-panel` | 5.65.1 | MIT | Not used — see §10.1 |
| `@bpmn-io/properties-panel` | 3.56.0 | MIT | Not used |
| `camunda-bpmn-moddle` | 8.0.2 | MIT | Not used |

Two corrections to earlier drafts of this document: **bpmn-js does not declare itself MIT** (it
publishes `SEE LICENSE IN LICENSE`), and **bpmn-font is SIL OFL, not MIT**.

### 8.3 The bpmn.io License, verbatim

Governs `bpmn-js`, `dmn-js`, `form-js`, `cmmn-js`. Copyright (c) 2014-present **Camunda Services GmbH**.
An MIT grant plus one condition:

> Permission is hereby granted, free of charge … to deal in the Software without restriction,
> including without limitation the rights to use, copy, modify, merge, publish, distribute,
> sublicense, and/or **sell copies** of the Software …
>
> The source code responsible for displaying the bpmn.io project watermark that links back to
> https://bpmn.io as part of rendered diagrams **MUST NOT be removed or changed**. When this software
> is being used in a website or application, the watermark must stay **fully visible and not visually
> overlapped** by other elements.

### 8.4 What this actually means for `iyen-bpmn`

**✅ Commercial use is explicitly permitted.** "sell copies" is in the grant. Not a blocker.

**✅ We do not redistribute bpmn-js.** This materially reduces our exposure and is worth being
precise about. `@NpmPackage` only writes an entry into the *consuming application's* `package.json`;
npm installs bpmn-js into that application's `node_modules` at **its** build time, and Vite bundles
it into **its** frontend bundle. The `iyen-bpmn` jar published to a Maven repository contains only:

- our Java classes, and
- our own `iyen-bpmn-*.js` / CSS (written by us, Apache-2.0).

No bpmn-js, diagram-js or bpmn-font source ships inside our artifact. The **downstream application**
is the distributor of the bundled JavaScript, exactly as it already is for `@fullcalendar/*` via the
existing `calendar` module.

**⚠️ Two real obligations that fall on us anyway:**

1. **Our CSS/layout must not defeat the watermark** — see the exact spec in §8.7.
2. **Document the licence for downstream users.** A short "Third-party licences" section in the
   module README naming bpmn-js (bpmn.io License), diagram-js (MIT) and bpmn-font (SIL OFL), so
   consumers know what their own build pulls in.

**⚠️ One practical friction point:** because bpmn-js publishes `SEE LICENSE IN LICENSE` rather than
an SPDX identifier, **automated licence scanners will flag it as "custom / unknown"** and may fail a
corporate policy gate. This is a paperwork problem, not a legal one, but it is the most likely way
this surfaces — worth pre-empting with the legal/compliance team rather than discovering in CI.

**📌 Precedent:** Jmix ships bpmn-js inside a *paid subscription* add-on (§10.1). Commercial use of
this library is well-trodden.

### 8.5 Other components

| Component | Licence | Status |
|---|---|---|
| Flowable OSS | Apache 2.0 | ✅ Fine, and already the chosen engine |
| Jmix FlowUI core | Apache 2.0 | ✅ Already vendored in `spring-boot/.../jmix/` with headers intact |
| **Jmix BPM add-on** | **Commercial** (premium repo, licence-key credentials) | ❌ **Design reference only — copy nothing** |
| AIUP PetClinic (`AI-Unified-Process/petclinic`) | Apache 2.0 | ✅ Read-only reference; we copy no code |
| `workflow-bpmn-validator` skill (§10.2) | Not stated on the listing | ⚠️ **Re-implement the rules; do not copy the `SKILL.md` text.** Validation *rules* are facts about BPMN; the prose expressing them is someone's writing |

### 8.6 Verdict

**No blocking licensing issue.** One design constraint (watermark placement, §8.7), one documentation
task (third-party licences in the README), and one piece of process hygiene (warn compliance about
the non-SPDX licence string on bpmn-js). Nothing here changes the plan.

---

### 8.7 The watermark — exact specification

> Verified 2026-09-30 by reading `bpmn-js@18.30.1` source: `lib/BaseViewer.js` and
> `lib/util/PoweredByUtil.js`.

**Where it lives in the source.** `BaseViewer.js` fences the code in a guarded region:

```js
/* <project-logo> */
...
/* </project-logo> */
```

with a file header stating *"The code in the `<project-logo></project-logo>` area must not be
changed. @see http://bpmn.io/license"*. `PoweredByUtil.js` carries *"This file must not be changed
or exchanged."* So the constraint is enforced by convention in-source, not just in the licence page.

**What it renders.** `addProjectLogo(container)` appends to **the container element we pass to the
constructor**:

```html
<a href="http://bpmn.io" target="_blank" class="bjs-powered-by" title="Powered by bpmn.io">
  <svg viewBox="0 0 14.02 5.57" width="53" height="21">…</svg>
</a>
```

**How it is positioned** — applied **inline via `assignStyle`**, not from any stylesheet:

```js
{ position: 'absolute', bottom: '15px', right: '15px', zIndex: '100' }
```

Confirmed: **`diagram-js.css` and `bpmn-js.css` contain no `.bjs-powered-by` rule at all.**

**Behaviour.** It is a live link. Clicking calls `openPoweredBy()`, which appends a lightbox to
`document.body` — a backdrop plus a notice reading *"Web-based tooling for BPMN, DMN and forms
powered by bpmn.io."* Dismissed by clicking the backdrop. So it cannot be given
`pointer-events: none`.

#### Consequences for `iyen-bpmn`

| Fact | What it means for us |
|---|---|
| **53 × 21 px**, inset 15 px bottom-right | Reserve roughly an **80 × 45 px** no-go zone in the bottom-right of the canvas |
| Styles are **inline** | High specificity — ordinary CSS of ours cannot clobber it by accident. Only `!important` could, so **never write `!important` rules touching `.bjs-powered-by`** |
| Appended to **our container** | The canvas div must be `position: relative`, or `bottom/right` anchors to some unrelated ancestor and the logo lands in the wrong place |
| `z-index: 100` | **All our overlays, toolbars and FABs must stay below `z-index: 100`**, or be positioned away from that corner |
| It is a link with a lightbox | No `pointer-events: none`; don't cover it with a transparent click-catcher |
| Not part of the exported SVG | `saveSVG()` serialises the diagram SVG only — the logo is a DOM sibling. **Exported diagrams and thumbnails carry no watermark** (the export does include an `<!-- created with bpmn-js / http://bpmn.io -->` comment). Useful for the Phase 5 thumbnail feature |

**The four realistic ways we could violate this by accident:**

1. A zoom / fit / undo button cluster placed bottom-right → **put the toolbar top-left**.
2. A properties panel that *overlays* the canvas instead of shrinking it → **use a flex row so the
   canvas shrinks**, never an absolutely-positioned panel over it.
3. `overflow: hidden` on a container shorter than the canvas → clips the logo.
4. A status bar / notification strip pinned to the bottom of the canvas area.

#### Is there a paid way to remove it?

**No — none offered.** Checked 2026-09-30:

- The licence text contains **no exception, OEM or commercial-removal clause**.
- https://bpmn.io/ — no commercial, OEM, white-label or watermark-removal wording anywhere on the page.
- https://bpmn.io/faq/ — 404, no such page.

The watermark is simply the price of the library, for everyone including Camunda's own commercial
products and Jmix's paid BPM add-on. Plan for it as a permanent design element rather than something
to negotiate away.

---

## 9. Open decisions (need your input)

> Updated after the prior-art review in §10 — decisions 1 and 2 now have a recommended answer.

1. **Execution engine** — ✅ **Recommend Flowable 7.** Validated by Jmix, which embeds Flowable in
   the same Spring Boot app/datasource. Remaining check: Java 25 support.
2. **Property editing** — ✅ **Recommend a Holon `PropertyInputForm` in Java**, not
   `bpmn-js-properties-panel`. Validated by Jmix, which built its own server-side panel for the same
   reasons (entity/bean/role pickers, validation, I18N). Removes the Preact/React-19 risk.
3. **Scope** — ✅ **Recommend restricted**, with empirical backing (§10.3). The AIUP reference
   project models every one of its real business processes with just:
   `startEvent · endEvent · userTask · exclusiveGateway · sequenceFlow` **+ pools/lanes**.
   Proposed Phase 1 palette: those, plus `serviceTask` (needed for executable automation, which
   AIUP's descriptive diagrams don't require). Defer sub-processes, timers, boundary events,
   parallel/inclusive gateways, message/signal events.
   ⚠️ **Pools and lanes must be supported by the viewer from day one** — every AIUP diagram uses them.
4. **Module name** — ✅ **Decided: `iyen-bpmn`** (`com.iyensoft.vaadin:iyen-bpmn`, package
   `com.iyensoft.vaadin.flow.bpmn`, `Automatic-Module-Name: com.iyensoft.vaadin.flow.bpmn`),
   following the `iyen-core` conventions.
5. **bpmn.io watermark** — ✅ Licence verified (§8): commercial redistribution is explicitly
   permitted; the only obligation is keeping `.bjs-powered-by` fully visible and unoverlapped.
   Remaining action is a legal sign-off, not a technical decision.

---

## 10. Prior art — how other frameworks solved this

> ✅ **Verification status: VERIFIED against live documentation (2026-09-30).**
>
> **Correction.** An earlier revision of this section claimed the environment had "no outbound
> network access", citing empty results from `npm view` and an HTTPS request to `docs.jmix.io`.
> **That inference was wrong.** The terminal's *output capture* was broken — it returned nothing even
> for `Write-Output "test"` — and empty output was misread as network failure. Routing output through
> a file proved the network works. The claims below have now been checked against live sources and
> re-rated; most were upgraded to 🟢, and one was **materially corrected** (see "two modelers" below).

### 10.1 Jmix (Haulmont) — the closest precedent to what we want

Jmix matters more than any other example here for one reason: **Jmix is built on Vaadin Flow**.
So Jmix BPM is a production, commercially-supported **BPMN modeler embedded in a Vaadin Flow
application** — exactly the problem in this document, already solved by a team that ships it for a
living.

**We are already borrowing from Jmix.** This repo vendors Apache-2.0 Jmix FlowUI code with headers
intact:

| Vendored file | Origin |
|---|---|
| `spring-boot/.../jmix/asynctask/UiAsyncTasks.java` (+ `DelegatingSecuritySupplier`, `DelegatingSecurityRunnable`, `UiAsyncTaskProperties`) | Jmix FlowUI async task execution, `© 2024 Haulmont`, Apache 2.0 |
| `spring-boot/.../jmix/flowui/sys/` — `SessionHolder`, `AppCookies`, `LogoutSupport`, `ExtendedClientDetailsProvider`, `BeanUtil` | Jmix FlowUI system services |
| `core/.../util/WebBrowserTools.java` | uses the `jmixBeforeUnloadListener` key |

So "look at how Jmix does it, and adopt it where Apache 2.0 allows" is an **established practice in
this codebase**, not a new proposal.

#### ⚠️ Correction: Jmix ships **two** modelers, not one

The earlier revision treated "the Jmix modeler" as a single thing. The docs show two distinct
products, and conflating them would have led to the wrong conclusion:

| | **Web Modeler** (`bpm/menu-views/modeler-web.html`) | **Studio Modeler** (`bpm/modeler-studio.html`) |
|---|---|---|
| Where | A **view in the running application**, on the app menu | Inside **IntelliJ IDEA** (Jmix Studio plugin) |
| Audience | End users / analysts, **at runtime** | Developers, at design time |
| Relevance to us | ✅ **This is our precedent** | ❌ Not applicable — IDE tooling |

The docs nav initially showed only "BPMN Modeler" under *Using Studio → Studio Features*, which
suggested the modeler might be IDE-only — that would have undercut this whole comparison. Scanning
the BPM page's links surfaced `menu-views/modeler-web.html`, confirming the **in-app runtime modeler
exists**. The original claim stands, but for a reason that had to be checked rather than assumed.

#### Verified facts

| Aspect | Finding | Status |
|---|---|---|
| **Engine** | **Flowable**, embedded. Docs reference the Flowable `ACT_GE_PROPERTY` table and the `flowable.database-schema` property | 🟢 **Verified** |
| **Commercial** | "The Jmix BPM add-on requires the **BPM subscription**"; served from `global.repo.jmix.io/repository/premium` using licence-key credentials | 🟢 **Verified** |
| **Vaadin Flow UI** | Artifacts `io.jmix.bpm:jmix-bpm-starter` + **`io.jmix.bpm:jmix-bpm-flowui-starter`** | 🟢 **Verified** |
| **In-app runtime modeler** | "The Modeler view provides a canvas for creating and editing BPMN process diagrams **at runtime**" | 🟢 **Verified** |
| **Layout** | "Drag BPMN elements from the **palette at the left**"; "click an element to display its properties … editable in the **right panel**" | 🟢 **Verified** |
| **bpmn-js under the hood** | The Studio modeler documents **Hand tool (H), Lasso tool (L), Space tool (S), Edit label (E)** — diagram-js's built-in tools *and its default keybindings*. Effectively conclusive | 🟢 **High** (not stated verbatim) |
| **Custom properties panel** | Their "BPMN Inspector" has a property **Find** field, parameter reordering, and *Navigate to Code* (creates Spring beans / Java delegates). The stock `bpmn-js-properties-panel` has none of these | 🟢 **High** |
| **Draft vs deployed + versioning** | "Save draft" / **Process Drafts** lookup; "Redeploying creates a **newer version** of the process definition". In Studio: `resources/process-drafts` vs `resources/process`, `<id>.draft.xml`; "both are valid BPMN 2.0 XML files" | 🟢 **Verified** |
| **Import / export** | Export `.bpmn20.xml`; import `.bpmn` or `.bpmn20.xml` | 🟢 **Verified** |
| **Custom element types** | Jmix-specific **Entity Data Task**, **Email Sending Task** — "will appear as standard **Service Task** in other tools but retain their properties" | 🟢 **Verified** |

#### The lessons that matter for us

1. **Server-side properties panel is the validated choice.** Jmix's "BPMN Inspector" is clearly
   *not* the stock `bpmn-js-properties-panel` — it has search, parameter reordering and code
   navigation. Their reason is ours: real process properties need entity pickers, bean lookups, role
   lists, validation and I18N. This stays the recommended default (§3 option 3, Holon
   `PropertyInputForm`) and sidesteps the Preact-vs-React-19 risk entirely. The verified
   "right panel, driven by element click" layout is exactly the `selection.changed` →
   `ElementSelectedEvent` → Java editor flow already implemented in `BpmnDesigner`.

2. **Flowable is the validated engine** — now verified from the docs, not inferred. Open decision #1
   is settled. The `flowable:` namespace gap from §3 is dissolved by lesson 1: a Java property editor
   writes those attributes directly, so no custom moddle descriptor is needed.

3. **The bpmn.io watermark condition is now exactly known** — see §8, which quotes the licence text
   verbatim. No longer an estimate.

4. **Draft / deploy / version is the right persistence model.** Jmix separates *drafts* (work in
   progress) from *deployed process definitions*, and redeploying mints a new version; both are plain
   BPMN 2.0 XML. **Adopt this directly in Phase 2** rather than inventing a scheme.

5. **Custom tasks should degrade to `serviceTask`.** Jmix's Entity Data Task / Email Sending Task
   render as ordinary service tasks in third-party tools while retaining their extension properties.
   That is the right pattern for any IyenSoft-specific palette entries — interoperable by default.

6. **Scope realistically.** Jmix BPM is a subscription-funded add-on with two modelers, a DMN decision
   table modeler, drafts, versioning and code generation. That argues hard for the **restricted
   palette** in open decision #3 (§9): start/end, user task, service task, exclusive gateway.

#### What to steal vs. what to admire

- ✅ **Steal (Apache 2.0, like the existing vendored code):** patterns from Jmix FlowUI core.
- ❌ **Do not copy:** anything from the **BPM add-on** — it is a paid, premium-repository artifact,
  not Apache 2.0. Use it as a **design reference only**; write our own implementation.

### 10.2 Alfresco / Activiti — a ready-made validation rule catalogue

`aborroy/aiup-alfresco` publishes an agent skill, **`workflow-bpmn-validator`**
([skillsdirectory.com](https://www.skillsdirectory.com/skills/aborroy-workflow-bpmn-validator-aiup-alfresco),
graded A, security 100/100, added 2026-09-06). It is a **read-only linter**
(`allowed-tools: Read, Grep, Glob`, `user-invocable: false`) that auto-triggers on `*.bpmn` /
`*-workflow-model.xml` edits. Install: `npx -y skills add aborroy/aiup-alfresco --skill workflow-bpmn-validator`.

It is **not** a designer, and it targets **Alfresco ACS 26.1 / Activiti 5.22**, not Flowable — it
raises an ERROR on any `org.flowable.*` class reference and *requires* `xmlns:activiti`. So it must
**not** be installed to validate our diagrams: it would flag correct Flowable usage as errors.

Its value is as a **rule catalogue for our Phase 5 validator**. These rules are engine-agnostic
(swap `activiti:` → `flowable:`):

- `<process>` must have `id`, `name`, and `isExecutable="true"`.
- Every `<userTask>` needs an assignee or candidate group — otherwise **it can never be claimed**.
- Every `<exclusiveGateway>` with multiple outgoing flows needs a `conditionExpression` on all but
  one; an unconditioned flow that isn't the `default` is an ERROR.
- Every `<serviceTask>` needs `class` / `expression` / `delegateExpression`, else it is a silent no-op.
- Boundary timer events: `cancelActivity` explicit, `timeDuration` valid ISO-8601.
- `formKey` values must resolve to a declared form/type.
- Reject engine-class references not on the runtime classpath (for us, the mirror image: reject
  `org.activiti.*`).

Their variable-naming rule is Alfresco-specific (content-model `prefix:prop` → `prefix_prop`,
colons illegal in process variable names) and does **not** apply to us — but the underlying idea,
*validate expression/variable syntax inside `conditionExpression` and script fields*, does.

Note that `aiup-alfresco` is the Alfresco flavour of the same **AI Unified Process** methodology as
the AIUP skills already installed in this environment (`use-case-spec`, `entity-model`,
`reverse-engineer`, `flyway-migration`).

### 10.3 AIUP PetClinic — descriptive BPMN, and a warning for our validator

`AI-Unified-Process/petclinic` (Apache 2.0) is the reference project for the **AI Unified Process**
([unifiedprocess.ai](https://unifiedprocess.ai/)) — the same methodology as the AIUP skills installed
in this environment. Its stack is strikingly close to ours: **Java 25, Spring Boot 4.1, Vaadin 25.2**,
jOOQ, Flyway, PostgreSQL/Testcontainers.

It keeps three BPMN files in `docs/processes/`, as **specification artifacts** rather than runnable
processes:

| File | Content |
|---|---|
| `customer-record-maintenance.bpmn` | UC-004 → UC-005 → gateway → UC-006 / UC-008 |
| `visit-booking.bpmn` | 5 user tasks, 4 exclusive gateways |
| `veterinarian-lookup.bpmn` | UC-001 → UC-002 |

**All three are identical in kind** (verified by parsing each file):

- `isExecutable="false"` — documentation, not executable.
- **Zero engine namespaces.** Only `bpmn`, `bpmndi`, `dc`, `di`. No `camunda:`, `flowable:`,
  `activiti:` or `zeebe:`.
- `targetNamespace="http://bpmn.io/schema/bpmn"` — the **bpmn.io default**, which is what bpmn-js /
  Camunda Modeler emits for a new diagram. Good evidence they were authored in a bpmn-js editor.
- `collaboration` + `participant` (a pool, e.g. "Spring PetClinic") + `laneSet`/`lane` (e.g.
  "Clinic User").
- Complete BPMNDI (`dc:Bounds`, `di:waypoint`), so they render anywhere.
- `<bpmn:documentation>` prose on the process.
- **User task names carry use case IDs** — "UC-004 Find Owners by Last Name", "UC-009 Book Visit for
  Pet" — tying each node back to `docs/use_cases/`.

#### The entire element vocabulary, across all three files

```
startEvent · endEvent · userTask · exclusiveGateway · sequenceFlow
collaboration · participant · laneSet/lane · documentation
```

No service task, no sub-process, no timer, no boundary event, no parallel gateway.

#### Two things this changes

1. **It answers open decision #3 empirically.** The reference project for this methodology models real
   business processes with **four node types plus pools/lanes**. That is *narrower* than the
   restricted palette proposed in §9 (which also included `serviceTask`). Strong support for starting
   restricted — and for treating **pools/lanes as in scope from day one**, which had not been on the
   list.

2. **⚠️ It exposes a bug waiting to happen in our Phase 5 validator.** In
   `customer-record-maintenance.bpmn`, the two flows out of `Gateway_WhatChanged` carry *names*
   ("owner contact details", "pet details") but **no `conditionExpression` and no `default`**. Under
   the §10.2 rule catalogue that is a hard ERROR — yet the file is perfectly correct, because it is
   descriptive. **Every executable-process rule must be gated on `isExecutable="true"`.** A validator
   that doesn't do this would reject valid specification diagrams. This is exactly the kind of false
   positive that gets a validator switched off and ignored.

#### A second audience for `iyen-bpmn`

This also reveals a use for the module beyond executable workflow: **rendering specification diagrams
in-app**. A read-only `BpmnViewer` pointed at `docs/processes/*.bpmn`, with use-case IDs in task names
turned into links to the specs, is a genuinely useful feature and needs no engine at all. It is
deliverable from Phase 1 alone — before Flowable exists anywhere in the build.

Two implementation consequences for `BpmnViewer`:

- The DI plane references the **collaboration**, not the process
  (`<BPMNPlane bpmnElement="Collaboration_…">`). Any "one process per file" assumption must not be
  baked in. (`BpmnDiagrams.readProcessId` already handles this — it matches the `<process>` element
  directly rather than going through the plane.)
- Pools and lanes must render, so the viewer cannot restrict itself to bare processes.

### 10.4 Other precedents

| Project | Modeler tech | Engine | Takeaway |
|---|---|---|---|
| **Camunda Modeler** | Electron desktop app, **bpmn-js** + `bpmn-js-properties-panel` | Camunda 7/8 | The reference implementation of the properties-panel path 🟢 |
| **Flowable Modeler** (`flowable-ui`) | Angular SPA, bpmn-js–derived canvas | Flowable | Shows `flowable:` extension attributes in practice 🟡 |
| **jBPM / Kogito** | **Stunner** (custom canvas), *not* bpmn-js | jBPM | Counter-example: rolling your own renderer is a multi-year effort 🟡 |
| **Bonita / Zeebe Modeler** | bpmn-js based | own / Zeebe | Reinforces bpmn-js as the de-facto standard 🟢 |

**Conclusion: bpmn-js is effectively the only sane choice.** The real design decisions are the
*engine* and the *properties panel*, and Jmix answers both — now with verified evidence:
**Flowable + a server-side properties panel.**

### 10.5 Revisions to the plan based on this

1. **§3 option 3 (Holon `PropertyInputForm` property editor) is the recommended default.**
2. **Phase 0 spike shrinks** — no Preact/React gating item.
3. **§7 risk table:** "Preact vs React 19" demoted to *avoided by design*; scope creep promoted.
4. **§8 licensing:** exact licence text now quoted; the condition is precisely known.
5. **Open decision #1 (engine) is answered: Flowable.**
6. **NEW — Phase 2 persistence:** adopt Jmix's **draft → deploy → version** split.
7. **NEW — Phase 5 validator:** implement the §10.2 rule catalogue, translated to `flowable:`,
   **gated on `isExecutable="true"`** (§10.3).
8. **NEW — custom palette entries** must serialise as `serviceTask` + extension attributes.
9. **NEW — pools and lanes are in scope** for the viewer from Phase 1 (§10.3).
10. **NEW — spec-diagram rendering is a Phase 1 deliverable** that needs no engine: point a
    read-only `BpmnViewer` at `docs/processes/*.bpmn`.

---

## 11. Sources

### Verified 2026-09-30 (fetched and read)

| Source | What it confirmed |
|---|---|
| https://bpmn.io/license/ | Full licence text — see §8. Commercial use and sale explicitly permitted; watermark must stay visible |
| https://docs.jmix.io/jmix/bpm/index.html | Flowable engine; BPM add-on requires a subscription (premium repo); `jmix-bpm-flowui-starter` |
| https://docs.jmix.io/jmix/bpm/menu-views/modeler-web.html | In-app **runtime** modeler; left palette / right properties panel; drafts, deploy-as-new-version, import/export; custom tasks degrade to `serviceTask` |
| https://docs.jmix.io/jmix/bpm/modeler-studio.html | Studio (IntelliJ) modeler; diagram-js tool keybindings (H/L/S/E); `process-drafts` vs `process`, `.draft.xml` |
| https://www.skillsdirectory.com/skills/aborroy-workflow-bpmn-validator-aiup-alfresco | Full `SKILL.md` of the Alfresco/Activiti BPMN validator — §10.2 rule catalogue |
| https://github.com/AI-Unified-Process/petclinic | AIUP reference project — Java 25 / Spring Boot 4.1 / Vaadin 25.2 / jOOQ / Flyway |
| `docs/processes/*.bpmn` (3 files, parsed) | Descriptive BPMN: `isExecutable="false"`, no engine namespaces, bpmn.io targetNamespace, pools+lanes, 4 node types — §10.3 |
| `registry.npmjs.org/<pkg>/latest` (14 packages) | Exact versions and `license` fields — §8.2. bpmn-js **18.30.1** / custom licence; bpmn-font **SIL** |
| `bpmn-js@18.30.1` `lib/BaseViewer.js`, `lib/util/PoweredByUtil.js` | Watermark markup, inline styles, 53×21 px, `z-index:100`, lightbox — §8.7 |
| `bpmn-js@18.30.1` `dist/assets/{bpmn-js,diagram-js}.css` | Confirmed **no** `.bjs-powered-by` CSS rule exists — styling is inline JS |
| https://bpmn.io/ and https://bpmn.io/faq/ (404) | **No** commercial / OEM / watermark-removal option is offered — §8.7 |

### Reference material (not yet fetched)

- https://bpmn.io/toolkit/bpmn-js/
- https://github.com/bpmn-io/bpmn-js — `examples/` (esp. `bpmn-js-example-model`, `custom-elements`)
- https://github.com/bpmn-io/bpmn-js-examples
- Vaadin 25 docs: *Integrating a Web Component* / `@NpmPackage`, `@JsModule`, `@DomEvent`
- In-repo reference: `calendar/src/main/java/.../VaadinCalendar.java` and
  `calendar/src/main/resources/META-INF/frontend/vaadin-calendar-element.js`

### Still to verify

| Claim to check | Where |
|---|---|
| Flowable 7 + **Java 25** support matrix | https://www.flowable.com/open-source/docs/ |
| Jmix subscription tiers (the `/subscription-plans` URL 404s) | https://www.jmix.io/ |































