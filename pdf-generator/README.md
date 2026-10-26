# Holon Platform Vaadin Flow — PDF generator

`holon-vaadin-flow-pdf-generator` turns **any Java model into a themed PDF document**, through swappable
visual templates and per-tenant branding. It is built on [OpenPDF](https://github.com/LibrePDF/OpenPDF) and
uses [ZXing](https://github.com/zxing/zxing) for QR codes.

It is the write-side counterpart of `holon-vaadin-flow-pdf` (the PDF.js *viewer*): this module **produces**
documents, the other one **displays** them.

The module has **no Vaadin and no Spring dependency** — it is usable from a batch job, a REST endpoint or a
Vaadin UI alike.

## Three layers

| Layer | Package | What it owns |
|-------|---------|--------------|
| **Generic core** | `…pdf.generator` | the document lifecycle, page size and margins, font loading, the branded footer, QR rendering, template resolution and tenant theming — all of it domain-neutral (`PdfGenerator<T>`, `PdfTemplate<T>`, `RenderContext<T>`) |
| **Document spine** | `…pdf.generator.layout` | the shape every business document shares — masthead, title, metadata strip, party blocks, a table, totals, notes, optional payment QR (`PdfDocument`, `DocumentView`, `DocumentContext`) and the four bundled looks |
| **Bundled domains** | `…pdf.generator.document`, `…pdf.generator.accounting` | ready-made models with the money maths built in: `BusinessDocument` (seven commercial kinds) plus `Receipt`, `Statement`, `Voucher`, `DunningLetter`, `TrialBalance` and `TaxSummary` |

The pay-off of the middle layer: **a new document type costs one record and one `describe()` method**, and it
immediately renders in all four looks. No layout code is written per domain.

Drop to the core (`PdfTemplate<T>`) only when a document genuinely cannot be expressed as the spine — a
certificate with a watermark, a label sheet, a chart-heavy report.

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
BusinessDocument invoice = BusinessDocument.invoice("INV-2026-0001")
        .billTo("Globex Corporation", "500 Market Street", "San Francisco, CA 94105")
        .item("Monthly subscription", 3, new BigDecimal("249.00"))
        .taxPercent(8.75)
        .payUpi("acme@upi", "ACME Logistics, Inc.")
        .build();

byte[] pdf = Documents.<BusinessDocument>generator().generate(invoice);
```

That is the whole thing. The issue date defaults to today, the due date to 30 days later, the currency to
`USD`, the layout to **Modern Accent**, and the QR amount and reference are filled in from the document at
render time.

One generator serves **every** domain, because all of them are `PdfDocument`s:

```java
PdfGenerator<PdfDocument> generator = Documents.generator(themes);

generator.generate(invoice,      theme, "bold");
generator.generate(receipt,      theme, "bold");
generator.generate(trialBalance, theme, "minimal");
```

`generate(...)` never returns empty bytes: it throws `PdfGenerationException` when the document cannot be
rendered. An unknown template id falls back to `TemplateRegistry.fallback()` — the first registered template —
with a warning; an empty registry throws.

## Bundled documents

### Commercial documents — one model, seven kinds

`BusinessDocument` covers every priced or itemised document in a CRM / invoicing flow. The `DocumentKind`
decides the printed title, the date wording, whether a payment QR appears and how the total is labelled.

| Starter | Kind | Payable | Priced | Notes |
|---------|------|---------|--------|-------|
| `BusinessDocument.invoice(no)` | `INVOICE` | yes | yes | due date defaults to issue + 30 days |
| `BusinessDocument.quotation(no)` | `QUOTATION` | no | yes | nothing owed yet, so no QR even with payment info |
| `BusinessDocument.proforma(no)` | `PROFORMA` | yes | yes | advance request |
| `BusinessDocument.creditNote(no)` | `CREDIT_NOTE` | no | yes | credit; pair with `.reference(invoiceNo)` |
| `BusinessDocument.debitNote(no)` | `DEBIT_NOTE` | yes | yes | additional charge |
| `BusinessDocument.deliveryNote(no)` | `DELIVERY_NOTE` | no | no | quantities only, no money columns |
| `BusinessDocument.purchaseOrder(no)` | `PURCHASE_ORDER` | no | yes | placed with a vendor |

```java
BusinessDocument delivery = BusinessDocument.deliveryNote("DN-2026-0019")
        .billTo(customer)
        .shipTo(Party.of("Globex Warehouse 4", "88 Dock Road", "Oakland, CA 94607"))
        .item("Server rack unit", 4, BigDecimal.ZERO)
        .build();
```

`subtotal()`, `taxAmount()` and `total()` are derived, never stored, so the printed totals cannot drift from
the lines.

### Accounting documents

| Model | Prints | Built-in arithmetic |
|-------|--------|---------------------|
| `Receipt` | money received, method, transaction reference, allocation across open invoices | `allocatedAmount()`, `unappliedAmount()`, `isSettledInFull()` |
| `Statement` | period activity with a running balance and ageing buckets | `totalCharges()`, `totalCredits()`, `closingBalance()` |
| `Voucher` | a journal / payment / receipt / contra voucher with debit and credit lines and approval slots | `totalDebits()`, `totalCredits()`, `isBalanced()` — `build()` refuses an unbalanced voucher |
| `DunningLetter` | a reminder at a chosen `DunningLevel`, listing overdue documents with days overdue | `totalOverdue()`, `oldestDaysOverdue()` |
| `TrialBalance` | accounts as at a date, in debit and credit columns | `totalDebits()`, `totalCredits()`, `difference()`, `isBalanced()` |
| `TaxSummary` | taxable, tax and gross amounts per rate band for a period | `totalTaxable()`, `totalTax()`, `totalGross()` |

```java
Receipt receipt = Receipt.number("RCP-2026-0113")
        .from(customer)
        .paid(new BigDecimal("4000.00"), PaymentMethod.BANK_TRANSFER)
        .transactionReference("FT26101400291")
        .against("INV-2026-0001", issuedOn, new BigDecimal("5248.82"), new BigDecimal("3500.00"))
        .balanceRemaining(new BigDecimal("2148.82"))
        .currency("USD")
        .build();

byte[] pdf = Documents.<Receipt>generator().generate(receipt, theme, "classic");
```

```java
Voucher voucher = Voucher.number("JV-2026-0087", VoucherType.JOURNAL)
        .narration("Accrual of October consulting revenue")
        .debit("1200", "Accounts receivable", new BigDecimal("5248.82"))
        .credit("4000", "Consulting revenue", new BigDecimal("4826.50"))
        .credit("2200", "Sales tax payable", new BigDecimal("422.32"))
        .approval("Prepared by").approval("Approved by")
        .build();   // throws IllegalStateException if debits != credits
```

## Adding your own document type

Implement `PdfDocument` — one method — and you inherit all four looks, the branded masthead and footer, the
tenant theming and the QR plumbing.

```java
public record Certificate(String number, String holder, LocalDate awardedOn, String course)
        implements PdfDocument {

    @Override
    public DocumentView describe(DocumentContext context) {
        return DocumentView.titled("CERTIFICATE OF COMPLETION")
                .reference(number)
                .meta("Awarded", context.date(awardedOn))
                .party(Party.of(holder).asBlock("Awarded to"))
                .table(List.of(DocumentView.Column.text("Course", 3f),
                                DocumentView.Column.text("Result", 1f)),
                        List.of(DocumentView.Row.of(course, "Passed")))
                .note("This certificate is issued electronically and requires no signature.")
                .build();
    }
}

byte[] pdf = Documents.<Certificate>generator().generate(certificate, theme, "minimal");
```

`DocumentContext` supplies what formatting needs: `theme()`, `money(amount)`, `date(date)` and the optional
`barcodes()` service. A `describe()` method returns **already-formatted strings** — the layouts never do
arithmetic or locale work.

Override `currencyCode()` if the document carries its own currency; the generator picks it up automatically.

`DocumentView.Table` validates that every row has exactly as many cells as there are columns, so a ragged
model fails fast at `describe()` time rather than producing a corrupt page.

## Bundled layouts

| Id        | Name             | Look                                                              |
|-----------|------------------|-------------------------------------------------------------------|
| `modern`  | Modern Accent    | left accent rule, tinted table header, right-aligned totals block  |
| `classic` | Classic Centered | centred masthead between double rules, formal serif-style spacing  |
| `bold`    | Bold Band        | full-width coloured header band with a reversed-out company block  |
| `minimal` | Minimal Mono     | hairline rules, generous whitespace, no fills                      |

Preview thumbnails are packaged at `/META-INF/holon/pdf-generator/templates/{id}-preview.svg` and exposed
through `PdfTemplate.previewAsset()`, so a UI can build a visual picker without hard-coding paths.

Use `PdfTemplate.preview(theme)` rather than loading the raw asset: it re-tints the thumbnail with the
tenant's brand colours, so the picker shows what the tenant will actually get.

```java
byte[] svg = template.preview(themes.forTenant("acme"));
image.setSrc("data:image/svg+xml;base64," + Base64.getEncoder().encodeToString(svg));
```

Tinting works on SVG assets that declare these style rules; any rule the asset omits is left alone, so a
deliberately theme-independent layout such as `minimal` renders the same for every tenant.

| Rule             | Filled with                                      |
|------------------|--------------------------------------------------|
| `.accent-bg`     | `theme.accentColor()` as a fill                  |
| `.accent-stroke` | `theme.accentColor()` as a stroke                |
| `.accent-fg`     | a readable text colour over the accent           |
| `.ink`           | `theme.textColor()`                              |
| `.muted`         | `theme.mutedColor()`                             |
| `.muted-stroke`  | `theme.mutedColor()` as a stroke                 |

## Payment QR codes

```java
BusinessDocument.invoice("INV-1").billTo("Globex").payUpi("acme@upi", "ACME Logistics, Inc.")
BusinessDocument.invoice("INV-1").billTo("Globex").paySepa("DE89370400440532013000", "ACME")
BusinessDocument.invoice("INV-1").billTo("Globex").payment(PaymentInfo.url("https://pay.example.com/INV-1"))
```

`Statement` and `DunningLetter` accept the same `payUpi` / `paySepa` / `payment` calls, for the closing
balance and the overdue total respectively.

The requested amount and the payment reference are taken from the document itself, so they can never drift out
of sync with the totals. A document that is not payable — a quotation, a credit note — prints no QR even when
payment information is attached. Pass `barcodes(null)` to the generator builder to suppress QR rendering
entirely (useful for deterministic byte-for-byte tests).

## Writing a custom layout

When the spine cannot express a document, implement `PdfTemplate<T>` and hand the registry to the generic
builder:

```java
class LabelSheet implements PdfTemplate<Shipment> {

    @Override public String id() { return "labels"; }
    @Override public String displayName() { return "Label sheet"; }
    @Override public String description() { return "A4 sheet of 24 shipping labels"; }
    @Override public String previewAsset() { return "/META-INF/myapp/labels-preview.svg"; }

    @Override
    public void render(Document document, RenderContext<Shipment> ctx) throws Exception {
        document.add(new Paragraph(ctx.model().trackingNumber(), ctx.fonts().bold(18)));
        document.add(PdfPrimitives.spacer(12f));
        // PdfPrimitives and QrPrimitives expose every helper the bundled layouts use
    }
}

PdfGenerator<Shipment> generator = PdfGenerator.<Shipment>builder()
        .registry(TemplateRegistry.of(new LabelSheet()))
        .build();
```

The core still handles the document lifecycle, the margins, the font pair, the branded footer and the tenant
theme — the template only draws its own content. `RenderContext<T>` gives it `model()`, `theme()`, `fonts()`,
`money(amount)` and the optional `barcodes()` service.

### Generator options

```java
PdfGenerator<MyDoc> generator = PdfGenerator.<MyDoc>builder()
        .registry(registry)                     // required
        .themes(TenantThemeService.inMemory())  // enables generateFor(tenantId, model)
        .currency(MyDoc::currencyCode)          // per-document currency formatting
        .barcodes(BarcodeService.get())         // null to disable QR rendering
        .margin(36f)                            // page margin, in points
        .build();
```

Output helpers: `generate(...)` returns `byte[]`, `streamFor(...)` returns an `InputStream` (handy with
Vaadin 25's `DownloadHandler.fromInputStream(...)`), and `writeTo(..., OutputStream)` / `writeTo(..., Path)`
write straight to a sink.

## Tenant themes

`TenantTheme` carries the display name, tagline, logo, primary / accent / text / muted colours and an optional
embedded TTF font pair. Colours accept either `java.awt.Color` or a CSS hex string.

`TenantThemeService` resolves the theme for a tenant and remembers which templates that tenant may use.
`TenantThemeService.inMemory()` returns a volatile, thread-safe implementation that starts empty; seed it from
the application, or implement the interface against whatever store already owns your tenant data.

```java
TenantThemeService themes = TenantThemeService.inMemory();
themes.save(theme, "bold", "bold", "modern");   // theme, default template, allow-list

PdfGenerator<PdfDocument> generator = Documents.generator(themes);
byte[] pdf = generator.generateFor("acme", invoice);   // theme and layout both resolved from the tenant

// to render a template picker:
Collection<PdfTemplate<PdfDocument>> choices =
        Documents.<PdfDocument>templates().forTenant(themes.templatePreference("acme"));
```

## Spring wiring

The module ships no Spring annotations on purpose. Declare the beans in the application:

```java
@Configuration
public class PdfGeneratorConfig {

    @Bean
    TemplateRegistry<PdfDocument> documentTemplateRegistry(ObjectProvider<PdfTemplate<PdfDocument>> templates) {
        List<PdfTemplate<PdfDocument>> contributed = templates.stream().toList();
        return contributed.isEmpty() ? Documents.templates() : TemplateRegistry.of(contributed);
    }

    @Bean
    TenantThemeService tenantThemeService() {
        return TenantThemeService.inMemory();
    }

    @Bean
    PdfGenerator<PdfDocument> documentPdfGenerator(TemplateRegistry<PdfDocument> registry,
            TenantThemeService themes) {
        return Documents.generator(registry, themes);
    }
}
```

Collecting `PdfTemplate<PdfDocument>` beans means an application contributes a layout simply by publishing one.

## Using it from Vaadin

Rendering is CPU-bound; keep it off the UI thread and push the result back through `UI.access(...)`:

```java
UI ui = UI.getCurrent();
CompletableFuture.supplyAsync(() -> generator.generate(document, theme, templateId))
        .whenComplete((pdf, failure) -> ui.access(() -> { /* download or notify */ }));
```

See `PdfGeneratorDemoView` in the `demo` module for a complete tenant picker, document-type picker, template
gallery and download flow.

## Thread safety

`PdfGenerator`, `TemplateRegistry`, `BarcodeService` and the bundled layouts are stateless and safe to share
across threads. Every bundled document model, `TenantTheme`, `PaymentInfo` and `TenantTemplatePreference` are
immutable.
