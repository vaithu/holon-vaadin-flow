# iyen-bpmn

Visual **BPMN 2.0** modelling for Vaadin Flow, wrapping the [bpmn.io](https://bpmn.io) toolkit
(`bpmn-js`).

| | |
|---|---|
| Maven | `com.iyensoft.vaadin:iyen-bpmn` |
| Java package | `com.iyensoft.vaadin.flow.bpmn` |
| Requires | Vaadin 25, Java 25 |
| bpmn-js | 18.30.1 (installed by `@NpmPackage`, bundled by Vite) |

---

## Components

| Class | Wraps | Use for |
|---|---|---|
| `BpmnDesigner` | bpmn-js `Modeler` | Editing a process: palette, context pad, undo/redo |
| `BpmnViewer` | bpmn-js `NavigatedViewer` | Read-only rendering with pan/zoom — monitoring and specification diagrams |
| `BpmnValidator` | — | Structural linting before save/deploy. No engine required |

Supporting types: `BpmnElement` (a selected element), `BpmnMarker` (runtime state),
`BpmnValidationIssue` (a validation finding), `BpmnDiagrams` (empty-diagram template and cheap XML
inspection).

The bpmn-js engines are **imported dynamically**, so Vite emits them as separate chunks: an
application that only renders a `BpmnViewer` never downloads the much larger modeller.

---

## Quick start

### Edit a process

```java
BpmnDesigner designer = new BpmnDesigner(service.loadXml(processId));
designer.setSizeFull();

designer.addDiagramChangedListener(e -> saveButton.setEnabled(true));

UI ui = UI.getCurrent();
saveButton.addClickListener(e -> designer.getDiagramXml()
        .thenAccept(xml -> ui.access(() -> {
            service.save(xml);
            Notification.show("Saved");
        })));

layout.add(designer);
layout.setFlexGrow(designer);   // the canvas needs a resolved height
```

`new BpmnDesigner()` with no argument starts a new, empty executable process.

### Render a diagram read-only

```java
BpmnViewer viewer = new BpmnViewer(repository.getProcessXml(definitionId));
viewer.setSizeFull();
```

### Show live process state

```java
viewer.addDiagramReadyListener(e -> {
    viewer.addMarkers(runtime.completedActivityIds(instanceId), BpmnMarker.COMPLETED);
    viewer.addMarkers(runtime.activeActivityIds(instanceId),    BpmnMarker.ACTIVE);
    viewer.addBadge("Activity_Approve", taskCount + " waiting");
});
```

Decorate only **after** `bpmn-ready` — before the import finishes there are no elements to decorate.
Unknown element ids are ignored rather than throwing, so runtime data drifting from the deployed
diagram degrades quietly.

> `addBadge(id, text)` escapes its text and is safe for database or user-supplied values.
> `addOverlay(id, html)` inserts markup **unescaped** — use it only with markup you construct
> yourself.

---

## Validating before deploy

```java
BpmnValidator validator = new BpmnValidator()
        .withSupportedTypes(Set.of("startEvent", "endEvent", "userTask",
                                   "serviceTask", "exclusiveGateway", "sequenceFlow"));

List<BpmnValidationIssue> issues = validator.validate(xml);

if (issues.stream().anyMatch(BpmnValidationIssue::isError)) {
    issues.forEach(i -> log.warn(i.describe()));
    return;   // refuse to deploy
}
```

**Descriptive diagrams are not broken processes.** Every executable-process rule is skipped unless
the process says `isExecutable="true"`. Specification diagrams routinely label the flows out of a
gateway instead of giving them conditions, and name no assignees — that is correct, and reporting
it would bury real problems under false positives.

| Rule | Severity | Applies to |
|---|---|---|
| `document.empty` / `document.malformed` / `document.not-bpmn` / `document.no-process` | ERROR | any |
| `diagram.no-di` — imports but renders blank | WARNING | any |
| `flow.dangling-source` / `flow.dangling-target` / `flow.incomplete` | ERROR | any |
| `process.no-start-event` | ERROR | any |
| `process.no-end-event`, `node.no-incoming`, `node.no-outgoing` | WARNING | any |
| `element.unsupported-type` | ERROR | any, when `withSupportedTypes` is set |
| `engine.foreign-class` — a delegate from another engine | ERROR | any |
| `timer.invalid-duration` | ERROR | any |
| `timer.cancel-activity-unset` | WARNING | any |
| `gateway.missing-condition` | ERROR | **executable only** |
| `gateway.no-default`, `gateway.default-has-condition` | WARNING | **executable only** |
| `user-task.no-assignee` — nobody can claim it | WARNING | **executable only** |
| `service-task.no-implementation` — silent no-op | WARNING | **executable only** |
| `process.no-name` | WARNING | **executable only** |

Branch on `issue.rule()`, not on the message text — rule ids are stable, messages are not.

`withSupportedTypes` is also where a restricted palette is genuinely **enforced**: hiding palette
entries is only a UX affordance, since the context pad can still change an element's type and
imported XML can contain anything.

The parser is hardened against XXE (DTDs and external entities disabled), which matters because
`.bpmn` files are so often uploaded by users.

---

## Localising the toolkit UI

```java
designer.setTranslations(Map.of(
        "Create task",        "Aufgabe erstellen",
        "Create start event", "Startereignis erstellen",
        "Remove",             "Entfernen"));
```

Keys are the English source strings bpmn-js uses as templates; anything not in the map falls back
to English, so a partial dictionary is fine.

---

## Editing element properties

This module deliberately does **not** bundle the bpmn-js properties panel. Real process properties
need entity pickers, bean lookups, role lists, validation and I18N — all of which already exist on
the server. Listen for the selection and drive your own form:

```java
designer.addElementSelectedListener(e -> e.getElement().ifPresentOrElse(
        element -> {
            selectedId = element.id();
            nameField.setValue(element.name());
            assignee.setEnabled(element.isUserTask());   // the form adapts to the element type
        },
        form::clear));                                    // selection cleared

nameField.addValueChangeListener(e -> {
    if (e.isFromClient()) {
        designer.updateProperty(selectedId, "name", e.getValue());
    }
});
```

`updateProperty` goes through the modelling command stack, so it participates in undo/redo and
fires `DiagramChangedEvent` like any other edit.

**Lay the panel out as a flex row**, so the canvas *shrinks* beside it:

```java
var row = Components.layout(designer, panel).horizontal().flexGrow(designer).build();
panel.addClassName(CssClasses.CLASS_FLEX_SHRINK_0);
```

Do not absolutely position a panel *over* the canvas — see the attribution rules below.

---

## Restricting the palette

```java
designer.setRestrictedPalette();   // start/end events, task, exclusive gateway, pool, tools
```

or name the diagram-js actions yourself:

```java
designer.setPaletteEntries("hand-tool", "create.start-event",
                           "create.end-event", "create.task");
```

> **This is a UX affordance, not enforcement.** Hiding a palette entry does not stop a user
> changing an existing element's type through the context pad, and it does not stop imported XML
> containing other element types. Enforce your supported subset by **validating on save/deploy**.

---

## Async reads

Everything that reads state out of the browser returns a `CompletableFuture`, because the value has
to travel to the client and back:

| Method | Returns |
|---|---|
| `getDiagramXml()` | formatted BPMN 2.0 XML |
| `getDiagramSvg()` | standalone SVG, for thumbnails and printing |

These futures complete on a **non-UI thread**. To touch components from the result, re-enter through
`UI.access(...)`.

---

## Sizing

bpmn-js measures its container, so the component needs a resolved, non-zero height:

- call `setSizeFull()` (the constructor already does) or set an explicit height;
- make sure **every ancestor** has a definite height — in a vertical `Layout` that usually means
  growing the diagram with `layout.setFlexGrow(designer)`;
- a zero-height container renders a blank canvas with no error.

---

## ⚠️ Attribution — read before styling

bpmn-js appends a **"powered by bpmn.io" logo** to the canvas. The
[bpmn.io licence](https://bpmn.io/license/) permits commercial use and sale, on one condition:

> The source code responsible for displaying the bpmn.io project watermark … **MUST NOT be removed
> or changed**. When this software is being used in a website or application, the watermark must
> stay **fully visible and not visually overlapped** by other elements.

Concretely, the logo is **53 × 21 px**, inset 15 px from the bottom-right of the canvas, at
`z-index: 100`, styled inline by bpmn-js.

**Rules for applications using this module:**

| ✅ Do | ❌ Don't |
|---|---|
| Put toolbars **above** the canvas or in its **top-left** | Place buttons, FABs or status bars in the **bottom-right** of the canvas |
| Use a flex row so a side panel makes the canvas **shrink** | Absolutely position a panel **over** the canvas |
| Keep your own overlays **below `z-index: 100`** | Raise anything above the logo near that corner |
| Leave `.bjs-powered-by` alone | `display:none`, `opacity:0`, `pointer-events:none` or `!important` rules on it |

There is **no paid option to remove it** — the licence offers no exception, and bpmn.io advertises
no OEM or white-label arrangement. Treat it as a permanent design element.

Note: `getDiagramSvg()` exports the diagram only. The logo is a sibling DOM element, so **exports
and thumbnails carry no watermark**.

---

## Third-party licences

Applications using this module pull the following into their frontend bundle. This jar itself
contains no third-party JavaScript — `@NpmPackage` installs it into the *consuming application's*
`node_modules` at its build time.

| Package | Version | Licence |
|---|---|---|
| `bpmn-js` | 18.30.1 | **bpmn.io License** — MIT grant plus the watermark condition above. Note it publishes `SEE LICENSE IN LICENSE` rather than an SPDX id, so automated scanners may flag it as "custom". © Camunda Services GmbH |
| `diagram-js` | 15.x | MIT |
| `bpmn-moddle` | 10.x | MIT |
| `bpmn-font` | 0.13.x | **SIL Open Font License** |
| `moddle`, `moddle-xml`, `min-dash`, `min-dom`, `tiny-svg`, `didi`, `path-intersection` | — | MIT |

This module itself is licensed under the Apache License 2.0, like the rest of the project.

---

## Status

**Phase 1 complete and production-ready**: designer, viewer, markers and badges, server-side
property editing, validation, localisation.

Hardening already in place:

- bpmn-js engines lazy-loaded as separate Vite chunks;
- the diagram survives a DOM move (Vaadin relocating the element does not wipe unsaved edits), and
  is restored if the element is removed and re-added;
- `addBadge` escapes its text; the raw-HTML variant is documented as trusted-markup only;
- the validator's XML parser is XXE-hardened and never writes to stderr;
- unknown element ids in `addMarker` / `addBadge` are ignored rather than throwing;
- all server-invoked client methods await initialisation, so call ordering cannot race.

### Not implemented

Process **execution** — deploying to an engine, running instances, user-task inboxes — is out of
scope for this module. It needs a datasource, an engine dependency and a transaction strategy, and
belongs in a separate module (`iyen-bpmn-flowable`). See `BPMN_DESIGNER_RESEARCH.md` in the
repository root for the design, including the draft → deploy → version persistence model.

Everything in this module works without an engine: modelling, rendering, validating, and decorating
diagrams with state you obtain from wherever you like.

### Known limitations

- **Palette filtering uses diagram-js internals.** It is written defensively — if a future bpmn-js
  changes those internals, the palette silently stays unfiltered rather than the component
  breaking. Enforcement lives in `BpmnValidator.withSupportedTypes(...)`.
- **The validator checks top-level flow nodes only.** Sub-process contents form their own scope;
  reporting across scopes produced confusing "unreachable" results, so it is deliberately omitted.
- **No read-only mode on `BpmnDesigner`.** Use `BpmnViewer` instead — it is a genuinely read-only
  engine rather than an editor with its controls hidden.




