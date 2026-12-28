# TotalsRow

A single label/value row of a [`TotalsCard`](totals-card.md). Composition:
[`TotalsLabel`](totals-label.md) + [`TotalsValue`](totals-value.md).

## Class

- **Package:** `com.iyensoft.vaadin.flow.components`
- **Source:** `core/src/main/java/com/iyensoft/vaadin/flow/components/TotalsRow.java`
- **Signature:** `public class TotalsRow extends Div`

## Variant

The variant sets the row's layout and its default accent.

| Variant | CSS modifier | Default accent | Effect |
|---|---|---|---|
| `DEFAULT` | `totals-card__row--default` | neutral | Neutral row |
| `DISCOUNT` | `totals-card__row--discount` | `SUCCESS` | Deduction |
| `WARNING` | `totals-card__row--warning` | `WARNING` | Needs attention, bold value |
| `POSITIVE` | `totals-card__row--positive` | `SUCCESS` | Gain or credit (auto for a leading `+`) |
| `NEGATIVE` | `totals-card__row--negative` | `ERROR` | Loss (auto for a leading `-`/`−` or `(…)`), bold value |
| `MUTED` | `totals-card__row--muted` | neutral | Label and value muted |
| `TAX` | `totals-card__row--tax` | neutral | Value muted |
| `PAID` | `totals-card__row--paid` | `SUCCESS` | Whole row in the success colour |
| `DUE` | `totals-card__row--due` | `ERROR` | Dashed separator, bold value |
| `GRAND_TOTAL` | `totals-card__row--grand` | `INFO` | Bold, larger font, top border |

## Accent

`setAccent(Highlight.AccentColor)` colours the value with the same vocabulary as `Highlight`: `SUCCESS`, `WARNING`,
`ERROR`, `INFO`, or `null` for neutral. It overrides the variant's accent but keeps its layout; `clearAccent()` goes
back to it. The colours are brand tokens (`--ok-dark`, `--warn-dark`, `--err-dark`, `--brand-500`), so dark mode
follows the brand. Reuse the entity's status-to-colour map:

```java
new TotalsRow("Balance", money(balance), TotalsRow.Variant.DUE).setAccent(STATUS_COLORS.get(invoice.getStatus()));
```

## Key APIs

- `TotalsRow(String label, String value)`
- `TotalsRow(String label, String value, Variant variant)`
- `TotalsRow(Localizable label, Localizable value, Variant variant)`
- `Variant getVariant()` / `void setVariant(Variant variant)`
- `TotalsRow setAccent(Highlight.AccentColor accent)` / `Highlight.AccentColor getAccent()` / `void clearAccent()`
- `TotalsLabel getLabel()` / `void setLabel(...)`
- `TotalsValue getValue()` / `void setValue(...)`
- `void setValueMuted(boolean muted)`

## Usage

```java
TotalsRow row = new TotalsRow("Open AR (4 invoices)", "€14,810", TotalsRow.Variant.WARNING);
row.setValueMuted(false);
```

