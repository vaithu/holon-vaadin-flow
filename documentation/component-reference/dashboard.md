# Dashboard

Responsive dashboard layout of widgets and sections, built on the framework's `RowBuilder` 12-column grid, `ColumnBuilder` responsive cells and `ResponsiveDiv` flex headers/toolbars. A server-side alternative to the commercial Vaadin Dashboard.

## Class

- **Package:** `com.iyensoft.vaadin.flow.components`
- **Source:** `iyen-core/src/main/java/com/iyensoft/vaadin/flow/components/Dashboard.java`
- **Signature:** `public class Dashboard extends Div`
- **Stylesheets:** `context://layout.css`, `context://dashboard.css`

## Layout model

- The dashboard holds a `.row` grid with 12 tracks. Each top-level item is wrapped in a `dashboard__cell` built with `ColumnBuilder`.
- *Dashboard columns* are configured mobile-first, per `ViewMode`. The defaults are 1 (base), 2 (`TABLET`), 3 (`DESKTOP`) and 4 (`LARGE_DESKTOP`). Allowed values are 1, 2, 3, 4, 6 and 12.
- Widgets are sized with a [`WidgetSize`](dashboard-widget.md#size-presets) preset (`SMALL`, `MEDIUM`, `LARGE`, `TALL`, `WIDE`, `FULL`). Raw colspan and rowspan are only needed for custom footprints.
- A widget with colspan `c` spans `min(c, columns) * 12 / columns` tracks at each breakpoint. This produces the classes `col-span-*`, `md:col-span-*`, `lg:col-span-*` and so on.
- Rowspan is applied as an inline `grid-row: span N / span N`.
- Sections always span the full width and contain their own nested grid with the same column rules.

## Key APIs

### Factory methods

- `DashboardBuilder Dashboard.builder()`
- `DashboardBuilder Components.dashboard()`
- `DashboardConfigurator.BaseDashboardConfigurator Components.configure(Dashboard)`

### Items

- `void add(Component... items)`: accepts only `DashboardWidget` / `DashboardSection`
- `void addComponentAtIndex(int index, Component item)`
- `DashboardSection addSection(String | Localizable title)`
- `void remove(Component... items)`, `void removeAll()`
- `void moveItem(Component item, int index)`
- `void moveItem(Component item, DashboardSection section, int index)`: pass `null` as `section` for the top level
- `List<Component> getItems()`, `List<DashboardWidget> getWidgets()` (flattened), `List<DashboardSection> getSections()`

### Layout

- `void setColumns(int columns)`: sets the base column count and clears the per-breakpoint values
- `void setColumns(ViewMode mode, int columns)`: `MOBILE`, `TABLET`, `DESKTOP`, `LARGE_DESKTOP`, `ULTRA_WIDE`
- `int getColumns()`, `int getColumns(ViewMode mode)`, `int getMaximumColumnCount()`
- `void setMinimumRowHeight(String)`, `void setGap(String)`, `void setPadding(String)`: these map to the CSS variables `--dashboard-row-min-height`, `--dashboard-gap` and `--dashboard-padding`
- `void setDenseLayout(boolean)`: applies the `grid-flow-dense` class

### Editing

- `void setEditable(boolean)`: adds a toolbar to each item with buttons to move backward/forward, change width and height, and remove the item. It also enables drag and drop:
  - Dropping a widget on another widget moves it to that widget's position.
  - Dropping a widget on a section header moves it into that section.
  - Sections are reordered by dragging their header.
- `void setI18n(Dashboard.I18n)`: sets the toolbar tooltips and ARIA labels
- `addItemMovedListener`, `addItemResizedListener`, `addItemRemovedListener`: these events fire only for user edits, not for programmatic changes

### Accessibility

- Widgets and sections have `role="region"`, and their header title is used as the `aria-label`.
- Each edit toolbar has `role="toolbar"` and is named after its item. Each toolbar button has an ARIA label taken from `Dashboard.I18n`.
- Tests can therefore use locators like `getByRole('toolbar', { name: 'Revenue' }).getByRole('button', { name: 'Move forward' })`.

### Layout persistence

The dashboard captures the user's arrangement as a `DashboardLayout`, a serializable record. The application decides where to store it.

- Give every widget and section a stable `itemKey`. Don't use the title, which may be localized or renamed.
- `DashboardLayout getLayout()` returns:
  - the item order and section membership
  - each widget's colspan and rowspan
  - the keys the user removed
  
  It throws `IllegalStateException` if an item has no key or a key is duplicated.
- `void setLayout(DashboardLayout)` rearranges the items that are already on the dashboard. It doesn't create components and fires no events. When the catalog has changed since the layout was saved:
  - Keys that are unknown, or that belong to the wrong item type (widget versus section), are ignored.
  - Items that aren't in the layout are kept, appended to their current container in their current order. Widgets added in a new release therefore still appear.
  - Items whose key is in `removed()` are detached. A removed section takes its remaining widgets with it.
- Removed keys are recorded only for removals made with the toolbar. Adding an item back clears its key. Programmatic `remove(...)` isn't recorded.
- Builders: `Components.dashboardWidget().itemKey("revenue")`, `Components.dashboardSection().title("Team").itemKey("team")` and `Components.dashboard()...layout(saved)`. Call `layout` after adding the items; `null` does nothing.

`DashboardLayout` holds only lists, sets, strings, booleans and integers, so it maps directly to JSON (for example, with Jackson) or Java serialization. Store it per user and per dashboard:

```java
Dashboard dashboard = buildDefaultDashboard();         // full catalog, every item with an itemKey
layoutRepository.find(userId, "home").ifPresent(dashboard::setLayout);

dashboard.addItemMovedListener(e -> layoutRepository.save(userId, "home", dashboard.getLayout()));
dashboard.addItemResizedListener(e -> layoutRepository.save(userId, "home", dashboard.getLayout()));
dashboard.addItemRemovedListener(e -> layoutRepository.save(userId, "home", dashboard.getLayout()));
```

To reset the layout, delete the stored layout, then call `removeAll()` and build the default catalog again. If the same user has two tabs open, the last tab to save wins. Add a version column to the stored layout if you need to detect conflicts.

## Usage

```java
Dashboard dashboard = Components.dashboard()
    .columns(1).columns(ViewMode.TABLET, 2).columns(ViewMode.DESKTOP, 4)
    .minimumRowHeight("10rem")
    .add(Components.dashboardWidget().title("Revenue").size(WidgetSize.LARGE).content(chart).build(),
         Components.dashboardWidget().title("Visitors").content(visitors).build())
    .addSection("Operations", ordersWidget, stockWidget)
    .editable(true)
    .withItemMovedListener(e -> saveLayout())
    .withItemResizedListener(e -> saveLayout())
    .withItemRemovedListener(e -> saveLayout())
    .fullWidth()
    .build();
```

## Demo and responsive tests

A runnable demo lives in the `spring-boot` module's test sources, in the package `com.holonplatform.vaadin.flow.spring.boot.test.demo.dashboard`.

| Route | Scenario | Columns (base / sm / md / lg / xl / 2xl) |
|---|---|---|
| `dashboard-demo` | Launcher: previews any scenario in iframes at phone, tablet, laptop and desktop widths, or all sizes side by side | n/a |
| `dashboard-demo/sales` | A `FULL` `HeroStrip` of KPIs, a 2×2 Chart.js chart, a `Grid` that stays inside its widget | 1 / 1 / 2 / 3 / 4 / 4 |
| `dashboard-demo/operations` | Sections, each opening with a KPI `HeroStrip`; `ProgressBar` meters; a `FULL` alert that fills the row | 1 / 2 / 2 / 3 / 6 / 6 |
| `dashboard-demo/finance` | Reading layout capped at 2 columns: a `HeroStrip` of KPIs, a Chart.js chart, a `Grid`, `TALL` and clamped `WIDE` widgets | 1 / 1 / 2 / 2 / 2 / 2 |
| `dashboard-demo/editable` | Toolbar and drag-and-drop editing, an event log, and a `DashboardLayout` persisted in the session | 1 / 1 / 2 / 3 / 4 / 4 |

Each scenario page shows a breakpoint badge, for example `md · ≥ 768px · 2 columns`, so you can see which tier is active.

Run the demo:

```
mvn -pl spring-boot spring-boot:test-run \
  -Dspring-boot.run.main-class=com.holonplatform.vaadin.flow.spring.boot.test.demo.ChartJsDemoApplication \
  -Dspring-boot.run.arguments="--server.port=8095 --spring.profiles.active=e2e"
```

The `e2e` profile turns off the Vaadin dev tools overlay, which keeps screenshots stable. With the demo running, run the Playwright suite from the repository root:

```
APP_URL=http://localhost:8095 npx playwright test -c spring-boot/src/test/e2e
```

The suite is `spring-boot/src/test/e2e/dashboard-responsive.spec.ts`. It covers:

- Every scenario on Phone 390, Large phone 700, Tablet 820, Laptop 1100, Desktop 1366 and Wide 1600:
  - the badge shows the active tier
  - the measured column count matches the expected one
  - there is no horizontal overflow
  - widgets clamp to the full row where expected
- Rowspan and colspan geometry, and how KPIs wrap at each size.
- Editing: move, resize, the width limit, remove that survives a reload, the edit toggle, toolbars on a phone, and drag and drop.
- The launcher's iframe previews.
- Full-page screenshots of the Sales scenario at every size, with charts masked. The baselines are in `spring-boot/src/test/resources/e2e-snapshots`; refresh them with `--update-snapshots=all`.
