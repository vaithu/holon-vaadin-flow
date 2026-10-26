# Holon Platform Vaadin Flow — PDF viewer

`holon-vaadin-flow-pdf` provides **`PdfViewer`**, a fully featured PDF viewer component for Vaadin Flow built on
[Mozilla PDF.js](https://mozilla.github.io/pdf.js/).

It wraps PDF.js' own viewer component library (`PDFViewer`, `PDFFindController` and `AnnotationEditorUIManager`)
behind a server-side Java API and a Lumo/Aura themed toolbar.

## Features

**Viewing**

- continuous scrolling with a virtualised page stream
- selectable, copyable text through the PDF.js text layer
- thumbnail sidebar for jumping to any page
- previous / next page buttons and a direct page-number input
- zoom in / out, plus the symbolic modes `AUTOMATIC`, `PAGE_FIT`, `PAGE_WIDTH` and `ACTUAL_SIZE`
- clockwise and counterclockwise rotation
- full-text search with match counting and highlight-all
- printing (rasterised at 150 DPI into a hidden frame, so it works for every source type and needs no browser
  PDF plug-in)
- downloading
- full screen toggle
- `Ctrl+F`, `Ctrl` `+`/`-`/`0` and `Ctrl+S` shortcuts, and `Ctrl`+wheel zooming

**Annotating** (opt-in through `setAnnotationsEnabled(true)`)

- free text, highlight, freehand ink and image stamp tools
- colour, thickness and font-size controls
- predefined rubber-stamp badges — `PAID`, `APPROVED`, `REJECTED`, `DRAFT`, `CONFIDENTIAL` — applied with a
  single click and freely movable and resizable afterwards
- undo / redo / delete
- annotations are **real PDF annotations**: they are embedded into the bytes produced by `download()` and
  `saveAnnotations()`, and can be re-read with any PDF library

## Installation

```xml
<dependency>
    <groupId>com.holon-platform.vaadin</groupId>
    <artifactId>holon-vaadin-flow-pdf</artifactId>
    <version>${holon.vaadin.version}</version>
</dependency>
```

The custom element is served as a plain static resource from `META-INF/resources/pdf/holon-pdf-viewer.js`, so
**no frontend/Vite rebuild is required**. PDF.js itself is imported lazily from the jsDelivr CDN the first time
a document is opened; the application therefore needs outbound access to `cdn.jsdelivr.net` (or a mirror).
See [Self-hosting PDF.js](#self-hosting-pdfjs) if that is not acceptable.

## Usage

### Displaying a document

```java
PdfViewer viewer = PdfViewer.builder()
        .src(DownloadHandler.forFile(invoicePdf))
        .fileName("invoice-2026-001.pdf")
        .zoom(PdfZoom.PAGE_WIDTH)
        .sidebarOpen(true)
        .fullSize()
        .build();
```

Sources can be supplied as a URL, a `DownloadHandler`, a `byte[]` or a `java.io.File`:

```java
viewer.setSrc("https://example.org/report.pdf");
viewer.setSrc(DownloadHandler.fromInputStream(event -> streamFromStorage(id)));
viewer.setSrc(pdfBytes, "report.pdf");
viewer.setSrc(new File("/var/documents/report.pdf"));
viewer.clear();
```

> `PdfViewer` has no intrinsic size — give it an explicit height, or let a flex parent stretch it, otherwise
> the scrollable page area collapses.

### Driving the viewer from the server

```java
viewer.setPage(4);
viewer.nextPage();
viewer.setZoom(1.5);
viewer.rotate(90);
viewer.search("invoice total");
viewer.print();
viewer.download();
```

### Reacting to the client

```java
viewer.addDocumentLoadListener(event -> pageCount.setText(event.getPageCount() + " pages"));
viewer.addPageChangeListener(event -> position.setText("Page " + event.getPage()));
viewer.addSearchResultListener(event -> hits.setText(event.getMatchCount() + " matches"));
viewer.addErrorListener(event -> Notification.show(event.getMessage()));
```

### Annotating and saving

```java
viewer.setAnnotationsEnabled(true);
viewer.setStampPresets(PdfStamp.PAID, PdfStamp.APPROVED, PdfStamp.REJECTED);

// Receives the full PDF, annotations included.
viewer.setSaveHandler(UploadHandler.inMemory((metadata, bytes) -> repository.store(invoiceId, bytes)));
viewer.addAnnotationsSavedListener(event -> Notification.show("Saved " + event.getSize() + " bytes"));

// Apply a badge to the current page from server-side logic.
viewer.addStamp(PdfStamp.APPROVED);

// Or activate a tool and let the user draw.
viewer.setAnnotationTool(PdfAnnotationTool.INK);
```

Toggling `setAnnotationsEnabled(…)` on an already loaded document transparently reloads it, because PDF.js can
only create its annotation editor while a document is being opened. Unsaved annotations are lost in that case.

### Localisation

```java
viewer.setI18n(new PdfViewerI18n()
        .setFindPlaceholder("Cerca nel documento…")
        .setPreviousPage("Pagina precedente")
        .setNextPage("Pagina successiva")
        .setStampLabel(PdfStamp.PAID, "PAGATO"));
```

### Trimming the toolbar

Every toolbar group can be switched off individually:

```java
viewer.setToolbarVisible(true);
viewer.setSidebarEnabled(false);
viewer.setZoomEnabled(true);
viewer.setRotateEnabled(false);
viewer.setSearchEnabled(true);
viewer.setPrintEnabled(false);
viewer.setDownloadEnabled(true);
viewer.setFullscreenEnabled(false);
```

## Theming

The component styles itself from layered custom-property fallbacks (`--lumo-*`, then `--vaadin-*`, then a
literal), so a single stylesheet serves both the Lumo and the Aura theme. The background can be overridden
directly:

```css
holon-pdf-viewer {
  --holon-pdf-background: #263238;
  --holon-pdf-toolbar-background: #37474f;
}
```

## Self-hosting PDF.js

By default the PDF.js engine, worker, stylesheet, CMaps, standard fonts, ICC profiles and WASM modules are
fetched from `https://cdn.jsdelivr.net/npm/pdfjs-dist@6.4.299`. Air-gapped installations, strict
`script-src`/`connect-src` content security policies and data-residency reviews usually require these assets
to be served by the application itself, so the base URL is configurable.

Copy the matching `pdfjs-dist` release into the application's static resources, keeping the package layout:

```
src/main/resources/META-INF/resources/pdfjs/
├── build/          (pdf.min.mjs, pdf.worker.min.mjs)
├── web/            (pdf_viewer.mjs, pdf_viewer.css, images/)
├── cmaps/
├── iccs/
├── standard_fonts/
└── wasm/
```

```bash
npm pack pdfjs-dist@6.4.299
```

Then point the viewer at it. The value may be absolute or relative; relative values are resolved against the
application root client side, so they keep working under a non-root servlet context path.

Deployment-wide, without touching any view code:

```properties
-Dholon.vaadin.pdf.pdfjs-base-url=pdfjs
```

Deployment-wide, programmatically (for example from a `ServletContextListener` or a Spring
`@PostConstruct`):

```java
PdfViewer.setDefaultPdfJsBaseUrl("pdfjs");
```

Or per component, which overrides the deployment default:

```java
PdfViewer viewer = PdfViewer.builder()
        .pdfJsBaseUrl("pdfjs")
        .src(handler)
        .build();
```

The resolution order on the client is: the component's `pdfJsBaseUrl` property, then
`window.Vaadin.holonPdfViewer.baseUrl` (useful when the base is injected by a bootstrap script rather than
from Java), then the CDN default.

This is **deployment** configuration, not per-request state: the value is read when a viewer is constructed,
so changing the default does not affect viewers that already exist. In a multi-tenant application all tenants
share the same engine assets, which is what you want — only the *documents* are tenant-scoped.

> **CSP:** whichever base is used must be allowed by `script-src` (engine and viewer modules), `style-src`
> (`pdf_viewer.css`), `connect-src` (CMaps, fonts, WASM, ICC profiles) and `img-src`. The worker is always
> bootstrapped from a same-origin `blob:` URL, so `worker-src blob:` is required regardless of the base.

## Notes and limitations

- The component renders into the **light DOM**. PDF.js' annotation editor relies on `document.getSelection()`
  and document-level listeners, which do not behave correctly across a shadow boundary.
- PDF.js is pinned to version `6.4.299`; the API build and the viewer build are version-checked against each
  other at runtime and must be upgraded together.
- Document URLs must be same-origin, or be served with CORS headers allowing the application origin.
- The signature and comment editors of the upstream PDF.js viewer are not exposed, because they depend on
  dialog managers that only ship with the full prebuilt `viewer.html`.
