# Line items (quotation, invoice, order lines)

Use `LineEditor` (package `com.iyensoft.vaadin.flow.lines`) for the lines of any document. It is one component for
every document type and country: **the columns, taxes and discounts are data, not code.** A new column, a new tax or a
customer discount is a new row in your configuration, read once into the editor.

Working example: `DocumentLineService.editor()` in the demo, used by `SalesInvoicesNewView`, `QuotationsFormView` (entry)
and `SalesInvoiceDetailView`, `QuotationDetailView` (read-only). The configuration is in
`demo/src/main/resources/line-config-data.sql`.

## The parts

| Part | What it is | Where it comes from |
|---|---|---|
| `LineContext` | what the document is: `COUNTRY`, `DOCUMENT_TYPE`, `PLACE_OF_SUPPLY`, `CUSTOMER`, `DATE`, `CURRENCY`, or your own keys | the form's entered values |
| `LineField` | one column: key, label, `INPUT` or `COMPUTED`, `Type` (`TEXT`, `LOOKUP`, `INTEGER`, `DECIMAL`, `MONEY`, `PERCENT`, `DATE`, `BOOLEAN`), width, detail, required, condition | a table (`line_field`) |
| `LineCondition` | when a field or tax applies, e.g. `country=IN; placeOfSupply=INTRA`; the most specific match wins | the `conditions` column |
| `LineSchemaProvider` | resolves the fields of a context into a `LineSchema` (the columns and the Holon property set of the lines) | `LineSchemaProvider.of(fields, taxes)` |
| `TaxEngine` / `RuleTaxEngine` | the tax components of a context and their share of the line's tax rate (CGST + SGST, IGST, VAT…) | a table (`tax_rule`) |
| `DiscountPolicy` / `AgreementDiscountPolicy` | the customer's agreed discount: per line (for an item, an item group or all items) or on the whole document | a table (`discount_agreement`) |
| `PricingProcedure` | gross, line discount, document discount spread over the lines, taxable value, taxes, total | built in |

Standard keys are in `LineKeys` (`item`, `quantity`, `rate`, `discountPct`, `taxRate`, `net`, `taxable`, `tax`, `total`).
Any other key is your own column (HSN code, unit, PO reference…); its values travel with the line.

## Entering lines in a form

Declare an items step; the context is read from the values entered in the earlier steps, so changing the country or
customer swaps the columns and the agreed discounts while keeping the entered lines:

```java
.formStep("Items", "The columns, taxes and discounts follow the country and the customer",
        s -> s.lines(lines::editor,                                     // a LineEditorBuilder
                i -> DocumentLineService.context(DocumentLine.INVOICE, i.getCountry(),
                        i.getPlaceOfSupply(), i.getCustomerName(), i.getIssueDate()),
                (i, editor) -> {                                        // before save
                    i.setLines(lines.toLines(editor));
                    i.setTotal(editor.getResult().total());
                }))
```

The builder that `lines::editor` returns:

```java
LineEditor.builder(LineSchemaProvider.of(fields, taxes), taxes)
        .title("Line items")
        .discountPolicy(agreements)
        .lookup(LineKeys.ITEM, ctx -> itemNames(ctx))                  // the item list of the context
        .onChange(LineKeys.ITEM, (schema, line) -> fillFromCatalog(schema, line)) // rate, tax rate, HSN…
        .itemPicker("Pick items", ctx -> catalog(ctx), Item::name, Item::priceText, Item::name)
        .bulkAdd()                                                      // a row count in front of "Add item" ("Add 3 items")
        .bulkDelete()                                                   // select lines, delete them together
        .requireLines();                                                // a document needs a line
```

## Showing the lines of a stored document

In the detail, use the same builder with `.readOnly()`: every field is a formatted value, the add, picker and delete
controls are gone, and the totals are computed and shown as when the document was entered.

```java
.detailTab("Line items", i -> lines.viewer(context(i), service.lines(i.getNumber())))
```

`viewer` builds `editor().readOnly().context(context).build()` and converts the stored lines with
`schema.setText(line, key, text)`, which turns a stored text into the type of the line property.

## Who may see or change a column

A field lists the permissions that may see it and those that may change it; empty means everyone. In the config table
these are the `visible_to` and `editable_by` columns (comma separated), in code `field.visibleTo(..)` and
`field.editableBy(..)`. The view says which permissions the user holds:

```java
LineEditor.builder(schemas, taxes).permissions(authContext::isPermitted)...
```

- A column the user may not see is not sent to the browser, and neither are the totals rows that would show it: a
  hidden `discountPct` also removes "Line discounts", "Gross" (it would give the discount away by subtraction) and the
  "−discount" note under the line amount. A hidden `documentDiscount` or `tax_X` removes its row.
- A column the user may see but not change shows its value without an input, so there is nothing to change in the
  browser.
- Hidden values are still priced: an agreed discount the user can't see is still applied.
- Hiding one column does not hide what the others reveal (with Rate, Qty and Amount shown, the discount can be worked
  out). Hide the columns together in the configuration when that matters.

## What runs in the browser

The read-only grid cells and the delete (✕) button are Lit templates (`LineItemEditor.Column.lit(renderer)`, built with
`Components.litRenderer()`): the server sends the row values, not one component per cell. "Show Details" and the totals'
"per line" breakdown open and close in the browser without a server request, and an edit updates the totals in place, so
an open breakdown stays open. `TotalsRow.isExpanded()` is the last state the server knows; use `addExpandListener` to
follow the user's clicks. Editable cells stay server components, because they validate and reprice on every change.

### Keyboard

| Key | Does | Server request |
|---|---|---|
| Enter / Shift+Enter | Same column, next / previous line | none |
| Enter (or click) that picks from an open dropdown | Selects and stays in the cell, like a spreadsheet; the next Enter goes down or adds a line. The focus survives the row re-render the pick causes | the pick's own; focus restore rides on its response |
| Enter on the last line, Tab on its last editable cell | Adds a line and focuses it | one |
| Ctrl/⌘+D | Duplicates the line below itself (needs `setRowCopier`; `LineEditor` sets it) | one |
| Alt+Shift+↑/↓ | Moves the line | one |

The row count and the allowed actions are attributes on the editor, so moving between cells never asks the server. Before
a structural key the focused field commits its value, so nothing typed is lost. A hint under the grid lists the keys; it
is hidden on touch devices and when read-only. There is no delete shortcut: every candidate key already means something
in a text field. `LineItemEditor.duplicateRow(row)` and `moveRow(row, delta)` do the same from code.

## Choices

| The user wants… | Use |
|---|---|
| a column for one country or document type | a `line_field` row with `conditions`, e.g. `country=IN` or `docType=INVOICE` |
| a column only on demand ("Show Details") | `detail = TRUE` on the field |
| the same key labelled per country | one row per country with the same `field_key` (`GST %`, `VAT %`, `Sales tax %`) |
| a split tax (CGST + SGST) | one `tax_rule` row per component with its `share` and condition |
| a customer's discount per line or per document | `discount_agreement` rows with `scope = LINE` or `DOCUMENT` |
| values filled in when an item is picked | `.onChange(LineKeys.ITEM, ...)` |
| a catalog dialog to pick many items | `.itemPicker(...)` |
| several lines at once / delete several | `.bulkAdd()` / `.bulkDelete()` |
| the totals in your own code | `editor.getResult()` (`gross`, `lineDiscount`, `documentDiscount`, `taxable`, `taxes`, `total`) or `.onResult(...)` |
| lines in a detail view | `.readOnly()` |

## Phone

The same component: lines become cards (item, quantity × rate, total), a tap opens an edit sheet, a long press starts
selecting for bulk delete. Read-only cards do not open the sheet. Do not build a phone tree for lines.

## Don't

Don't hand-pick columns per country in code, don't load the configuration per keystroke (read it once into the builder),
and don't store computed amounts you can't reproduce: keep the inputs (`item`, `quantity`, `rate`, `discountPct`,
`taxRate` and your own keys) so the read-only view can price them again.
