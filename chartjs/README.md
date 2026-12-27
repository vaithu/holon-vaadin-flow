# holon-vaadin-flow-chartjs

Chart.js integration module for Vaadin Flow.

## What it provides

- `ChartJsComponent`: Flow component wrapping a custom `holon-chartjs` web component
- `ChartJsConfig`: immutable configuration record
- `ChartType`: supported Chart.js chart types
- Frontend bridge at `META-INF/resources/frontend/chartjs/holon-chartjs.js`
- Chart.js 4.6.3 loaded lazily from jsDelivr at runtime

## Example

```java
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;

@Route("chart")
public class ChartView extends Layout {

  public ChartView() {
    setDisplay(Display.FLEX);
    setFlexDirection(FlexDirection.COLUMN);
    setGap(Gap.MEDIUM);
    addClassName(CssClasses.CLASS_UI_WIDTH_FULL);
var chart = ChartJs.builder()
    .type(ChartType.BAR)
    .xAxis(axis -> axis
        .categories("Jan", "Feb", "Mar")
        .title("Month"))
    .yAxis(axis -> axis.title("Revenue"))
    .addSeries("Revenue", 12, 19, 7)
    .chartTitle("Quarterly Revenue")
    .chartSubTitle("FY 2026")
    .responsive(true)
    .maintainAspectRatio(false)
    .legendEnabled(true)
    .tooltipShared(true)
    .fullWidth()
    .height("320px")
    .build();

    add(chart);
  }
}
```

> **Important**
>
> When using the `ChartJs.builder()` facade, frontend dependencies are discovered
> automatically by Vaadin scanning through the public chart API.
>
> If you instantiate `new ChartJsComponent(...)` directly (without using the
> facade), add `@Uses(ChartJsComponent.class)` on your route/layout to ensure the
> `holon-chartjs` frontend module is bundled.

## Programmatic data mapping utilities

Use `ChartJsSeriesMapper` to map backend collections into fluent builder calls.

```java
Map<String, Number> revenueByMonth = reportService.revenueByMonth(year);

var chart = ChartJsSeriesMapper.applySeries(
        ChartJs.builder().type(ChartType.LINE),
        "Revenue",
        revenueByMonth)
    .chartTitle("Revenue trend")
    .build();
```

```java
List<ChartJsSeriesMapper.SeriesPoint> rows = repository.fetchSeriesPoints(filters);

var matrix = ChartJsSeriesMapper.matrix(rows, ChartJsSeriesMapper.MissingCategoryStrategy.STRICT);

var chart = ChartJsSeriesMapper.applyMatrix(
        ChartJs.builder().type(ChartType.BAR),
        matrix)
    .xAxis(axis -> axis.title("Month"))
    .yAxis(axis -> axis.title("Amount"))
    .build();
```

## Defaults aligned with Vaadin Charts behavior

- If you do not set dataset colors, the component applies a Vaadin Charts-like palette automatically.
- Pie/Doughnut/Polar charts get per-point palette colors.
- Other chart types get one default series color.
- Options default to a Vaadin-like profile:
  - `responsive = true`
  - `maintainAspectRatio = false`
  - legend enabled
  - shared-tooltip style interaction (`mode = index`, `intersect = false`)

You can still override any default through the typed options builder.
For Chart.js options not covered by a shortcut, use `nestedProperty(path, value)`.
This JSON-based API supports static configuration; JavaScript callbacks and
custom plugin registration require a client-side extension.

## Accessibility and drill-down

Declare an informative accessible summary with `.ariaLabel("Revenue: Jan 12, Feb 19, Mar 7")`.
The component exposes `role="img"` and does not become a keyboard command or clickable
drill-down automatically. Provide a separately labelled button or link for a real action,
and include important values in the summary rather than only naming the chart type.

## Object data and mixed charts

Use `dataPoints(...)` for scatter, bubble, and other object-shaped data, and
`type(...)` to override the chart type for an individual dataset in a mixed
chart:

```java
var points = ChartJsDataset.builder()
    .name("Observed")
    .type(ChartType.LINE)
    .dataPoints(List.of(
        Map.of("x", 1, "y", 12),
        Map.of("x", 2, "y", 18)))
    .build();

var chart = ChartJs.builder(ChartType.BAR,
        ChartJsData.builder().dataset(points).build())
    .options(ChartJsOptions.builder()
        .nestedProperty("scales.y.beginAtZero", true)
        .build())
    .height("320px")
    .build();
```

## Vaadin Charts Migration Cheat-Sheet

Use this quick mapping when moving from Vaadin Charts APIs to this `chartjs` module.

| Vaadin Charts concept | `chartjs` typed API |
| --- | --- |
| `Configuration.setTitle("...")` | `ChartJsOptions.create().title("...")` |
| `Configuration.setSubTitle("...")` | `ChartJsOptions.create().subtitle("...")` |
| `XAxis.setCategories(...)` | `ChartJsData.create().categories(...)` |
| `DataSeriesItem[]` / series data | `ChartJsDataset.create().values(...)` |
| `DataSeries.setName("...")` | `ChartJsDataset.create().name("...")` |
| `DataSeries.setColor(...)` | `ChartJsDataset.create().color("...")` |
| `Legend.setEnabled(true/false)` | `ChartJsOptions.create().legendEnabled(...)` |
| `Tooltip.setShared(true/false)` | `ChartJsOptions.create().tooltipShared(...)` |
| Axis titles (`XAxis`/`YAxis`) | `xAxisTitle("...")` / `yAxisTitle("...")` |

### Notes

- Vaadin Charts is Highcharts-based; this module is Chart.js-based, so some advanced features are not 1:1.
- For unsupported typed options, use `nestedProperty("...")` as an escape hatch.
- If you do not set series colors, a Vaadin Charts-like default palette is applied automatically.

## Build

```bash
mvn -pl chartjs -am test
```








