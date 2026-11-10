# DashboardWidget

Card-style item of a [Dashboard](./dashboard.md), with a title, optional header content and a body.

## Class

- **Package:** `com.iyensoft.vaadin.flow.components`
- **Source:** `iyen-core/src/main/java/com/iyensoft/vaadin/flow/components/DashboardWidget.java`
- **Signature:** `public class DashboardWidget extends Div`

## Key APIs

### Factory methods

- `DashboardWidgetBuilder DashboardWidget.builder()`
- `DashboardWidgetBuilder Components.dashboardWidget()`
- `DashboardWidgetConfigurator.BaseDashboardWidgetConfigurator Components.configure(DashboardWidget)`

### Common methods

- `void setHeaderTitle(String | Localizable)`, `String getHeaderTitle()`
- `void setHeaderContent(Component...)`, `void addHeaderContent(Component...)`: header actions such as menus or badges
- `void setContent(Component...)`, `add` / `remove` / `removeAll`: these operate on the body only. Any component can be content, including Chart.js charts, a `Grid`, a `HeroStrip` or a card.
- `void setSize(WidgetSize)`, `Optional<WidgetSize> getSize()`: **the preferred way to size a widget**. Builder: `.size(WidgetSize.LARGE)`. `getSize()` is empty when custom spans are used.
- `void setColspan(int)` / `void setRowspan(int)`: an escape hatch for custom footprints. Values must be at least 1. The owning dashboard re-renders the cell immediately.
- `void setItemKey(String)`, `Optional<String> getItemKey()`: a stable technical key that identifies the widget in a saved [`DashboardLayout`](dashboard.md#layout-persistence). Blank values clear the key. Builder: `.itemKey("revenue")`.
- `Optional<Dashboard> getDashboard()`, `Optional<DashboardSection> getSection()`
- `Div getHeader()`, `Div getHeaderContent()`, `Div getContent()`

## Size presets

`WidgetSize` describes the widget's purpose instead of raw spans. Spans are clamped to the columns available at each breakpoint, so on a phone every preset is one full-width column.

| Preset | Columns × rows | Typical content |
|---|---|---|
| `SMALL` (default) | 1 × 1 | KPI tile, small stat |
| `MEDIUM` | 2 × 1 | Secondary chart, short table |
| `LARGE` | 2 × 2 | Main chart |
| `TALL` | 1 × 2 | List, feed, summary |
| `WIDE` | 3 × 1 | Wide table or `Grid` |
| `FULL` | whole row | `HeroStrip`, banner, notes |

## Usage

```java
// Chart.js
ChartJsComponent chart = ChartJs.builder()
    .type(ChartType.LINE)
    .categories("W40", "W41", "W42")
    .addSeries("Operating", 2.4, 2.1, 2.6)
    .responsive(true).maintainAspectRatio(false)
    .width("100%").height("14rem")
    .build();

// KPIs as a hero strip
HeroStrip keyFigures = Components.heroStrip()
    .cell(c -> c.header("Revenue").content("$4.82M").footer("▲ 6.1%").valueVariant(HeroStrip.ValueVariant.OK))
    .cell(c -> c.header("Net income").content("$0.52M"))
    .build();

// Grid
Grid<Payable> grid = Components.grid(Payable.class, false);
grid.addColumn(Payable::vendor).setHeader("Vendor");
grid.setAllRowsVisible(true);
grid.setItems(payables);

Components.dashboard()
    .add(Components.dashboardWidget().size(WidgetSize.FULL).content(keyFigures).build())
    .add(Components.dashboardWidget().title("Cash position").size(WidgetSize.LARGE)
            .headerContent(new Button(VaadinIcon.ELLIPSIS_DOTS_V.create()))
            .content(chart).build())
    .add(Components.dashboardWidget().title("AP due").size(WidgetSize.WIDE).content(grid).build())
    .build();
```

A widget whose only content is a `HeroStrip` drops its card frame and padding, so the strip is not drawn as a card inside a card. Use `.responsive()` on the strip so its cells wrap on phones.
