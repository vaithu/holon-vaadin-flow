# DashboardSection

Titled, full-width group of [DashboardWidget](./dashboard-widget.md)s inside a [Dashboard](./dashboard.md). It has its own nested grid that follows the dashboard's column settings.

## Class

- **Package:** `com.iyensoft.vaadin.flow.components`
- **Source:** `iyen-core/src/main/java/com/iyensoft/vaadin/flow/components/DashboardSection.java`
- **Signature:** `public class DashboardSection extends Div`

## Key APIs

- `DashboardSection(String | Localizable title)`, `Dashboard.addSection(title)`, or fluently `Components.dashboardSection()` / `DashboardSection.builder()` with `title`, `headerContent`, `add(widgets...)` and `itemKey`. Use `Components.configure(section)` for an existing section.
- `void setHeaderTitle(String | Localizable)`, `String getHeaderTitle()`, `void setHeaderContent(Component...)`
- `void add(Component...)`, `void addWidgetAtIndex(int, DashboardWidget)`, `remove`, `removeAll`: these accept only widgets
- `List<DashboardWidget> getWidgets()`, `Optional<Dashboard> getDashboard()`
- `void setItemKey(String)`, `Optional<String> getItemKey()`: a stable key that identifies the section in a saved [`DashboardLayout`](dashboard.md#layout-persistence)
- `Div getHeader()` (the drag handle in edit mode), `Div getGrid()`

## Usage

```java
DashboardSection ops = dashboard.addSection("Operations");
ops.add(ordersWidget, stockWidget);
```
