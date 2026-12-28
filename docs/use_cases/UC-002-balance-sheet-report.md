# UC-002 - View balance sheet report

**Primary actor:** Senior Accountant.

**Goal:** Review the balance sheet and compare the current period with the prior period.

**Preconditions:** The demo report data is available. The consuming application is responsible
for authorizing access to financial data.

## Main success scenario

1. The accountant opens the Balance Sheet report.
2. The report displays assets, liabilities, equity, and key ratios for June and May 2026.
3. The accountant searches the account or ratio listings to locate a row.
4. The accountant reviews the displayed values and the warning about unreconciled sample figures.

## Alternative flows

- At step 3, no rows match the search. The report shows the listing's empty result state. Use case continues at step 2.

## Postconditions

The report remains unchanged. No accounting records or period status are modified.

## Business rules

- BR-006: Section, subtotal, and intermediate total entries use semantic Grid row styling.
  Final assets and combined liabilities/equity totals are service-supplied Grid footers,
  excluded from the lazy body query. No body cells span multiple columns.
  Section text uses `AccentColor.INFO`, subtotals `WARNING`, and intermediate/final
  totals `SUCCESS` as presentation examples, not an accounting validation result.
- BR-007: Sample values are preserved as supplied and are labelled as unreconciled rather than represented as validated financial data.
- BR-008: Export and period locking are not active in this read-only demo.
- BR-009: Footer totals describe the whole statement even when search filters the body.
  Refresh re-reads both the service summary and the rows; totals never sum the fetched page.

## Desktop / mobile grouping

| HTML files | Feature | Holon view class | Component |
|---|---|---|---|
| `reports-finance-balance-sheet.html` (desktop reference; no mobile companion) | `balance-sheet` | `BalanceSheetReportView` | `ComponentView` with service-backed `ListingBundle` grids |

## Visual region inventory

| # | HTML region | Component mapping | Fidelity |
|---|---|---|---|
| 1 | Shared app bar and side navigation | `DemoMainLayout` | Full; shared shell |
| 2 | Report heading and as-of period | `ComponentView` heading and report labels | Full |
| 3 | Export and Lock period controls | `Components.button()` | Partial; shown disabled because their behaviors are outside this read-only demo |
| 4 | Reconciliation callout | `Components.alert(Alert.Variant.WARNING)` | Full; identifies the inconsistent sample data |
| 5 | Four KPI cards | `Components.highlight()` in `Responsive.statRow()` | Full |
| 6 | Assets = liabilities + equity summary | `Components.heroStrip()` | Full; values make the discrepancy explicit |
| 7 | Assets and liabilities/equity tables | `Components.listing()` with `rowVariants` and `summaryFooter` in `Components.panel()` | Styled sections, subtotals and intermediate totals; final totals in fixed Grid footers. Body cells are not merged; narrow tables scroll horizontally |
| 8 | Key ratios table | `Components.listing()` in `Components.panel()` | Full |

The period controls in the source are represented as the selected June 2026 / May 2026
comparison only. Presentation comes from reusable ListingBundle styles, with no view-specific
CSS or phone-only component tree.
