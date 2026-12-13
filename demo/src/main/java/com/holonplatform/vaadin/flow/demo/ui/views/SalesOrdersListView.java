package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.holonplatform.vaadin.flow.demo.data.entity.SalesOrder;
import com.holonplatform.vaadin.flow.demo.data.service.SalesOrderService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.holonplatform.vaadin.flow.components.chartjs.ChartJs;
import com.holonplatform.vaadin.flow.components.chartjs.ChartJsDataset;
import com.holonplatform.vaadin.flow.components.chartjs.ChartType;
import com.iyensoft.vaadin.flow.components.ArAgingBar;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Sales orders list: only what is specific to orders is declared, the phone and desktop screens are the framework's. */
@PageTitle("Sales orders")
@Route(value = "sales-orders", layout = DemoMainLayout.class)
@StyleSheet("context://crm-customers.css")
public final class SalesOrdersListView extends EntityListView<SalesOrder> {

    /** One status-to-colour declaration, reused by the pill, the phone row, the tag and the master row. */
    static final Map<String, AccentColor> STATUS_TONES = Map.of(SalesOrder.STATUS_NEW, AccentColor.WARNING,
            SalesOrder.STATUS_CONFIRMED, AccentColor.INFO, SalesOrder.STATUS_FULFILLED, AccentColor.SUCCESS,
            SalesOrder.STATUS_REJECTED, AccentColor.ERROR);

    public SalesOrdersListView(SalesOrderService service) {
        super(definition(service));
    }

    /** The order list declaration, shared with {@link SalesOrderDetailView} for its master pane. */
    static EntityListBuilder<SalesOrder> definition(SalesOrderService service) {
        return Components.entityList(SalesOrder.class, service)
                .route(SalesOrdersListView.class)
                .detail(SalesOrderDetailView.class)
                .title("Sales orders")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("Sales", IndexView.class), new BreadcrumbsItem("Sales orders"))
                        .headline("Sales orders", new Span(total + " total"))
                        .subtitle(new Span(service.count("SalesOrderService.STATUS.eq(SalesOrder.STATUS_NEW)", SalesOrderService.STATUS.eq(SalesOrder.STATUS_NEW)) + " new · "
                                + service.count("SalesOrderService.STATUS.eq(SalesOrder.STATUS_SHIPPED)", SalesOrderService.STATUS.eq(SalesOrder.STATUS_SHIPPED)) + " shipped"))
                        .build())
                .filter("All", null)
                .filter("New", SalesOrderService.STATUS.eq(SalesOrder.STATUS_NEW))
                .filter("Confirmed", SalesOrderService.STATUS.eq(SalesOrder.STATUS_CONFIRMED))
                .filter("Shipped", SalesOrderService.STATUS.eq(SalesOrder.STATUS_SHIPPED))
                .filter("Fulfilled", SalesOrderService.STATUS.eq(SalesOrder.STATUS_FULFILLED))
                .columns("number", "customerName", "status", "orderedAt", "total")
                .columnHeader("number", "Order")
                .columnHeader("customerName", "Customer")
                .columnHeader("orderedAt", "Ordered")
                .searchPrompt("Search by order number or customer…")
                .columnStyler(SalesOrdersListView::styleColumns)
                .phoneSearchPrompt("Search orders")
                .phoneRow(o -> new PhoneRow(UIUtils.initials(o.getCustomerName()), o.getCustomerName(),
                        o.getNumber() + " · " + UIUtils.ago(o.getOrderedAt()),
                        UIUtils.formatMoney(o.getTotal(), o.getCurrency()), null, o.getStatus(),
                        STATUS_TONES.get(o.getStatus())))
                .masterRow(o -> new MasterRow(o.getCustomerName(),
                        o.getNumber() + " · " + o.getItemCount() + " items", UIUtils.formatMoney(o.getTotal(), o.getCurrency()), null,
                        o.getStatus(), STATUS_TONES.get(o.getStatus())))
                .idOf(SalesOrder::getId)
                .layout(l -> l
                        .title()
                        .add(() -> kpis(service))
                        .search()
                        .filters()
                        .add(() -> pipelineBar(service))
                        .rows()
                        .add(() -> statusChart(service)))
                .create("New order", SalesOrderNewView.class);
    }

    // ---- your own blocks, placed anywhere in .layout(...) ----------------------------------------------------

    private static Component kpis(SalesOrderService service) {
        long open = service.count("SalesOrderService.STATUS.eq(SalesOrder.STATUS_NEW)", SalesOrderService.STATUS.eq(SalesOrder.STATUS_NEW))
                + service.count("SalesOrderService.STATUS.eq(SalesOrder.STATUS_CONFIRMED)", SalesOrderService.STATUS.eq(SalesOrder.STATUS_CONFIRMED));
        Component[] tiles = {
                Components.highlight("New orders", String.valueOf(service.count("SalesOrderService.STATUS.eq(SalesOrder.STATUS_NEW)", SalesOrderService.STATUS.eq(SalesOrder.STATUS_NEW))))
                        .details(new Span("waiting for a decision")).accentColor(AccentColor.WARNING).build(),
                Components.highlight("Open value", UIUtils.formatMoneyCompact(
                        service.totalOf(SalesOrder.STATUS_NEW).add(service.totalOf(SalesOrder.STATUS_CONFIRMED)), "EUR"))
                        .details(new Span(open + " orders")).build(),
                Components.highlight("Fulfilled", UIUtils.formatMoneyCompact(service.totalOf(SalesOrder.STATUS_FULFILLED), "EUR"))
                        .details(new Span(service.count("SalesOrderService.STATUS.eq(SalesOrder.STATUS_FULFILLED)", SalesOrderService.STATUS.eq(SalesOrder.STATUS_FULFILLED)) + " orders"))
                        .accentColor(AccentColor.GREEN).build() };
        // small tiles, so three fit across a phone and still fill a desktop row
        return Responsive.statRow(tiles).minTileWidth(104).build();
    }

    /** The orders by status as one proportional bar. */
    private static Component pipelineBar(SalesOrderService service) {
        long total = Math.max(1, service.count(null));
        long fresh = service.count("SalesOrderService.STATUS.eq(SalesOrder.STATUS_NEW)", SalesOrderService.STATUS.eq(SalesOrder.STATUS_NEW));
        long confirmed = service.count("SalesOrderService.STATUS.eq(SalesOrder.STATUS_CONFIRMED)", SalesOrderService.STATUS.eq(SalesOrder.STATUS_CONFIRMED));
        long shipped = service.count("SalesOrderService.STATUS.eq(SalesOrder.STATUS_SHIPPED)", SalesOrderService.STATUS.eq(SalesOrder.STATUS_SHIPPED));
        long fulfilled = service.count("SalesOrderService.STATUS.eq(SalesOrder.STATUS_FULFILLED)", SalesOrderService.STATUS.eq(SalesOrder.STATUS_FULFILLED));
        return Components.arAgingBar()
                .header(h -> h.icon("#").title("Order pipeline").variant(ArAgingBar.Variant.INFO))
                .content(c -> c
                        .segment(s -> s.key("New").value("New · " + fresh).percent(percent(fresh, total))
                                .variant(ArAgingBar.Variant.WARNING))
                        .segment(s -> s.key("Confirmed").value("Confirmed · " + confirmed)
                                .percent(percent(confirmed, total)).variant(ArAgingBar.Variant.INFO))
                        .segment(s -> s.key("Shipped").value("Shipped · " + shipped).percent(percent(shipped, total))
                                .variant(ArAgingBar.Variant.DEFAULT))
                        .segment(s -> s.key("Fulfilled").value("Fulfilled · " + fulfilled)
                                .percent(percent(fulfilled, total)).variant(ArAgingBar.Variant.SUCCESS)))
                .footer(f -> f.left(total + " orders"))
                .build();
    }

    private static int percent(long part, long total) {
        return (int) Math.round(part * 100.0 / total);
    }

    /** A doughnut of the value by status. */
    private static Component statusChart(SalesOrderService service) {
        String[] statuses = { SalesOrder.STATUS_NEW, SalesOrder.STATUS_CONFIRMED, SalesOrder.STATUS_SHIPPED,
                SalesOrder.STATUS_FULFILLED };
        Number[] values = new Number[statuses.length];
        for (int i = 0; i < statuses.length; i++) {
            values[i] = service.totalOf(statuses[i]);
        }
        return ChartJs.builder().type(ChartType.DOUGHNUT).title("Value by status (€)").categories(statuses)
                .series(ChartJsDataset.builder().label("Value").data(values).build()).height("260px").width("100%").build();
    }

    private static void styleColumns(List<? extends Grid.Column<SalesOrder>> columns) {
        columns.forEach(c -> c.setWidth("110px").setFlexGrow(1));
        col(columns, "number").ifPresent(c -> c.setWidth("120px").setFlexGrow(0));
        col(columns, "customerName").ifPresent(c -> c.setWidth("240px").setFlexGrow(2));
        col(columns, "status").ifPresent(c -> c.setWidth("120px").setFlexGrow(0).setRenderer(
                LitRenderer.<SalesOrder>of("<span class=\"crm-pill crm-pill--${item.c}\">${item.l}</span>")
                        .withProperty("c", o -> {
                            AccentColor t = STATUS_TONES.get(o.getStatus());
                            return t == null ? "neutral" : t.name().toLowerCase();
                        })
                        .withProperty("l", SalesOrder::getStatus)));
        col(columns, "orderedAt").ifPresent(c -> c.setRenderer(
                LitRenderer.<SalesOrder>of("<span class=\"crm-muted\">${item.d}</span>")
                        .withProperty("d", o -> UIUtils.ago(o.getOrderedAt()))));
        col(columns, "total").ifPresent(c -> c.setWidth("130px").setTextAlign(ColumnTextAlign.END).setRenderer(
                LitRenderer.<SalesOrder>of("<span class=\"crm-num\">${item.v}</span>")
                        .withProperty("v", o -> UIUtils.formatMoney(o.getTotal(), o.getCurrency()))));
    }

    private static Optional<? extends Grid.Column<SalesOrder>> col(List<? extends Grid.Column<SalesOrder>> columns,
            String key) {
        return columns.stream().filter(c -> key.equals(c.getKey())).findFirst();
    }
}
