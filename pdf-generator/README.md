# Holon Platform Vaadin Flow — PDF generator

`holon-vaadin-flow-pdf-generator` renders **invoices and quotations to PDF** from a plain Java model, through
swappable visual templates and per-tenant branding. It is built on [OpenPDF](https://github.com/LibrePDF/OpenPDF)
and uses [ZXing](https://github.com/zxing/zxing) for payment QR codes.

It is the write-side counterpart of `holon-vaadin-flow-pdf` (the PDF.js *viewer*): this module **produces**
documents, the other one **displays** them.

The module has **no Vaadin and no Spring dependency** — it is usable from a batch job, a REST endpoint or a
Vaadin UI alike.

## Features

- a single immutable `Invoice` model (line items, tax, currency, invoice/quotation switch) with the money maths
  built in (`subtotal()`, `taxAmount()`, `total()`, all scaled to 2 decimals, `HALF_UP`)
- four bundled templates — **Modern Accent**, **Classic Centered**, **Bold Band** and **Minimal Mono** — each
  with a packaged SVG thumbnail for a template picker
- per-tenant branding through `TenantTheme`: display name, tagline, logo, primary / accent / text / muted
  colours and an optional embedded TTF font pair
- per-tenant template allow-lists and defaults through `TenantTemplatePreference`
- optional payment QR codes (UPI, SEPA or a plain URL) embedded directly into the page
- custom templates: implement `InvoiceTemplate` and register it — no change to the module required

## Installation

```xml
<dependency>
    <groupId>com.holon-platform.vaadin</groupId>
    <artifactId>holon-vaadin-flow-pdf-generator</artifactId>
    <version>${holon.vaadin.version}</version>
</dependency>
```

## Quick start

```java
InvoicePdfGenerator generator = InvoicePdfGenerator.builder()
        .registry(TemplateRegistry.ofDefaults())
        .build();

Invoice invoice = new Invoice("INV-2026-0001", LocalDate.now(), LocalDate.now().plusDays(30),
        "Globex Corporation", List.of("500 Market Street", "San Francisco, CA 94105"),
        List.of(new Invoice.LineItem("Monthly subscription", 3, new BigDecimal("249.00"))),
        new BigDecimal("0.0875"), "USD", false);

TenantTheme theme = TenantTheme.builder("acme")
        .displayName("ACME Logistics, Inc.")
        .tagline("Freight forwarding & customs brokerage")
        .primaryColor(new Color(20, 27, 65))
        .accentColor(new Color(245, 130, 32))
        .build();

byte[] pdf = generator.generate(invoice, theme, "bold");
```

`generate(...)` never returns empty bytes: it throws `PdfGenerationException` when the document cannot be
rendered. An unknown template id falls back to `TemplateRegistry.FALLBACK_TEMPLATE_ID` (`"modern"`) with a
warning; a registry that contains neither the requested nor the fallback template throws.

## Bundled templates

| Id        | Name             | Look                                                              |
|-----------|------------------|-------------------------------------------------------------------|
| `modern`  | Modern Accent    | left accent rule, tinted table header, right-aligned totals block  |
| `classic` | Classic Centered | centred masthead between double rules, formal serif-style spacing  |
| `bold`    | Bold Band        | full-width coloured header band with a reversed-out company block  |
| `minimal` | Minimal Mono     | hairline rules, generous whitespace, no fills                      |

Preview thumbnails are packaged at `/META-INF/holon/pdf-generator/templates/{id}-preview.svg` and exposed
through `InvoiceTemplate.previewAsset()`, so a UI can build a visual picker without hard-coding paths.

## Payment QR codes

```java
Invoice withQr = new Invoice(..., PaymentInfo.upi(
        BarcodeService.UpiParams.of("acme@upi", "ACME Logistics, Inc.", "1082.68", "INV-2026-0001")));
```

`PaymentInfo.url(...)` and `PaymentInfo.sepa(...)` are also available. Pass `barcodes(null)` to the builder to
suppress QR rendering entirely (useful for deterministic byte-for-byte tests).

## Tenant themes

`TenantThemeService` resolves the theme and the allowed templates for a tenant.
`TenantThemeService.inMemory(registry)` returns a volatile, thread-safe implementation that holds **no**
tenants; seed it from the application, or implement the interface against whatever store already owns tenant
data.

```java
TenantThemeService themes = TenantThemeService.inMemory(registry);
themes.save(theme);
themes.saveTemplatePreference(new TenantTemplatePreference("acme", List.of("bold", "modern"), "bold"));

List<InvoiceTemplate> choices = themes.templatesFor("acme");
```

## Custom templates

```java
public class MyLayout implements InvoiceTemplate {

    @Override
    public String id() { return "my-layout"; }

    @Override
    public String displayName() { return "My layout"; }

    @Override
    public String description() { return "Corporate letterhead"; }

    @Override
    public String previewAsset() { return "/META-INF/myapp/my-layout-preview.svg"; }

    @Override
    public void render(Document document, Invoice invoice, TenantTheme theme, RenderContext ctx)
            throws Exception {
        document.add(new Paragraph(invoice.title(), ctx.fonts().bold()));
        // PdfPrimitives and QrPrimitives expose the helpers the bundled templates use
    }
}

TemplateRegistry registry = TemplateRegistry.of(new ModernAccent(), new MyLayout());
```

## Spring wiring

The module ships no Spring annotations on purpose. Declare the beans in the application:

```java
@Configuration
public class PdfGeneratorConfig {

    @Bean
    TemplateRegistry invoiceTemplateRegistry(List<InvoiceTemplate> templates) {
        return templates.isEmpty() ? TemplateRegistry.ofDefaults() : TemplateRegistry.of(templates);
    }

    @Bean
    InvoicePdfGenerator invoicePdfGenerator(TemplateRegistry registry) {
        return InvoicePdfGenerator.builder().registry(registry).build();
    }
}
```

Collecting `List<InvoiceTemplate>` means an application contributes a layout simply by publishing a bean.

## Using it from Vaadin

Rendering is CPU-bound; keep it off the UI thread and push the result back through `UI.access(...)`:

```java
UI ui = UI.getCurrent();
CompletableFuture.supplyAsync(() -> generator.generate(invoice, theme, templateId))
        .whenComplete((pdf, failure) -> ui.access(() -> { /* download or notify */ }));
```

`InvoicePdfGenerator.streamFor(...)` returns an `InputStream` for use with Vaadin 25's
`DownloadHandler.fromInputStream(...)`.

See `PdfGeneratorDemoView` in the `demo` module for a complete tenant picker, template gallery and download
flow.

## Thread safety

`InvoicePdfGenerator`, `TemplateRegistry`, `BarcodeService` and the bundled templates are stateless and safe to
share across threads. `Invoice`, `TenantTheme` and `TenantTemplatePreference` are immutable.
