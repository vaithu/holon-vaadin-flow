# UI patterns: from intent to API

Read this first when asked to build a screen. Find the row that matches what the user wants, then open the pattern file.
Every pattern is backed by a working screen in the demo and a Playwright test, so the code in these files is not
theoretical. **Status** says what exists today; do not invent API marked "not yet".

## Whole screens

| The user wants to… | Use | Pattern | Working example |
|---|---|---|---|
| browse, search or filter many records | `EntityListBuilder` | [list.md](list.md) | `QuotationsListView` |
| open one record and see its facts | `EntityDetailBuilder` + `EntityDetailView` | [detail.md](detail.md) | `QuotationDetailView` |
| create (or edit) a record | `EntityFormBuilder` + `EntityFormView` | [form.md](form.md) | `QuotationsFormView` |
| a home/dashboard with KPIs | not yet (a `DashboardBuilder` is planned); compose `Highlight`, `HeroStrip`, `Responsive.statRow` | | |
| trends and breakdown charts | not yet (an `AnalyticsBuilder` is planned); the `chartjs` module has the charts | | |

## How the screen builders are structured

The three screen builders follow the Holon configurator pattern, like every other builder in `core`:

| Layer | List | Detail | Form |
|---|---|---|---|
| declarations (`XConfigurator<T, C>`) | `EntityListConfigurator` | `EntityDetailConfigurator` | `EntityFormConfigurator` |
| public builder (adds `build()`) | `EntityListBuilder` | `EntityDetailBuilder` | `EntityFormBuilder` |
| state and setters (internal) | `AbstractEntityListConfigurator` | `AbstractEntityDetailConfigurator` | `AbstractEntityFormConfigurator` |
| rendering (internal) | `DefaultEntityListBuilder` | `DefaultEntityDetailBuilder` | `DefaultEntityFormBuilder` |

Write screens against the builder interfaces and create them through `Components`. The list and detail builders are
component builders: `build()` returns the one `Div` they configure, so calling it again returns the same instance. The
form builder produces a model, not a component: every `build()` returns a new `EntityFormBuilder.Form`, so a page can
reset or reopen the same declaration.

## Parts inside a screen

| The user wants to show… | Use | Where |
|---|---|---|
| a status (Sent, Accepted, Overdue) | one `Map<String, AccentColor>` per entity; `StatusBadge` in the detail header, `MasterRow`/`PhoneRow` tone, grid pill | list.md, detail.md |
| an amount, date or "2h ago" | `UIUtils.formatMoney`, `formatMoneyWhole`, `formatMoneyCompact`, `formatDate`, `formatDateShort`, `ago` | |
| a person or company with initials | `PhoneRow(initials, …)`, `UIUtils.initials`; `Components.avatar(name)` elsewhere | list.md |
| label/value facts | `.detailPanel(title, item -> Components.keyValueList().asFields().addItem(label, value))` | detail.md |
| a block of your own content in a detail | `.detailPanel(title, item -> component)` or `.detailBody(item -> component)` | detail.md |
| another view of the record (line items, history) | `.detailTab(label, item -> component)`; use `Components.keyValueList()` for rows | detail.md |
| document lines whose columns, taxes and discounts depend on country, document type or customer | `LineEditor` (`s.lines(...)` in a form, `.readOnly()` in a detail) | [lines.md](lines.md) |
| hours per project and day for one week (timesheet) | `WeekGridEditor` (`s.weekGrid(...)` in a form, `.readOnly()` in a detail) | [week-grid.md](week-grid.md) |
| totals (subtotal, tax, total) | `TotalsCard` inside a `.detailPanel(...)`, or `KeyValueList` inside `.detailPanel(...)` for plain rows | detail.md |
| a service-backed tabular report with section rows and final totals | `Components.listing(...).rowVariants(...).summaryFooter(...)`; see below | `BalanceSheetReportView` |
| a value against a threshold, budget or target, with optional alerts/actions | `Components.thresholdListing()` with `ALERT` or `BREAKDOWN` presentation | list.md; `ThresholdBreakdownListingDemoView` |
| your own block (chart, bar, banner) between or around list parts | `.layout(l -> l.title().add(() -> block).rows())` on the list builder | list.md |
| your own block (chart, bar, banner) between or around detail sections | `.detailLayout(l -> l.hero().panel("Customer").add(o -> block).panels())` on the detail builder | detail.md |
| a headline row of figures | `.stats(desktopTiles)` on the list, or `.stats(desktopTiles, phoneSummary)` for responsive presentation; `.heroStrip(item -> Components.heroStrip()...build())` on the detail | list.md, detail.md |
| a quick action on a detail | `.tile(icon, label, handler)` on phone; `.entityAction(...)` on desktop | detail.md |
| an actions menu (⋯) on each row of the desktop table | `.rowAction(icon, label, [visibleFor,] handler)` and `.destructiveRowAction(...)` on the list; a phone reaches the same actions from the detail | list.md |
| checkboxes on the desktop table, with actions in the toolbar once rows are ticked | `.bulkAction(icon, label, [appliesTo,] rows -> ...)` and `.destructiveBulkAction(...)` on the list; the handler gets the ticked rows | list.md |
| an overflow menu (⋯) in the detail header | `.entityAction(ActionType.MENU, label, icon, [visibleFor,] handler)` or `.entityAction(ActionType.DESTRUCTIVE_MENU, ...)`; the phone top bar's "more" menu carries the same entries | detail.md |
| Accept / Reject (a decision) on a detail | `.entityAction(ActionType.DECISION, label, icon, tone, handler)` on the detail builder; an in-flow action row on phone | detail.md |
| filter chips with counts | `.filter(label, QueryFilter)` on the list | list.md |
| a floating create button | `.create(label, FormView.class)` on the list (a "+" on iOS, a FAB on Android); `.onCreate(label, handler)` for other actions | list.md |
| an empty state | `Components.empty()` | |
| export a list's data (format, date range, columns, filters, schedule) | `ExportDialog.builder()` with `ExportFormat` (+ `ExportWriter`), `ExportColumn`, `ExportOption`; sections are shown only when declared | `ExportDialog` Javadoc; `CustomersListView` (Export button via `.trailing(...)`) |
| step-by-step progress | `EntityFormBuilder.formStep(...)` for form sections; `Components.stepper()` for current process stage | form.md |
| a workflow map with arrows and exception branches | `Components.workflowDiagram().graph(nodes, links)` in a detail panel | detail.md |
| chronological event history | `Components.timelineStepper()` in a detail panel | detail.md |
| bottom navigation | `Components.bottomTabBar()` in the shell layout (`DemoMainLayout`), not per list; tabs exist only on phones and tablets | |
| the app navigation drawer | `Components.appSideNav(MENU)` with a `NavModel` declared once as a `static final` (data, not components): rendered in the browser, one server element per user however large the menu. Use `SideNavBuilder` only for items that need server-side components or listeners | |
| a menu in the shell or header (notifications, language, user) | `Components.lazyContextMenu(target, menu -> ...)`: the items exist only while the menu is open, so it costs no memory per user until used | |

## Interaction clarity

An interactive surface must advertise its action, support keyboard focus/activation and show
pressed, selected or disabled feedback as appropriate. Do not make informational surfaces look
clickable. Entity-list media cards implement this contract when `.detail(...)` or `.onOpen(...)`
is declared; a trailing chevron is decorative, not a separate button.

The next framework-wide review is ordered by interaction risk, not by demo:

| Priority | Shared components | Review and acceptance criteria |
|---|---|---|
| 1 | Key-value actions, detail tiles, row menus, icon buttons, FABs | Distinguish navigation from commands; meaningful accessible labels, visible focus, keyboard activation and comfortable touch targets. A clickable CSS class alone is not sufficient. |
| 2 | Chips, tabs, sorting, selection and bulk actions | Make current selection and disabled states unambiguous; expose selected state to assistive technology and make results/selection changes understandable. |
| 3 | Forms, uploads, sheets and dialogs | Preserve Option B fields and open steps; check errors, busy/save feedback, destructive confirmations, focus entry/return and dismissal. Keep scrolling headers/action footers. |
| 4 | Line/week editors, reports, charts, documents and summary blocks | Distinguish editable/read-only cells and actual drill-downs from inert data; check narrow-screen controls, overflow and empty/loading/error states. |

Each family needs behaviour checks and reviewed screenshots at 320, 375 and 390 on both platforms,
plus desktop regression coverage and brand-token checks. Extend existing shared components and
their tests; do not add per-view affordance styling or claim unreviewed families are approved.

Implemented interaction contracts: clickable key-value rows support Enter/Space and visible focus;
copy/edit controls remain discoverable on touch and reveal on keyboard focus on desktop. Chip count
badges are created only when declared. Detail tabs discard inactive content (including phone cover
artwork), and reconstruct the selected content from the entity. Sheets create their optional back,
resize and bottom-drag controls only when the corresponding feature is needed.
Dismiss controls and empty headers are unmounted rather than hidden; optional line-editor
notes are likewise created/rendered only when there is note text.
Builder-declared FAB-menu items and their scrim exist only while open; Escape and item selection
close the menu and return focus to its labelled trigger. `FabMenu.addItem(...)` and
`getItemButtons()` explicitly request concrete buttons for customization and retain those
buttons, but never mount them while closed. Prefer the builder or `addLazyItem(...)` when no
button customization is needed. Collapsing an extended FAB retains its accessible action name.
The open item stack is bounded to the viewport and shifted away from clipped screen edges;
bottom-docked FABs clear the phone's bottom tab navigation when it exists.
Action-bar status and progress payloads are created on first use and discarded when cleared;
errors are announced as alerts and progress exposes its numeric value.
Highlight optional slots are discarded when cleared. A progress label does not create a
progress bar, and an icon-only card header does not create an empty action slot.
AlertDialog creates title, description, icon, body, secondary action and close controls only
when declared; clearing removable content discards its tree and obsolete ARIA references.
Its explicit button getters materialize and retain controls for customization without mounting
undeclared controls; declare the secondary action or enable the close button to mount them.
The Cancel action keeps an explicit accessible name synchronized with its localized label,
including while its preset tooltip is open.
`component-family-interactions.spec.ts` covers these behaviours; existing screen snapshots guard
desktop and phone presentation.

## Brand presets

The Appearance menu and Themes dialog provide Light, Dark, Auto (live system preference),
and Mixed (dark navigation, light content and dialogs). The selection persists independently
of the brand preset. SideNav prefix icons follow Aura's accent for their local color scheme.

The demo's Appearance menu discovers `brand-aura-*.css` from the classpath. Selecting a preset loads the
complete stylesheet: root tokens (including the framework's `--surface-*`, `--text-*` and `--brand-*`
palette) and component-scoped rules. Apply persists the stylesheet name; Revert and Escape restore the
previous preset. Random themes use Aura inputs over the shared common baseline instead.

Keep brand values in the brand file, not in Java or per-entity CSS. `brand-aura-tailadmin.css` demonstrates
the shared `--sidebar-*`, `--shell-search-*`, `--grid-header-*`, `--grid-body-*`, `--grid-search-*` and
`--entity-list-*` hooks for shell geometry, navigation states, table density and controls.
Light/Dark remains a separate user choice; presets must not pin the content's color scheme.

Form inputs share readable 1px boundaries in `brand-aura-common.css`: neutral at rest,
stronger on hover, scheme-adjusted brand colour on focus, and error colour when invalid.
These rules exclude app-bar and sidebar searches and preserve readonly/disabled behaviour.
Surface aliases must not reference a Vaadin background token that refers back to them.
`demo/e2e/brand-input-readability.spec.ts` checks all 11 presets in light and dark modes,
including a minimum 3:1 boundary-to-field contrast in each interactive state.

`brand-aura-velora.css` is the teal, soft-surface preset inspired by the hospital reference. It keeps existing
layouts and uses Aura inputs plus the shell palette bridge. Its explicitly scoped desktop extension adds
the misted canvas and dark-teal app bar; switching presets removes those effects. Select **Velora** in
**Appearance > Themes** to preview it, then Apply or Revert.

`brand-aura-payvora.css` is the grey-canvas, lime-green, black-control preset (Inter, pill buttons). Popups
take their round look from the optional `--dialog-*` tokens read by `h-dialog.css`.
Shape follows the component's role: 24px outer cards, smaller input and header-band corners,
and pill buttons, badges and switches. Tables inside panels, list cards and line-item editors
have no second border or rounded frame; standalone grids retain their outer frame. Table
body rows stay flat with hairline separators. These rules are scoped to Payvora.
Form step headers are unframed inside their outer cards; outline buttons use a border
without a duplicate shadow ring. Inputs retain visible borders and pending steps stay fully opaque.
Every theme uses the shared edge-to-edge shell with square page headers (scrolling on phones);
brand-specific rounded corners belong to cards and popups, not the outer content scroller.
Selected inputs use a single inset accent border; invalid inputs retain their
error border without an additional focus halo.
Form header actions are passed directly to `MaterialHeader`, which provides one
mobile ellipsis menu. Do not wrap them in another overflow menu.

## Not yet available (do not fake these)

Hiding a block on one screen size is not an option: every block renders everywhere.

Day grouping and dedicated dashboard/analytics screen builders are not yet available.
Image-led records use the shared [media-row declaration](list.md#image-led-records); image-first details and
final record actions use the [cover/footer slots](detail.md). `Highlight` supports delta text and sparklines.

## Jewellery mobile case study

Open **Jewellery shop** in the demo menu, or visit `/jewellery-inventory` and `/jewellery-collection`.
`JewelleryInventoryView`, `JewelleryCollectionView` and `JewelleryItemView` use the ordinary list/detail builders,
cards, highlights, hero strips, tabs, ChartJs and bottom sheets. The six records are bounded, read-only fixtures;
product images are original local SVG illustrations. Prices, metal rates and hallmark records are explicitly
illustrative, not live valuations or genuine certificates. There are no stock mutations or database dependencies.

The inventory uses `.mediaRows(..., COVER)` while desktop keeps the sortable table. The collection uses the same
content declaration with `THUMBNAIL` and a cohesive `.heroStrip().summary()` stock card. Details declare `.coverMedia(...)` and `.detailFooter(...)`,
including valuation and certificate tabs with bottom-sheet actions. Card assembly, mobile hierarchy and geometry
live in the framework; there is no jewellery-specific CSS.

Compared with `docs/mockups/mobile`, the existing components provide the screen content but not pixel parity:

| Reference feature | Result using existing APIs |
|---|---|
| Product imagery, prices, status, search and categories | Shared media-row declaration; the framework composes the Card. |
| Portfolio summary, thumbnail rows, valuation and documents | A dominant collection total with supporting metrics, an illustrative breakdown chart and compact document entries. |
| Unframed, single-scroll card feed | Controls and records share a bounded lazy VirtualList; only the bottom navigation stays fixed. |
| Image-first detail cover above the title and tabs | Shared cover slot in Overview; content tabs use a compact record header with back/menu navigation. |
| Compact phone sort/results controls | `.sortOption(...)`, `.resultLabel(...)` and `.caption()`; desktop retains column sorting. |
| Raised central navigation action and fixed purchase CTA | An in-flow valuation footer is demonstrated; phone action footers intentionally scroll. No fake purchase operation or central assistant destination. |
| Contextual assistant, onboarding and live valuation editing | Not part of this bounded showcase. |

Brand colours remain controlled by the active preset, rather than copied from the reference images.
`demo/e2e/jewellery-screens.spec.ts` exercises search (submit with Enter), empty-result recovery, categories,
record navigation, tabs and sheets, with screenshots at 320, 375 and 390 CSS pixels for iOS/Android user agents
in Chromium, plus a desktop table/detail check. These are emulated layouts, not tests on physical devices.
Run `npx playwright test jewellery-screens` from `demo` against the daemon-owned running app.
`media-presentation-themes.spec.ts` adds shared inventory, collection, cover-detail, chart and sheet captures
for all 11 presets in light/dark on both emulated platforms. These baselines detect regressions; they do not
establish that a person cannot distinguish the rendered views from the reference artwork.

ChartJs uses the active brand palette when dataset colours are omitted, including chart labels and grid lines.
`--chart-series-1` through `--chart-series-10` override individual series. Explicit dataset/options colours
remain authoritative. Preset and colour-scheme changes update mounted charts; unthemed standalone charts retain
the original default palette.

## Save notifications

Build save feedback with `Components.notification()`. Use `.success().duration(3000)` for
success messages and `.error().autoClose(false)` or `.warning().autoClose(false)` for
messages that should remain until dismissed; these persistent notifications include a close
control. Add `.topEnd()` to position them and `.closeButton(true)` when an auto-closing
notification should also be dismissible. Preview these patterns in the Notification demo.
Entity-form saver rejections and line/week validation errors use the same builder API.

`AvatarPicker` accepts images up to 5 MiB by default; `setMaxFileSize(...)` configures the limit.
Client rejections and transfer failures create a persistent inline alert without replacing the
current image. A successful upload creates an inline status; resetting to initials discards
that feedback. Empty subtitles and removed reset controls have no hidden component.

## Informational charts and drill-down

ChartJs charts are informational images, not implicit click targets. Declare a useful data
summary with `.ariaLabel(...)`, including important values rather than only "chart".
Offer a separately labelled button or link for an actual drill-down, as the Jewellery valuation
tab does; do not add a chevron, pointer cursor or keyboard command to inert chart data.
Report rows likewise remain data unless the application declares a real action. The balance
sheet's disabled Export accurately advertises that the sample does not implement export.

## Sections and totals in a report listing

Bean and PropertyBox listing builders (including embedded listing nodes) accept:

```java
Components.listing(ReportLine.class)
    .columns("label", "amount")
    .rowVariants(line -> line.isSection()
        ? ListingBundle.RowVariant.SECTION : ListingBundle.RowVariant.STANDARD)
    .rowAccent(ListingBundle.RowVariant.SECTION, Highlight.AccentColor.INFO)
    .rowAccent(ListingBundle.RowVariant.SUBTOTAL, Highlight.AccentColor.WARNING)
    .rowAccent(ListingBundle.RowVariant.TOTAL, Highlight.AccentColor.SUCCESS)
    .summaryFooterAccent(Highlight.AccentColor.SUCCESS)
    .summaryFooter(() -> service.reportSummary()) // Map<String, String>, keyed by Grid column key
    .fetch((query, text, sort) -> service.fetchBody(query.getOffset(), query.getLimit(), text, sort))
    .build();
```

`STANDARD`, `SECTION`, `SUBTOTAL` and `TOTAL` style body rows without merging cells.
`rowAccent` colors section, subtotal or intermediate-total text; `summaryFooterAccent`
colors final-footer text. Use `SUCCESS`, `WARNING`, `ERROR` or `INFO` from
`Highlight.AccentColor`, or `null` to restore neutral. Backgrounds and row emphasis
remain semantic and brand-driven; ordinary rows are unchanged. Accented row text uses the
brand's text shades, blended toward body text for contrast on tinted report surfaces,
rather than the decorative accent fills.
Keep intermediate totals in the ordered body, but exclude any final summary row from
the body's service query to avoid duplication. For PropertyBox columns, use the property's
full path name (or its explicit Grid key) as the map key.

The summary supplier reads report-wide totals independently of paging, sorting and search;
it must query an aggregate or bounded summary record, never total the loaded page.
It runs at build time, on the toolbar's Refresh action, through `refreshOn(...)`, and on
explicit `bundle.refreshSummaryFooter()`. A direct data-provider refresh alone does not
re-read the summary. Missing map keys clear the corresponding cells; null maps/values
and unknown keys fail explicitly. Reconfiguration reuses the same footer row.
`bundle.footer()` remains the pagination bar container, not the Grid summary.
