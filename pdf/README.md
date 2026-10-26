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
**no frontend/Vite rebuild is required**. PDF.js is self-hosted: the required assets are packaged into the
module jar at build time and loaded from the application itself, with no third-party CDN involved at runtime.
See [Self-hosted PDF.js](#self-hosted-pdfjs) to serve them from elsewhere.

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

## Self-hosted PDF.js

PDF.js is **self-hosted by default**: the build downloads the pinned `pdfjs-dist` release, verifies its
SHA-512 against the hash recorded in `pom.xml`, and packages the required subset into the module jar under
`META-INF/resources/pdfjs`. Nothing is fetched from a third-party CDN at runtime, so the component works
offline and in air-gapped installations, keeps tenant IP addresses off a third party, and is compatible with
a `script-src 'self'` content security policy.

Only what the component actually requests is bundled — about 5.5 MB uncompressed (roughly 2.7 MB in the jar):

| Bundled | Size | Fetched |
| --- | --- | --- |
| `build/pdf.min.mjs`, `build/pdf.worker.min.mjs`, `web/pdf_viewer.mjs`, `web/pdf_viewer.css`, `web/images/` | 2.2 MB | on first document |
| `cmaps/`, `standard_fonts/`, `wasm/`, `iccs/` | 3.3 MB | only when a document needs CJK encodings, non-embedded fonts, JPEG2000 images or ICC profiles |

`legacy/`, `types/` and `image_decoders/` are deliberately excluded. No binaries are committed to the
repository; the tarball is cached under `~/.m2/repository/.cache/pdfjs-dist/<version>` so `mvn clean` does
not re-download it and offline builds keep working.

### Upgrading PDF.js

`PDFViewer` hard-fails when the API and viewer builds disagree, so the packaged assets and the client pin must
match. Update **both** `pdfjs.version` in `pom.xml` and `PDFJS_VERSION` in `holon-pdf-viewer.js`, plus
`pdfjs.tarball.sha512` (the npm `dist.integrity` value converted from base64 to hex). The build fails if the
two versions drift apart or if the checksum does not match.

### Serving the assets from somewhere else

Override the base URL to use a shared corporate asset host, or the public CDN. Relative values are resolved
against the application root client side, so they keep working under a non-root servlet context path; the
literal value `cdn` selects the jsDelivr build of the pinned version.

Deployment-wide, without touching view code:

```properties
-Dholon.vaadin.pdf.pdfjs-base-url=https://assets.example.com/pdfjs
```

Programmatically, or per component:

```java
PdfViewer.setDefaultPdfJsBaseUrl("https://assets.example.com/pdfjs");

PdfViewer viewer = PdfViewer.builder().pdfJsBaseUrl("cdn").src(handler).build();
```

The client resolution order is: the component's `pdfJsBaseUrl` property, then
`window.Vaadin.holonPdfViewer.baseUrl`, then the bundled copy.

This is **deployment** configuration, not per-request state: the value is read when a viewer is constructed,
so changing the default does not affect viewers that already exist. In a multi-tenant application all tenants
share the same engine assets — only the *documents* are tenant-scoped.

To build without the bundled assets (falling back to whatever base URL is configured), use
`-Dpdfjs.bundle.skip=true`.

> **CSP:** the defaults need `script-src 'self'`, `style-src 'self'` and `connect-src 'self'`. The worker is
> always bootstrapped from a `blob:` URL, so `worker-src blob:` is required regardless of the base.

## Notes and limitations

- The component renders into the **light DOM**. PDF.js' annotation editor relies on `document.getSelection()`
  and document-level listeners, which do not behave correctly across a shadow boundary.
- PDF.js is pinned to version `6.4.299`; the API build and the viewer build are version-checked against each
  other at runtime and must be upgraded together.
- Document URLs must be same-origin, or be served with CORS headers allowing the application origin.
- The signature and comment editors of the upstream PDF.js viewer are not exposed, because they depend on
  dialog managers that only ship with the full prebuilt `viewer.html`.
