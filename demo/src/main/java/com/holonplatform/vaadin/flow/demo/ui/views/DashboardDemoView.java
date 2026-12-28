package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import java.util.concurrent.atomic.AtomicReference;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Dashboard;
import com.iyensoft.vaadin.flow.components.DashboardLayout;
import com.iyensoft.vaadin.flow.components.DashboardWidget;
import com.iyensoft.vaadin.flow.components.DashboardSection;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.WidgetSize;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Demo page for the {@link Dashboard} component.
 *
 * <p>Covers:
 * <ol>
 *   <li>Widget size presets</li>
 *   <li>Responsive columns per breakpoint</li>
 *   <li>Sections with header content</li>
 *   <li>Explicit colspan / rowspan, dense packing, gap and row height</li>
 *   <li>Edit mode with events</li>
 *   <li>Saving and restoring the layout</li>
 * </ol>
 */
@PageTitle("Dashboard – Holon Demo")
@Route(value = "dashboard", layout = DemoMainLayout.class)
public class DashboardDemoView extends Div {

    public DashboardDemoView() {
        addClassName(CssClasses.CLASS_APP_VIEW);

        var title = new H1("Dashboard");
        var desc = new Paragraph(
                "A responsive 12-track grid of widgets and sections. Column counts are configured per "
                + "breakpoint (mobile-first), widgets pick a footprint with a WidgetSize preset or an explicit "
                + "colspan/rowspan, and edit mode lets users move, resize and remove items; the arrangement can "
                + "be saved with getLayout() and restored with setLayout().");

        var examples = Responsive.flex().column().gapL().build();
        examples.add(sizesExample());
        examples.add(columnsExample());
        examples.add(sectionsExample());
        examples.add(spansExample());
        examples.add(editableExample());
        examples.add(layoutExample());

        add(title, desc, examples);
    }

    // ── Examples ────────────────────────────────────────────────────────────

    private DemoExample sizesExample() {
        var dashboard = Dashboard.builder()
                .columns(4)
                .minimumRowHeight("6rem")
                .add(widget("Small", WidgetSize.SMALL), widget("Medium", WidgetSize.MEDIUM),
                        widget("Tall", WidgetSize.TALL), widget("Large", WidgetSize.LARGE),
                        widget("Wide", WidgetSize.WIDE), widget("Full", WidgetSize.FULL))
                .fullWidth()
                .build();

        return new DemoExample("Widget size presets (4 columns)", dashboard, """
                Dashboard.builder()
                    .columns(4)
                    .minimumRowHeight("6rem")
                    .add(DashboardWidget.builder().title("Small").size(WidgetSize.SMALL).content(...).build(),
                         DashboardWidget.builder().title("Wide").size(WidgetSize.WIDE).content(...).build())
                    .build();
                // SMALL 1x1, MEDIUM 2x1, LARGE 2x2, TALL 1x2, WIDE 3x1, FULL all columns.
                """);
    }

    private DemoExample columnsExample() {
        var dashboard = Dashboard.builder()
                .columns(1)
                .columns(ViewMode.TABLET, 2)
                .columns(ViewMode.DESKTOP, 3)
                .columns(ViewMode.LARGE_DESKTOP, 4)
                .minimumRowHeight("5rem")
                .add(widget("Revenue", WidgetSize.MEDIUM), widget("Orders", WidgetSize.SMALL),
                        widget("Customers", WidgetSize.SMALL), widget("Stock", WidgetSize.SMALL),
                        widget("Shipments", WidgetSize.SMALL))
                .fullWidth()
                .build();

        return new DemoExample("Responsive columns per breakpoint", dashboard, """
                Dashboard.builder()
                    .columns(1)                          // phones
                    .columns(ViewMode.TABLET, 2)
                    .columns(ViewMode.DESKTOP, 3)
                    .columns(ViewMode.LARGE_DESKTOP, 4)
                    .add(...)
                    .build();
                // Column counts must divide 12. Wide widgets collapse to full width on small screens.
                // Resize the browser to watch the grid reflow.
                """);
    }

    private DemoExample sectionsExample() {
        var badge = new Span("3 alerts");
        var dashboard = Dashboard.builder()
                .columns(2).columns(ViewMode.DESKTOP, 4)
                .minimumRowHeight("5rem")
                .addSection(DashboardSection.builder()
                        .title("Sales")
                        .itemKey("sales")
                        .headerContent(badge)
                        .add(widget("Pipeline", WidgetSize.MEDIUM), widget("Win rate", WidgetSize.SMALL))
                        .build())
                .addSection("Operations", widget("Stock", WidgetSize.SMALL), widget("Shipments", WidgetSize.MEDIUM))
                .fullWidth()
                .build();

        return new DemoExample("Sections", dashboard, """
                Dashboard.builder()
                    .addSection(DashboardSection.builder()
                        .title("Sales").itemKey("sales")
                        .headerContent(new Span("3 alerts"))
                        .add(pipelineWidget, winRateWidget)
                        .build())
                    .addSection("Operations", stockWidget, shipmentsWidget)   // shortcut
                    .build();
                """);
    }

    private DemoExample spansExample() {
        var dashboard = Dashboard.builder()
                .columns(4)
                .minimumRowHeight("4rem")
                .gap("0.5rem")
                .padding("0.5rem")
                .denseLayout(true)
                .add(DashboardWidget.builder().title("Colspan 3").colspan(3).content(body("3 x 1")).build(),
                        DashboardWidget.builder().title("Rowspan 2").rowspan(2).content(body("1 x 2")).build(),
                        DashboardWidget.builder().title("Colspan 2").colspan(2).content(body("2 x 1")).build(),
                        DashboardWidget.builder().title("Small").content(body("1 x 1")).build(),
                        DashboardWidget.builder().title("Small").content(body("1 x 1")).build())
                .fullWidth()
                .build();

        return new DemoExample("Colspan / rowspan, dense packing, gap and padding", dashboard, """
                Dashboard.builder()
                    .columns(4)
                    .minimumRowHeight("4rem")
                    .gap("0.5rem")
                    .padding("0.5rem")
                    .denseLayout(true)     // smaller items back-fill gaps
                    .add(DashboardWidget.builder().title("Colspan 3").colspan(3).content(...).build(),
                         DashboardWidget.builder().title("Rowspan 2").rowspan(2).content(...).build())
                    .build();
                """);
    }

    private DemoExample editableExample() {
        var log = new Div();
        log.setText("Edit the dashboard: events are listed here.");

        var dashboard = Dashboard.builder()
                .columns(3)
                .minimumRowHeight("5rem")
                .editable(true)
                .add(keyed("a", "Alpha", WidgetSize.SMALL), keyed("b", "Beta", WidgetSize.SMALL),
                        keyed("c", "Gamma", WidgetSize.MEDIUM))
                .addSection("Group", keyed("d", "Delta", WidgetSize.SMALL), keyed("e", "Epsilon", WidgetSize.SMALL))
                .withItemMovedListener(e -> log.setText("Moved to index " + e.getIndex()
                        + (e.getSection().isPresent() ? " in a section" : " at root")))
                .withItemResizedListener(e -> log.setText(
                        "Resized to " + e.getColspan() + " x " + e.getRowspan()))
                .withItemRemovedListener(e -> log.setText("Removed an item"))
                .fullWidth()
                .build();

        var box = new Div(log, dashboard);
        return new DemoExample("Edit mode (toolbar + drag and drop) with events", box, """
                Dashboard.builder()
                    .editable(true)
                    .withItemMovedListener(e -> ...)     // toolbar or drag and drop
                    .withItemResizedListener(e -> ...)   // e.getColspan(), e.getRowspan()
                    .withItemRemovedListener(e -> ...)
                    .build();
                // dashboard.setI18n(new Dashboard.I18n().setRemove("Delete")) customises toolbar labels.
                """);
    }

    private DemoExample layoutExample() {
        var saved = new AtomicReference<DashboardLayout>();
        var status = new Span("No layout saved yet.");

        var dashboard = Dashboard.builder()
                .columns(3)
                .minimumRowHeight("5rem")
                .editable(true)
                .add(keyed("a", "Alpha", WidgetSize.SMALL), keyed("b", "Beta", WidgetSize.SMALL),
                        keyed("c", "Gamma", WidgetSize.MEDIUM))
                .fullWidth()
                .build();

        var save = new Button("Save layout", e -> {
            saved.set(dashboard.getLayout());
            status.setText("Saved " + saved.get().items().size() + " items, "
                    + saved.get().removed().size() + " removed.");
        });
        var restore = new Button("Restore layout", e -> {
            if (saved.get() != null) {
                dashboard.setLayout(saved.get());
                status.setText("Layout restored.");
            }
        });
        var reset = new Button("Apply preset", e -> {
            dashboard.setLayout(DashboardLayout.of(
                    DashboardLayout.Item.widget("c", 3, 1),
                    DashboardLayout.Item.widget("b", 1, 1)));
            status.setText("Preset applied (Alpha removed from the layout).");
        });

        var actions = Responsive.flex().gapM().build();
        actions.add(save, restore, reset, status);

        return new DemoExample("Saving and restoring the layout", new Div((Component) actions, dashboard), """
                // Every widget/section needs an item key.
                DashboardLayout layout = dashboard.getLayout();   // snapshot, store anywhere
                dashboard.setLayout(layout);                      // reapply by key, no events fired

                dashboard.setLayout(DashboardLayout.of(
                    DashboardLayout.Item.widget("c", 3, 1),
                    DashboardLayout.Item.widget("b", 1, 1)));     // unlisted + not placed items are kept
                """);
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    private static DashboardWidget widget(String title, WidgetSize size) {
        return DashboardWidget.builder().title(title).size(size).content(body(size.name())).build();
    }

    private static DashboardWidget keyed(String key, String title, WidgetSize size) {
        return DashboardWidget.builder().title(title).itemKey(key).size(size).content(body(title)).build();
    }

    private static Component body(String text) {
        return new Span(text);
    }
}
