# Pattern: list

**Use when** the user wants to browse, search or filter many records. **Builder:** `EntityListBuilder`.
**Working example:** `demo/.../ui/views/QuotationsListView.java`. **Test:** `demo/e2e/quotations-screens.spec.ts`.

You declare the data source and what each record looks like. The builder produces the desktop table (columns, pager,
stats strip, chips, search) and the phone list (title, search, chips, lazy rows, create button) from the same
declaration. Never write a second phone tree.

## Data source (always lazy)

```java
@Service
@Transactional(readOnly = true)
public class QuotationService {
    private final BeanDatastoreHelper<Quotation> quotations;
    public QuotationService(Datastore datastore) { this.quotations = BeanDatastoreHelper.of(datastore, Quotation.class); }

    public Stream<Quotation> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort) {
        return quotations.findStableSlice(limit, offset, withSearch(text, filter), sort).toList().stream();
    }
    public Integer positionOf(Quotation item, String text, QueryFilter filter, QuerySort sort) {
        long index = quotations.positionOf(item, withSearch(text, filter), sort);
        return index < 0 ? null : (int) Math.min(index, Integer.MAX_VALUE);
    }
    public long count(QueryFilter filter) { return filter == null ? quotations.count() : quotations.count(filter); }
}
```
The entity carries the mapping (`@Entity`, `@Identifier`). The view declares
`Components.entityList(Quotation.class).rows(service::fetch).count(service::count).positionOf(service::positionOf)`.
`findStableSlice` pages with `restrict(limit, offset)` and adds the id as a tie-break, so `fetch` honours `offset` and
`limit` and `positionOf` agrees with it. Never load all rows.
### Threshold and alert rows

Use `Components.thresholdListing()` for inventory, budgets or other threshold comparisons.
One builder supports `Presentation.ALERT` (identity, meter, metric, impact and actions) and
`Presentation.BREAKDOWN` (identity, value, meter and status). Core owns the `ListingBundle`, Lit templates,
column sizing, responsive layout, optional panel title, empty states and summary wiring. No renderer or CSS is
needed in the application.

```java
var alerts = Components.thresholdListing()
        .title("Alerts")
        .search("Search...")
        .fetch((query, text, sort) ->
                service.fetchRows(query.getOffset(), query.getLimit(), text))
        .onAction((row, action) -> handle(row, action))
        .build();

var budgets = Components.thresholdListing()
        .presentation(ThresholdAlertListing.Presentation.BREAKDOWN)
        .headers("Department", "Spend", "Level / threshold", "Status")
        .summary(Highlight.AccentColor.SUCCESS,
                () -> service.budgetSummary()) // ThresholdAlertListing.Summary(label, value, status)
        .fetch((query, text, sort) ->
                service.fetchBudgetRows(query.getOffset(), query.getLimit(), text))
        .build();
```

`Row.breakdown(mark, title, detail, value, threshold, scaleMaximum, formattedValue, valueCaption,
formattedThreshold, status, accent)` calculates clamped bar/marker percentages on a common scale.
Values must be finite and non-negative, and the scale must be positive. Use semantic `Highlight.AccentColor`
values (`SUCCESS`, `WARNING`, `ERROR`, `INFO`, or null for neutral). The full `Row` constructor also supports
independently scaled percentages for richer alerts.

Applications retain database entities, bounded queries, business labels, formatting (use `UIUtils`), status
decisions and action behavior. Summaries are supplied independently of the visible page/search, never calculated
by core from fetched rows. A summary is supported in breakdown mode and refreshes with the bundle's Refresh
action or `component.listing().refreshSummaryFooter()`. The demo's fixed breakdown data and totals are fixtures;
the alerts use a real Datastore-backed service.

`listing()` exposes the managed bundle for advanced configuration. Existing callers can still use
`Components.thresholdAlertListing(bundle, columnKey, handler)` to decorate a bundle they already own.
Styles ship in `iyen-core`; all phone-specific overrides remain in `core`'s `native-look.css`.

## Declaration

```java
Components.entityList(Quotation.class, service)
    .title("Quotations")                                                       // navigation label for detail/create back links
    .header(total -> Components.materialHeader()
            .breadcrumb(new BreadcrumbsItem("CRM", IndexView.class), new BreadcrumbsItem("Quotations"))
            .headline("Quotations", new Span(total + " total"))
            .subtitle(new Span(summary(service)))
            // add direct Components here with .leading(...), .details(...), .tags(...) or .trailing(...)
            .build())                                                           // a fresh MaterialHeader for each render
    .filter("All", null)                                                      // chips with live counts
    .filter("Sent", QuotationService.STATUS.eq(Quotation.STATUS_SENT))
    .stats(() -> Responsive.statRow(tile(…), tile(…)).build())                // desktop KPI strip
    .columns("number", "customerName", "status", "issueDate", "total")        // desktop table
    .columnStyler(QuotationsListView::styleColumns)                           // pills, alignment, widths
    .phoneRow(q -> new PhoneRow(UIUtils.initials(q.getCustomerName()),        // phone row
            q.getCustomerName(), q.getNumber() + " · " + q.validity(),
            UIUtils.formatMoneyWhole(q.getTotal(), q.getCurrency()), amountTone(q)))
    .idOf(Quotation::getId)
    .route(QuotationsListView.class)                                          // detail and form return here, labelled with the title
    .detail(QuotationDetailView.class)                                        // a tap opens it, passing the id as the :id route parameter (or ?id= if the route has none)
    .create("New quotation", QuotationsFormView.class);
```
The route view extends `EntityListView<T>`, keeps its services as fields and declares the screen by overriding `define()`. `.title(...)` is
navigation metadata, not visible header content; declare the visible header with `.header(...)`. Its function receives
the unfiltered row count and must return a fresh `MaterialHeader` for each render. Use `MaterialHeader` slots for
breadcrumbs, subtitle, media, tags and direct components; the framework appends its responsive search and create
controls. Use `onOpen` and `onCreate` only when a tap or the create button does something other than navigate. Keep
`define()` as the override; the detail view reuses it for its master pane with `new XListView(service).define()`.

## Image-led records

Use `.mediaRows(item -> new MediaRow(...), MediaPresentation.COVER)` for a product/asset feed, or
`MediaPresentation.THUMBNAIL` for compact image-led rows. `MediaRow` declares an image URL, title, optional
subtitle/status, semantic status tone and an immutable list of `MediaMetric(label, formattedValue)` facts.
The framework owns the existing Card's image, badge, spacing and metrics. Cover cards show labelled facts in a footer;
thumbnail rows place their values beneath the title and metadata, retaining metric labels for assistive technology.
Use self-describing formatted values (including currency and units) for thumbnail metrics. Desktop retains its sortable
columns; the phone uses a bounded `VirtualList` with the same managed listing query pipeline.
No `allRowsVisible` or per-entity CSS is needed.
The latest `.phoneComponent(...)` or `.mediaRows(...)` declaration wins.
`phoneRow(...)` and `mediaRows(...)` records are drawn on the client (Lit), so no server component, element or
listener exists per row; prefer them for scale. `phoneComponent(...)` stays server-side and is the escape hatch for
rows that need real components.
When `.detail(...)` or `.onOpen(...)` is declared, media cards show a trailing chevron on both phone
platforms. The whole row is keyboard-focusable with link semantics, Enter/Space activation, a visible
focus outline and pressed/hover feedback. Cards without an open action have no chevron or link
semantics; informational summaries remain non-interactive.

```java
.mediaRows(item -> new MediaRow(item.getImage(), item.getName(), item.getReference(),
        item.getStatus(), STATUS_TONES.get(item.getStatus()),
        List.of(new MediaMetric("Price", UIUtils.formatMoney(item.getPrice(), "EUR")))),
        MediaPresentation.COVER)
.resultLabel("pieces")
.sortOption("Stock code", null)
.sortOption("Price: low to high", PRICE.asc())
.layout(l -> l.title().search().filters().caption().rows())
```

`.caption()` places the result count and optional sort menu. The first sort choice is the phone default;
the selected `QuerySort` reaches the same `rows(offset, limit, text, filter, sort)` function used by the
desktop. Desktop column sorting is unaffected. `.resultLabel(...)` changes the noun after the count without
changing navigation metadata. Like `.count(filter)`, the caption counts the active chip filter,
not free-text search matches.

### Device-specific slots in a composed list

Register named components on the desktop and/or phone presentation, then place them in the shared layout sequence.
Each slot supplier is evaluated only for its device and each time that screen is rendered. The order of `.slot(...)`,
`.title()`, `.stats()` and `.rows()` in `layout(...)` is the rendered order:

```java
.on(DesktopListPresentation.<Quotation>builder()
        .slot("overview", () -> desktopOverview(service))
        .slot("after-stats", () -> desktopNotice(service))
        .build())
.on(PhoneListPresentation.<Quotation>builder()
        .slot("overview", () -> phoneOverview(service))
        .slot("after-stats", () -> phoneNotice(service))
        .build())
.layout(l -> l.slot("overview").title().stats().slot("after-stats").rows())
```

In this example, the overview comes before the title, while the notice comes after statistics and before the rows.
The same layout order applies on both devices, but each renders its own components. A slot not registered for the
active device is omitted. Register a component with `DesktopListPresentation.Builder.slot(...)` or
`PhoneListPresentation.Builder.slot(...)`; placing its name with `Layout.slot(...)` is required for it to appear.

Phone lists have one scrolling surface: title, summaries, search, filters and records scroll together,
while bottom tab navigation stays fixed. Controls and trailing custom blocks are virtual items surrounding
the lazily fetched records; neither the whole dataset nor an unbounded component collection is loaded.
The existing ListingBundle still owns search, advanced filters, options, sorting and empty states.
`Components.heroStrip().summary()` makes its first cell a dominant full-width total above supporting cells,
on both desktop and phone. Use it for a cohesive collection or portfolio summary rather than separate KPI cards.
Working examples: `JewelleryInventoryView` and `JewelleryCollectionView`.
When desktop needs separate KPI cards but phones need a compact summary, declare
`.stats(() -> Responsive.statRow(...).build(), () -> Components.heroStrip().summary()...build())`
and place it with `.layout(l -> l.title().stats()...)`. The builder evaluates only the supplier for
the active mode; the one-argument `.stats(...)` remains desktop-only. `CustomersListView` and `RfqListView` use the
one-argument form: desktop KPI cards, and on phone a one-line summary in the header subtitle instead of a card.

For people and companies, use `MediaRow.avatar(initials, title, subtitle, status, statusTone, metrics)`
with `THUMBNAIL`. It reuses the same compact Card and lazy query pipeline with a real Avatar instead of
a product image. `MediaMetric(label, value, tone)` optionally emphasises a semantic value, for example
an overdue balance with `AccentColor.ERROR`. Keep thumbnail values self-describing, such as
`"EUR 600 outstanding"` and `"3 orders"`. `CustomersListView` demonstrates this composition with
an all-account receivables summary, four everyday filters and phone sorting; specialist criteria remain
available through the listing's advanced filter panel. Its desktop still uses the sortable table and bulk actions.

The detail definition owns the desktop master-pane label and row with `.masterHeading(...)` and `.masterRowContent(...)`;
the list definition owns the records, filters, search and table/phone list presentations. See [detail.md](detail.md).

## Choices

- **Status colour:** one `static final Map<String, AccentColor> STATUS_TONES` per entity, `null` (missing key) is
  neutral. Reuse it for the detail header's `StatusBadge` variant, detail master-pane `MasterRow`, phone row and grid pill.
- **Amount tone** on a phone row is separate from the status: `AccentColor.ERROR` for overdue, `SUCCESS` for settled.
- **Own content above the list:** `.top(() -> component)`. **A fully custom phone row:** `.phoneComponent(item -> row)`.
- **Page size:** `.pageSize(n)` sets the desktop page size. Phone lists fetch bounded windows without a pager;
  the legacy `.phoneLimit(n)` does not cap reachable records.
- **Phone row has** initials, title, one subtitle line, one value. Keep the subtitle short; it is one line with an
  ellipsis. Whole euros (`formatMoneyWhole`) keep room for the name.
- **Status line on the phone row:** `new PhoneRow(initials, title, subtitle, value, amountTone, "Shipped", STATUS_TONES.get(status))` shows the coloured status under the value. The 5-argument form has no status line.
- **Row actions (desktop table):** `.rowAction(LucideIcon.PAUSE, "Put on hold", Supplier::active, service::putOnHold)` adds an entry to the
  actions column, whose horizontal-ellipsis button (`ELLIPSIS_H`) opens a menu of the entries that apply to that row. The
  column is rendered on the client (a `LitRenderer`), so a row costs no server-side component, and the menu is a popover
  in the browser's top layer, so the grid and the card never clip it. The predicate is optional; `.destructiveRowAction(...)` shows the entry in the error colour. The table is rebuilt after an
  action, so the row, the chip counts and the summary show the effect. A phone shows no actions column; the same actions
  go in the detail with `.entityAction(EntityDetailConfigurator.ActionType.MENU, ...)`.
- **Bulk actions (desktop table):** `.bulkAction(LucideIcon.PAUSE, "Put on hold", rows -> rows.stream().filter(Supplier::active).forEach(service::putOnHold))`
  adds a checkbox column; once rows are ticked, the table's toolbar shows the count, a Clear button and the declared
  actions (`.destructiveBulkAction(...)` in the error colour). Pass a predicate to enable the button only while every ticked
  row satisfies it: `.bulkAction(LucideIcon.PAUSE, "Put on hold", Supplier::active, rows -> rows.forEach(service::putOnHold))`;
  the handler then gets rows it can act on, and a mixed selection disables the button. The predicate runs on each
  selection change over the ticked entities only, so use a plain entity method, never a query. Without a predicate the
  button is always enabled and the handler must leave out the rows that do not fit. The table is rebuilt after an action,
  which clears the ticks. A phone has no checkboxes.
- **Not yet:** day grouping.

## Load error and no access

Both states are built by the list; declare only what is specific to the app.

- **Load error:** automatic. When the `.rows(...)` function (or the header count) throws, the screen is replaced by an error
  state with a "Try again" button that rebuilds it. Add the diagnostic line with
  `.errorDetail(error -> "GET /v1/contacts → 503")`; the app supplies the text.
- **No access:** `.permissions(auth::isPermitted).accessRequires("contacts:read", "scope=contacts:read · missing")`. A user
  without the permission gets the no-access state; no data is read and no listing is built.

Outside a list, use `EmptyStates.loadError(title, description, detail, retry)` and
`EmptyStates.noAccess(title, description, detail)`, e.g. as a route guard's content. Both are `Empty` with a tone
(`ERROR` / `WARNING`) and a `detail` line; tints come from `Highlight.AccentColor` in `empty.css`.

## Don't
Don't call `allRowsVisible`, build a pager on phone, put colours in CSS, or add `.tabBar(...)`; the bottom tab bar
belongs to the shell layout.

## Full declaration

The skeleton above shows the key calls. Real lists also set `.columnHeader(property, text)`, `.searchPrompt(text)` and
`.phoneSearchPrompt(text)`. Put any subtitle or summary in the MaterialHeader returned by `.header(...)`. Imports:
`com.iyensoft.vaadin.flow.components.Highlight.AccentColor` and `com.iyensoft.vaadin.flow.components.utils.UIUtils`.
`AccentColor` also has stripe colours (`GREEN`, `RED`, `ORANGE`, `BLUE`, `TEAL`, `PURPLE`). Use `SUCCESS`, `WARNING`,
`ERROR`, `INFO` for status, because every screen maps those.

## A new entity needs

A JPA/Holon bean with `@Identifier`, a `@Service` with `StringProperty STATUS` (and any property you filter or sort
on), `findById`, `findFirst`, `count`, `fetch` and `positionOf`, bound with `.rows(...)`, `.count(...)` and
`.positionOf(...)`, and seed SQL registered in `spring.sql.init.data-locations`. Copy `Quotation`, `QuotationService`
and `crm-quotation-data.sql`.

## Your own blocks anywhere: `.layout(...)`

To put your own components (KPI tiles, a chart, an aging bar, a banner) before, between or after the framework's parts,
compose the screen as a sequence. **Do not wrap the list in your own container, and do not use `.top()` for this.**

```java
.layout(l -> l
        .title()                          // framework parts: title, search, filters, caption, stats, rows
        .add(() -> kpis(service))         // your component: any component, any number of times
        .search()
        .filters()
        .add(() -> pipelineBar(service))  // between the filters and the rows
        .rows()
        .add(() -> statusChart(service))) // after the rows
```
Rules:
- A part you leave out is not shown. Without `.layout(...)` the default order applies. `.top()` and `.stats()` apply only to the
  default order.
- On desktop `search()` does nothing because the search field is part of `rows()`. `caption()` is phone only and
  `stats()` is desktop only. Put anything that must show on both sizes in `.add(...)`.
- **Every block must render on every screen size. Never hide a block, return an empty `Div`, or branch on
  `ViewModeContext.isMobile()` in a block.** Choose components and sizes that fit both: for tiles use
  `Responsive.statRow(tiles).minTileWidth(104)` (three across a phone, a full row on desktop); a chart or bar takes the
  container width. If a component does not fit a phone, fix the component in the framework (a rule in `native-look.css`),
  do not special-case it in the view.
- On a phone controls, blocks and records share a bounded virtualized feed. Blocks before and after the rows remain
  reachable in their declared order; there is no nested record scroller.
- Components that suit a block: `Components.highlight(...)` in `Responsive.statRow(...)` for KPIs, `Components.arAgingBar()`
  for a proportional breakdown, `ChartJs.builder()` for charts (the `chartjs` module, needs network for Chart.js).

Working example: `SalesOrdersListView` (`kpis`, `pipelineBar`, `statusChart`).

## Hierarchical master: TreeGrid

When the records form a hierarchy, declare `.tree(source, options)` on the existing
`Components.masterDetail(Type.class)` builder. It uses Vaadin `TreeGrid` directly, with no wrapper component
and no separate phone tree. Keep headers, chips, tabs, panels and listings as Holon components.

Implement `MasterDetailConfigurator.HierarchicalDataSource<T>` in the data/service layer:
`fetch(parent, offset, limit)`, `count(parent)`, `id(item)` and `parent(item)`. A null parent denotes the
roots. IDs must be stable and non-null, and parent paths must be acyclic.

```java
Components.masterDetail(Category.class)
    .withUrlSync(Category::id, service::find)
    .master(m -> m
        .tree(service, t -> t
            .label(Category::name)
            .ariaLabel("Categories")
            .refreshOn(filter, category -> service.matches(category, filter.peek()))))
    .build();
```

The builder owns the lazy provider, client selection, programmatic/deep-link selection mirroring,
ancestor expansion/highlighting at every depth, and filter refresh. A filter that rejects the current
selection clears both selection and the URL. Sort-only criteria can use `.refreshOn(sort)` to retain it.
Configure either `.tree(...)` or `.listing(...)`, not both. Master `.chips(...)` targets listing queries;
for a tree, supply an existing `ChipGroup` through `.content(...)` and bind its criteria with `.refreshOn(...)`.

The read-only `/item-groups` demo (`demo/.../itemgroups/ItemGroupsView.java`) shows this integration:

- Use `selectionSignal()` as the single source for the already-built detail. A
  `Signal.cached(selected.map(service::details))` shares one typed snapshot across detail bindings.
- Bind text with `Components.span().bindText(selected.map(item -> Localizable.of(...)))`. Lifecycle-scoped
  `Signal.effect(component, ...)` handles component setters without signal binding support. Use `peek()` in
  event handlers and data-provider callbacks; `get()` establishes dependencies only inside reactive contexts.
- Bind KPI values with `Components.highlight(label, "").bindValue(snapshot.map(...))`.
- Bind managed listing criteria with `.build().refreshOn(selected)`. This resets the page and the discovered
  row count, including recovery from empty virtual-scroll results; provider-only `refreshAll()` is insufficient.
- Bind small, bounded detail collections with `Components.keyValueList().bindItems(items, identity, label, value)`.
  Retained identities keep both their row and value component; inserts/removals/reordering are incremental.
  Do not mix this binding with imperative `addItem` calls. Use a lazy listing for unbounded collections.
- Attach both a lazy-tabs builder's `build()` result and its `getContentContainer()`. Cache tabs to retain the
  server-side components rather than rebuilding the detail on selection.
- The inventory key-value variant supports `--kv-inventory-key-width` (default `8.125rem`); use `auto` inside
  narrow panels so short labels do not consume most of the value column.

**Adding an item group requires data, not another view.** In the reference fixture service, add its hierarchy
record to `GROUPS`, optional typed `Detail` to `DETAILS`, and SKU/pricing data to `GROUP_SKUS`/`GROUP_TIERS`.
The same view displays its attributes, metrics, vendors and related groups. Missing detail data is explicitly
unknown, not zero or copied from Humidity. Prices, discount/margin percentages and attribute dates are typed,
with numeric sorting and shared `UIUtils` money/date formatting.

The demo remains read-only reference data, not a persistent inventory model. Humidity's header, sidebar and KPI
now consistently show nine SKUs; group counts are backend-reported active-SKU counts, not sums of child counts.
Other contradictory source figures (overall totals and vendor shares) remain independent mock figures rather than
reconciled inventory statistics. Mutations/export are disabled. The shell and active brand are unchanged.
Desktop/phone captures and selection/empty-list recovery checks are in `demo/e2e/item-groups-screens.spec.ts`.

## Current filter (for export)

`.provideCurrentFilter(holder::set)` hands you a `Supplier<ListFilter>` for the list's live criteria, resolved in this order: filter panel (advanced search, then simple filter), then chip plus search text, otherwise `ListFilter.none()`. Pass it to `ExportDialog` (`applyFiltersOption` + `applyFiltersRequired(!filter.isActive())`). See `CustomersListView`.

## Routes

The list URL carries no state: `/quotations`. The detail is driven by the id alone: `/quotations/:id`, with the master pane scrolled so the opened row is at the top. A saved form opens the detail of the new row. For that, the list declares `.detail(...)`, the form passes the list with `.returnToList(listDefinition)`, and the save action must leave the new id on the entity (`q.setId(service.save(q).getId())`).
