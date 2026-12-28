package com.holonplatform.vaadin.flow.demo.ui.views;

import java.math.BigDecimal;
import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.SalesOrder;
import com.holonplatform.vaadin.flow.demo.data.entity.SalesOrderLine;
import com.holonplatform.vaadin.flow.demo.data.service.SalesOrderService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.holonplatform.vaadin.flow.components.chartjs.ChartJs;
import com.holonplatform.vaadin.flow.components.chartjs.ChartJsDataset;
import com.holonplatform.vaadin.flow.components.chartjs.ChartType;
import com.iyensoft.vaadin.flow.components.ArAgingBar;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailConfigurator.ActionType;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.TotalsCard;
import com.iyensoft.vaadin.flow.components.TotalsRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Sales order detail: contact, price breakdown and lines are declared here; phone and desktop are the framework's. */
@PageTitle("Sales order")
@Route(value = "sales-order-detail", layout = DemoMainLayout.class)
public final class SalesOrderDetailView extends EntityDetailView<SalesOrder> {

    private final SalesOrderService service;

    public SalesOrderDetailView(SalesOrderService service) {
        this.service = service;
    }

    @Override
    protected EntityDetailBuilder<SalesOrder> define() {
        return Components.entityDetail(new SalesOrdersListView(service).define())
                .entityLookup(id -> service.findById(Long.parseLong(id)))
                .initialEntity(service::findFirst)
                .masterHeading("Sales orders")
                .masterRowContent(o -> new MasterRow(o.getCustomerName(),
                        o.getNumber() + " · " + o.getItemCount() + " items",
                        UIUtils.formatMoney(o.getTotal(), o.getCurrency()), null, o.getStatus(),
                        SalesOrdersListView.STATUS_TONES.get(o.getStatus())))
                .breadcrumbPrefix(new BreadcrumbsItem("Sales", IndexView.class),
                        new BreadcrumbsItem("Sales orders", SalesOrdersListView.class))
                .header(o -> Components.materialHeader()
                        .media(Components.avatar(o.getCustomerName()).build())
                        .headline(o.getCustomerName())
                        .subtitle(new Span(o.getNumber() + " · " + UIUtils.ago(o.getOrderedAt())))
                        .tags(Components.statusBadge(o.getStatus(), statusVariant(
                                SalesOrdersListView.STATUS_TONES.get(o.getStatus()))))
                        .build())
                .heroStrip(o -> Components.heroStrip().variant(HeroStrip.Variant.DARK).fullWidth()
                        .cells(List.of(
                                new HeroStrip.Cell("Total", UIUtils.formatMoney(o.getTotal(), o.getCurrency()), null,
                                        false, HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Items", String.valueOf(o.getItemCount()), null, false,
                                        HeroStrip.ValueVariant.DEFAULT)))
                        .build())
                .panel("Customer", o -> Components.keyValueList().asFields()
                        .addItem("Customer", display(o.getCustomerName()))
                        .addItem("Contact", display(o.getContact()))
                        .addItem("Email", display(o.getEmail()))
                        .addItem("Phone", display(o.getPhone())))
                .panel("Price details", SalesOrderDetailView::totals)
                .panel("Notes", o -> Components.keyValueList().asFields()
                        .addItem("Delivery note", display(o.getNotes())))
                .detailLayout(l -> l
                        .hero()
                        .panel("Customer")
                        .add(o -> lineShare(service, o))
                        .panel("Price details")
                        .add(o -> lineChart(service, o))
                        .panels())
                .tab("Lines", o -> lines(service, o))
                .action(ActionType.DECISION, "Reject", LucideIcon.X, AccentColor.ERROR, service::reject)
                .action(ActionType.DECISION, "Accept", LucideIcon.CHECK, AccentColor.SUCCESS, service::accept);
    }

    private static StatusBadge.Variant statusVariant(AccentColor tone) {
        if (tone == null) {
            return StatusBadge.Variant.DEFAULT;
        }
        return switch (tone) {
            case SUCCESS -> StatusBadge.Variant.SUCCESS;
            case WARNING -> StatusBadge.Variant.WARNING;
            case ERROR -> StatusBadge.Variant.DANGER;
            case INFO -> StatusBadge.Variant.INFO;
            default -> StatusBadge.Variant.DEFAULT;
        };
    }

    private static Component totals(SalesOrder o) {
        String c = o.getCurrency();
        TotalsCard t = new TotalsCard();
        t.addRow("Subtotal", UIUtils.formatMoney(o.getSubtotal(), c));
        t.addRow("Discount", "−" + UIUtils.formatMoney(o.getDiscount(), c), TotalsRow.Variant.DISCOUNT);
        t.addRow("Delivery", UIUtils.formatMoney(o.getDelivery(), c));
        t.addRow("Tax", UIUtils.formatMoney(o.tax(), c), TotalsRow.Variant.TAX);
        t.addRow("Total", UIUtils.formatMoney(o.getTotal(), c), TotalsRow.Variant.GRAND_TOTAL);
        return t;
    }

    private static String display(Object value) {
        return value == null ? "—" : String.valueOf(value);
    }

    /** How the order value splits over its lines, as one proportional bar. */
    private static Component lineShare(SalesOrderService service, SalesOrder o) {
        List<SalesOrderLine> lines = service.lines(o.getNumber());
        BigDecimal sum = lines.stream().map(SalesOrderLine::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        ArAgingBar.Variant[] tones = { ArAgingBar.Variant.INFO, ArAgingBar.Variant.SUCCESS, ArAgingBar.Variant.WARNING,
                ArAgingBar.Variant.DEFAULT };
        var content = Components.arAgingBar().header(h -> h.icon("#").title("Value by line").variant(ArAgingBar.Variant.INFO));
        return content.content(c -> {
            for (int i = 0; i < lines.size(); i++) {
                SalesOrderLine line = lines.get(i);
                int percent = sum.signum() == 0 ? 0 : line.lineTotal().multiply(BigDecimal.valueOf(100))
                        .divide(sum, 0, java.math.RoundingMode.HALF_UP).intValue();
                ArAgingBar.Variant tone = tones[i % tones.length];
                c.segment(s -> s.key(line.getDescription()).value(percent + "%").percent(percent).variant(tone));
            }
        }).footer(f -> f.left(lines.size() + " lines")).build();
    }

    /** The same split as a doughnut. */
    private static Component lineChart(SalesOrderService service, SalesOrder o) {
        List<SalesOrderLine> lines = service.lines(o.getNumber());
        return ChartJs.builder().type(ChartType.DOUGHNUT).title("Line values (" + o.getCurrency() + ")")
                .categories(lines.stream().map(SalesOrderLine::getDescription).toArray(String[]::new))
                .series(ChartJsDataset.builder().label("Value")
                        .data(lines.stream().map(SalesOrderLine::lineTotal).toArray(Number[]::new)).build())
                .height("240px").width("100%").build();
    }

    private static Component lines(SalesOrderService service, SalesOrder o) {
        List<SalesOrderLine> lines = service.lines(o.getNumber());
        KeyValueList list = Components.keyValueList();
        for (SalesOrderLine l : lines) {
            list.addItem(l.getQuantity() + " × " + l.getDescription(), UIUtils.formatMoney(l.lineTotal(), o.getCurrency()));
        }
        return list;
    }
}
