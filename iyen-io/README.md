# iyen-io — bulk import and export

Transactional, batched, all-or-nothing bulk data loading and extraction for Holon Platform
`Datastore`-backed Vaadin Flow listings.

## Why a separate module

`iyen-io` is a separate Maven module rather than part of `iyen-core` because it pulls in Apache POI
(`poi-ooxml`, ~12 MB of transitive jars) and Commons CSV. Keeping them here means every existing
`iyen-core` consumer is unaffected; only applications that actually want bulk import/export take on
the file-format dependencies.

`iyen-core` requires **no changes**: the three options are added through the existing
`GridToolbar.enableOptionsMenu()` / `addOptionsMenuAction(...)` hook.

```xml
<dependency>
    <groupId>com.iyensoft.vaadin</groupId>
    <artifactId>iyen-io</artifactId>
    <version>${iyen.version}</version>
</dependency>
```

## The three user-facing options

| Option | Class | What the user gets |
| --- | --- | --- |
| Download import template | `ImportTemplate` | A CSV/XLSX file containing the guidance block, the exact header row and one valid example row |
| Import from file | `BulkImportDialog` | Upload, batched progress, and on failure a precise "row N, column X, found Y, fix it like this" report |
| Export to file | `BulkExportDialog` | Format picker with plain-language descriptions, an on-screen preview of the exact file layout, batched progress, and a file that can be re-imported unchanged |

## Telling the user what format to use

Nothing is described in prose that could drift out of date — every explanation is generated from
the same `ImportSchema` the parser and exporter use.

**On screen**, both dialogs show a collapsible *format* panel (`SchemaPreview.formatPanel`)
containing:

- the exact header row and one valid example row, laid out as a table, so the user can compare it
  against their own spreadsheet at a glance;
- a per-column breakdown — Column / Required (import only) / Format / Example / Notes.

**In the export dialog**, additionally:

- each format carries a `TabularFormat#getDescription()` shown under the picker ("Plain text, one
  record per line. Opens anywhere…" vs "A real Excel workbook with the data on a *Data* sheet…"),
  so the user can choose without knowing the file formats themselves;
- the resulting file name is shown before the download starts;
- the rules that apply to the whole file are listed: the current filter is applied, values are
  written in the format the importer expects, and the column instructions travel with the file.

**In the file itself**, the exported workbook carries the same guidance block as the import
template (`includeGuidance`, on by default), so whoever receives the export also receives the
instructions for filling it in and sending it back.

### A template catalogue for the whole application

A template that lives behind an import button can only be found by a user who is already on the
right screen. As soon as an application imports more than one kind of record, publish the whole
set in one place with `ImportTemplateCatalog` and `ImportTemplateGallery`:

```java
ImportTemplateCatalog catalog = ImportTemplateCatalog.builder()
        .entry(ProductImportSchema.get(), "Everything you sell.", "Products view")
        .entry(CustomerOrderImportSchema.get(), "Orders placed by your customers.", "Orders view")
        .build();

add(new ImportTemplateGallery(catalog));
```

The gallery renders one card per import — title, description, where it is run, how many columns
are required, Excel and CSV template downloads, and the same collapsible format panel the import
dialog shows. With more than one entry it also offers every template as a single zip
(`ImportTemplate.writeArchive`), and past four entries it adds a search field that matches entity
names, descriptions **and** column headings, so "the file with the VAT number in it" is findable.

Because every card is generated from the same `ImportSchema` the importer validates against, the
catalogue cannot advertise a format that would then be rejected. Each entry gets a stable
URL-friendly key derived from its entity label (`Sales order` → `sales-order`), and the builder
refuses two entries that would share one.

## Defining the schema

One `ImportSchema` drives all three options, so the template, the parser and the export can never
disagree about the format.

```java
public static final ImportSchema PRODUCTS = ImportSchema.builder("Product", TARGET)
        .column(ImportColumn.of(ID, "Id"))
        .column(ImportColumn.of(CODE, "Code").required().notes("Must be unique"))
        .column(ImportColumn.of(NAME, "Name").required())
        .column(ImportColumn.of(QUANTITY, "Quantity"))
        .column(ImportColumn.of(LAUNCH_DATE, "Launch date"))
        .note("Do not rename or reorder the header row.")
        .build();
```

Parsers, format hints and example values are derived from the `Property` type (`String`, the
integral and decimal numeric types, `Boolean`, `LocalDate`/`LocalDateTime`/`LocalTime`, and enums).
Override any of them per column with `.parser(...)`, `.format(...)` or `.example(...)`, and add
cross-column rules with `BulkImporter.Builder#rowValidator(...)`.

## Wiring it to a toolbar

```java
BulkIoActions.builder(toolbar, PRODUCTS)
        .importer(() -> BulkImporter.builder(datastore, PRODUCTS).batchSize(500)
                .transaction(springTransaction()) // see "Who owns the transaction"
                .build())
        .exporter(() -> BulkExporter.builder(PRODUCTS,
                RowSource.query(datastore, PRODUCTS, currentFilter(), BY_CODE)).build())
        .onImported(result -> listing.refresh())
        .install();
```

Both suppliers are invoked once per operation, so they can capture the listing's current filter and
sort, or a request-scoped datastore.

## All-or-nothing guarantee

The entire import runs inside a single `Datastore` transaction:

1. Rows are parsed and written in batches of `batchSize` (default 500).
2. The first problem — a malformed cell, a missing required value, a missing required column, a
   `rowValidator` rejection, or a datastore constraint violation — stops the import immediately.
3. The transaction is marked rollback-only and nothing is persisted, including batches that had
   already been written successfully.
4. The failure is reported to the user as row number, column, the value found, the problem, how to
   fix it, and a valid example.

Because batched inserts are rejected per batch rather than per row, a datastore-level rejection
triggers a second **diagnostic pass** with `batchSize = 1` in its own transaction that is always
rolled back. Its only purpose is to name the exact offending row. If it cannot (for example because
the failure depends on the batch as a whole), the reported range falls back to the batch boundaries.

### Who owns the transaction

By default the importer asks the `Datastore` to begin the transaction, which is correct for
standalone use. In a container such as Spring the `EntityManager` is shared and the container owns
its transactions, so that fails with *"Not allowed to create transaction on shared EntityManager"*.
Supply the boundary instead — this is the only Spring-specific line in the whole wiring:

```java
BulkImporter.builder(datastore, PRODUCTS)
        .transaction(new BulkTransaction() {
            public <T> T execute(Function<Handle, T> work) {
                return new TransactionTemplate(transactionManager)
                        .execute(status -> work.apply(status::setRollbackOnly));
            }
        })
        .build();
```

`BulkTransaction` deliberately knows nothing about Spring, so the module stays free of any
dependency on a particular transaction manager while still rolling back correctly inside one.

## Progress reporting

Both operations run on a real HTTP request thread — the upload request for import, the download
request for export — so the Spring transaction manager, the security context and request scope are
all intact. Progress reaches the browser via `UI.access(...)` combined with **UI polling enabled at
500 ms for the duration of the operation and restored afterwards**, so:

> Server push is **not** required. If your application already enables `@Push`, the polling simply
> has nothing to do and progress still works.

Phases reported through `BulkProgressListener`: `PREPARING`, `READING`, `WRITING`, `COMMITTING`,
`ROLLING_BACK`, `PINPOINTING`, `DONE`, `FAILED`.

## Formats

| Format | Reading | Writing |
| --- | --- | --- |
| CSV | Streaming. UTF-8 BOM written on output and transparently skipped on input, so Excel round-trips cleanly. `#` lines are treated as comments. | Streaming |
| XLSX | **In memory** (`WorkbookFactory`) — a very large upload is bounded by heap, not by batch size | Streaming (`SXSSFWorkbook`, 200-row window, temp files compressed) |

Guidance must be written before the header: in CSV it becomes leading `#` comment lines, in XLSX a
separate *How to fill this in* sheet. Readers skip both, so a filled-in template can be uploaded
without editing anything out.

Row numbers reported to the user are 1-based and include the header, matching what the user sees in
their spreadsheet editor. For CSV, a record containing a quoted multi-line value can shift the
reported number.

## Round-tripping

`ValueFormatters` mirrors `ValueParsers` exactly (ISO-8601 temporals, no thousands separators,
`Enum.name()`), so an exported file is a valid import file. This is covered by
`BulkExporterTest.exportedRowsCanBeImportedBackUnchanged` for both formats.

## Tests

```
mvn -pl iyen-io test
```

Covers value parsing per type, header resolution, CSV/XLSX round-trips, template validity, batch
sizing, progress phases, and the all-or-nothing behaviour against a recording datastore that can
distinguish "handed to the datastore" from "actually committed".

### End-to-end walkthrough

`BulkImportExportE2ETest` in the `demo` module drives a real browser through the whole journey:
format discovery, a failed import with its rollback proof, a successful batched import, and an
export that can be imported straight back. It needs the demo application running on port 8080:

```
mvn -pl demo spring-boot:run "-Dspring-boot.run.arguments=--spring.ai.model.chat=none --spring.ai.model.embedding=none"
```

Then, to watch it happen with on-page narration:

```
mvn -pl demo test -De2e=true -Dtest=BulkImportExportE2ETest -De2e.headless=false -De2e.slowmo=600 -De2e.beat=1200
```

Drop the last three flags for a headless CI run. The tests are skipped unless `-De2e=true` is set.

