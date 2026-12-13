package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.holonplatform.vaadin.flow.demo.data.entity.SalesInvoice;
import com.holonplatform.vaadin.flow.demo.data.service.SalesInvoiceService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Sales invoices list: what is specific to invoices is declared here, the phone and desktop screens are the framework's. */
@PageTitle("Sales invoices — CRM")
@Route(value = "sales-invoices", layout = DemoMainLayout.class)
@StyleSheet("context://crm-customers.css")
public final class SalesInvoicesListView extends EntityListView<SalesInvoice> {

    /** One status-to-colour declaration, used by the pill, the badge and the amounts. Draft stays neutral. */
    static final Map<String, AccentColor> STATUS_TONES = Map.of(SalesInvoice.STATUS_PAID, AccentColor.SUCCESS,
            SalesInvoice.STATUS_SENT, AccentColor.INFO, SalesInvoice.STATUS_OVERDUE, AccentColor.ERROR);

    public SalesInvoicesListView(SalesInvoiceService service) {
        super(definition(service));
    }

    /** The invoice list declaration, shared with the detail and the form. */
    static EntityListBuilder<SalesInvoice> definition(SalesInvoiceService service) {
        return Components.entityList(SalesInvoice.class, service)
                .route(SalesInvoicesListView.class)
                .detail(SalesInvoiceDetailView.class)
                .title("Sales invoices")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("CRM", IndexView.class), new BreadcrumbsItem("Sales invoices"))
                        .headline("Sales invoices", new Span(total + " total"))
                        .subtitle(new Span(summary(service)))
                        .build())
                .filter("All", null)
                .filter("Draft", SalesInvoiceService.STATUS.eq(SalesInvoice.STATUS_DRAFT))
                .filter("Sent", SalesInvoiceService.STATUS.eq(SalesInvoice.STATUS_SENT))
                .filter("Overdue", SalesInvoiceService.STATUS.eq(SalesInvoice.STATUS_OVERDUE))
                .filter("Paid", SalesInvoiceService.STATUS.eq(SalesInvoice.STATUS_PAID))
                .stats(() -> stats(service))
                .columns("number", "customerName", "country", "status", "issueDate", "dueDate", "total")
                .columnHeader("number", "Invoice")
                .columnHeader("customerName", "Customer")
                .columnHeader("issueDate", "Issued")
                .columnHeader("dueDate", "Due")
                .searchPrompt("Search by invoice number or customer…")
                .columnStyler(SalesInvoicesListView::styleColumns)
                .phoneSearchPrompt("Search invoices")
                .phoneRow(i -> new PhoneRow(UIUtils.initials(i.getCustomerName()), i.getCustomerName(),
                        i.getNumber() + " · " + i.dueText(), UIUtils.formatMoneyWhole(i.getTotal(), i.getCurrency()),
                        STATUS_TONES.get(i.getStatus())))
                .masterRow(i -> new MasterRow(i.getCustomerName(), i.getNumber() + " · " + i.dueText(),
                        UIUtils.formatMoney(i.getTotal(), i.getCurrency()), STATUS_TONES.get(i.getStatus()),
                        i.getStatus(), STATUS_TONES.get(i.getStatus())))
                .idOf(SalesInvoice::getId)
                .create("New invoice", SalesInvoicesNewView.class);
    }

    private static String summary(SalesInvoiceService service) {
        return service.count("SalesInvoiceService.STATUS.eq(SalesInvoice.STATUS_SENT)", SalesInvoiceService.STATUS.eq(SalesInvoice.STATUS_SENT)) + " awaiting payment · "
                + service.count("SalesInvoiceService.STATUS.eq(SalesInvoice.STATUS_OVERDUE)", SalesInvoiceService.STATUS.eq(SalesInvoice.STATUS_OVERDUE)) + " overdue · "
                + service.count("SalesInvoiceService.STATUS.eq(SalesInvoice.STATUS_DRAFT)", SalesInvoiceService.STATUS.eq(SalesInvoice.STATUS_DRAFT)) + " drafts";
    }

    private static Component stats(SalesInvoiceService service) {
        return Responsive.statRow(
                tile("India · open", UIUtils.formatMoneyCompact(service.totalOf(SalesInvoice.STATUS_SENT, "IN"), "INR"),
                        "sent, not yet due", null),
                tile("Germany · overdue",
                        UIUtils.formatMoneyCompact(service.totalOf(SalesInvoice.STATUS_OVERDUE, "DE"), "EUR"),
                        "past the due date", AccentColor.ERROR),
                tile("US · open", UIUtils.formatMoneyCompact(service.totalOf(SalesInvoice.STATUS_SENT, "US"), "USD"),
                        "sent, not yet due", null),
                tile("Drafts", String.valueOf(service.count("SalesInvoiceService.STATUS.eq(SalesInvoice.STATUS_DRAFT)", SalesInvoiceService.STATUS.eq(SalesInvoice.STATUS_DRAFT))),
                        "not sent yet", AccentColor.WARNING)).build();
    }

    private static Component tile(String label, String value, String detail, AccentColor accent) {
        var tile = Components.highlight(label, value).details(new Span(detail));
        if (accent != null) {
            tile.accentColor(accent);
        }
        return tile.build();
    }

    private static String pillSuffix(AccentColor tone) {
        return tone == null ? "neutral" : tone.name().toLowerCase();
    }

    private static void styleColumns(List<? extends Grid.Column<SalesInvoice>> columns) {
        columns.forEach(c -> c.setWidth("110px").setFlexGrow(1));
        col(columns, "number").ifPresent(c -> c.setWidth("140px").setFlexGrow(0));
        col(columns, "customerName").ifPresent(c -> c.setWidth("240px").setFlexGrow(2));
        col(columns, "country").ifPresent(c -> c.setWidth("90px").setFlexGrow(0));
        col(columns, "status").ifPresent(c -> c.setWidth("120px").setFlexGrow(0).setRenderer(
                LitRenderer.<SalesInvoice>of("<span class=\"crm-pill crm-pill--${item.c}\">${item.l}</span>")
                        .withProperty("c", i -> pillSuffix(STATUS_TONES.get(i.getStatus())))
                        .withProperty("l", SalesInvoice::getStatus)));
        col(columns, "issueDate").ifPresent(c -> c.setRenderer(
                LitRenderer.<SalesInvoice>of("<span class=\"crm-muted\">${item.d}</span>")
                        .withProperty("d", i -> UIUtils.formatDate(i.getIssueDate()))));
        col(columns, "dueDate").ifPresent(c -> c.setRenderer(
                LitRenderer.<SalesInvoice>of("<span class=\"crm-muted\">${item.d}</span>")
                        .withProperty("d", i -> UIUtils.formatDate(i.getDueDate()))));
        col(columns, "total").ifPresent(c -> c.setWidth("140px").setTextAlign(ColumnTextAlign.END).setRenderer(
                LitRenderer.<SalesInvoice>of("<span class=\"crm-num\">${item.v}</span>")
                        .withProperty("v", i -> UIUtils.formatMoney(i.getTotal(), i.getCurrency()))));
    }

    private static Optional<? extends Grid.Column<SalesInvoice>> col(
            List<? extends Grid.Column<SalesInvoice>> columns, String key) {
        return columns.stream().filter(c -> key.equals(c.getKey())).findFirst();
    }
}
