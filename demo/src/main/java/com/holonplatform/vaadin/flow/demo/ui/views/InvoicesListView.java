package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.holonplatform.vaadin.flow.demo.data.entity.Invoice;
import com.holonplatform.vaadin.flow.demo.data.service.InvoiceService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Invoices list: only what is specific to invoices is declared, the phone and desktop screens are the framework's. */
@PageTitle("Invoices — Purchasing")
@Route(value = "invoices", layout = DemoMainLayout.class)
@StyleSheet("context://crm-customers.css")
public final class InvoicesListView extends EntityListView<Invoice> {

    /** One status-to-colour declaration, used by the pill, the badge, the tag and the totals. Draft stays neutral. */
    static final Map<String, AccentColor> STATUS_TONES = Map.of(Invoice.STATUS_PAID, AccentColor.SUCCESS,
            Invoice.STATUS_OPEN, AccentColor.INFO, Invoice.STATUS_OVERDUE, AccentColor.ERROR,
            Invoice.STATUS_DISPUTED, AccentColor.WARNING);

    private final InvoiceService service;

    public InvoicesListView(InvoiceService service) {
        this.service = service;
    }

    /** The invoice list declaration, shared with {@link InvoiceDetailView} for its master pane. */
    @Override
    protected EntityListBuilder<Invoice> define() {
        return Components.entityList(Invoice.class)
                .rows(service::fetch)
                .count(service::count)
                .positionOf(service::positionOf)
                .route(InvoicesListView.class)
                .detail(InvoiceDetailView.class)
                .title("Invoices")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("Purchasing", IndexView.class), new BreadcrumbsItem("Invoices"))
                        .headline("Invoices", new Span(total + " total"))
                        .subtitle(new Span(summary(service)))
                        .build())
                .chips("All", null)
                .chips("Draft", InvoiceService.STATUS.eq(Invoice.STATUS_DRAFT))
                .chips("Open", InvoiceService.STATUS.eq(Invoice.STATUS_OPEN))
                .chips("Overdue", InvoiceService.STATUS.eq(Invoice.STATUS_OVERDUE))
                .chips("Disputed", InvoiceService.STATUS.eq(Invoice.STATUS_DISPUTED))
                .chips("Paid", InvoiceService.STATUS.eq(Invoice.STATUS_PAID))
                .on(DesktopListPresentation.<Invoice>builder()
                    .stats(() -> stats(service))
                    .columns("number", "supplierName", "status", "issueDate", "dueDate", "total")
                    .columnHeader("number", "Invoice")
                    .columnHeader("supplierName", "Supplier")
                    .columnHeader("issueDate", "Issued")
                    .columnHeader("dueDate", "Due")
                    .columnStyler(InvoicesListView::styleColumns)
                .build())

                .searchPrompt("Search by invoice number or supplier…")

                .on(PhoneListPresentation.<Invoice>builder()
                    .row(i -> new PhoneRow(UIUtils.initials(i.getSupplierName()), i.getSupplierName(),
                        i.getNumber() + " · " + i.dueText(), UIUtils.formatMoneyWhole(i.getTotal(), i.getCurrency()),
                        amountTone(i), i.getStatus(), STATUS_TONES.get(i.getStatus())))
                .build())

                .idOf(Invoice::getId)
                .create("New invoice", InvoicesNewView.class);
    }

    /** A late invoice is flagged, one due within a week is a warning, a paid one reads as good. */
    private static AccentColor amountTone(Invoice i) {
        return i.late() ? AccentColor.ERROR : i.dueSoon() ? AccentColor.WARNING
                : Invoice.STATUS_PAID.equals(i.getStatus()) ? AccentColor.SUCCESS : null;
    }

    /** CSS suffix of the status pill for an accent colour. */
    private static String pillSuffix(AccentColor tone) {
        return tone == null ? "neutral" : tone.name().toLowerCase();
    }

    private static String summary(InvoiceService service) {
        var counts = service.statusCounts();
        return counts.of(Invoice.STATUS_OPEN) + " open · "
                + counts.of(Invoice.STATUS_OVERDUE) + " overdue · "
                + counts.of(Invoice.STATUS_DISPUTED) + " disputed";
    }

    private static Component stats(InvoiceService service) {
        BigDecimal open = service.totalOf(Invoice.STATUS_OPEN);
        BigDecimal overdue = service.totalOf(Invoice.STATUS_OVERDUE);
        BigDecimal disputed = service.totalOf(Invoice.STATUS_DISPUTED);
        BigDecimal paid = service.totalOf(Invoice.STATUS_PAID);
        var counts = service.statusCounts();
        return Responsive.statRow(
                tile("Open", UIUtils.formatMoneyCompact(open, "EUR"),
                        counts.of(Invoice.STATUS_OPEN) + " to pay", null),
                tile("Overdue", UIUtils.formatMoneyCompact(overdue, "EUR"),
                        counts.of(Invoice.STATUS_OVERDUE) + " late", AccentColor.WARNING),
                tile("Disputed", UIUtils.formatMoneyCompact(disputed, "EUR"), "held back", null),
                tile("Paid", UIUtils.formatMoneyCompact(paid, "EUR"),
                        counts.of(Invoice.STATUS_PAID) + " settled", AccentColor.GREEN))
                .build();
    }

    private static Component tile(String label, String value, String detail, AccentColor accent) {
        var tile = Components.highlight(label, value).details(new Span(detail));
        if (accent != null) {
            tile.accentColor(accent);
        }
        return tile.build();
    }

    private static void styleColumns(List<? extends Grid.Column<Invoice>> columns) {
        columns.forEach(c -> c.setWidth("110px").setFlexGrow(1));
        col(columns, "number").ifPresent(c -> c.setWidth("130px").setFlexGrow(0));
        col(columns, "supplierName").ifPresent(c -> c.setWidth("240px").setFlexGrow(2));
        col(columns, "status").ifPresent(c -> c.setWidth("120px").setFlexGrow(0).setRenderer(
                LitRenderer.<Invoice>of("<span class=\"" + CssClasses.CLASS_CRM_PILL + " "
                        + CssClasses.CLASS_CRM_PILL_PREFIX + "${item.c}\">${item.l}</span>")
                        .withProperty("c", i -> pillSuffix(STATUS_TONES.get(i.getStatus())))
                        .withProperty("l", Invoice::getStatus)));
        col(columns, "issueDate").ifPresent(c -> c.setRenderer(
                LitRenderer.<Invoice>of("<span class=\"" + CssClasses.CLASS_CRM_MUTED + "\">${item.d}</span>")
                        .withProperty("d", i -> UIUtils.formatDate(i.getIssueDate()))));
        col(columns, "dueDate").ifPresent(c -> c.setRenderer(
                LitRenderer.<Invoice>of("<span class=\"" + CssClasses.CLASS_CRM_MUTED + "\">${item.d}</span>")
                        .withProperty("d", i -> UIUtils.formatDate(i.getDueDate()))));
        col(columns, "total").ifPresent(c -> c.setWidth("130px").setTextAlign(ColumnTextAlign.END).setRenderer(
                LitRenderer.<Invoice>of("<span class=\"" + CssClasses.CLASS_CRM_NUM + "\">${item.v}</span>")
                        .withProperty("v", i -> UIUtils.formatMoney(i.getTotal(), i.getCurrency()))));
    }

    private static Optional<? extends Grid.Column<Invoice>> col(List<? extends Grid.Column<Invoice>> columns,
            String key) {
        return columns.stream().filter(c -> key.equals(c.getKey())).findFirst();
    }
}
