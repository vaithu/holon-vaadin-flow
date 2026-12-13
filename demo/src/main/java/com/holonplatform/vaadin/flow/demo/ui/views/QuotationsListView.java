package com.holonplatform.vaadin.flow.demo.ui.views;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.holonplatform.vaadin.flow.demo.data.entity.Quotation;
import com.holonplatform.vaadin.flow.demo.data.service.QuotationService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Quotations list: only what is specific to quotations is declared, the phone and desktop screens are the framework's. */
@PageTitle("Quotations — CRM")
@Route(value = "quotations", layout = DemoMainLayout.class)
@StyleSheet("context://crm-customers.css")
public final class QuotationsListView extends EntityListView<Quotation> {

    /** One status-to-colour declaration, used by the pill, the badge, the tag and the totals. Draft stays neutral. */
    static final Map<String, AccentColor> STATUS_TONES = Map.of(Quotation.STATUS_ACCEPTED, AccentColor.SUCCESS,
            Quotation.STATUS_SENT, AccentColor.INFO, Quotation.STATUS_REJECTED, AccentColor.ERROR,
            Quotation.STATUS_EXPIRED, AccentColor.WARNING);

    public QuotationsListView(QuotationService service) {
        super(definition(service));
    }

    /** The quotation list declaration, shared with {@link QuotationDetailView} for its master pane. */
    static EntityListBuilder<Quotation> definition(QuotationService service) {
        return Components.entityList(Quotation.class, service)
                .route(QuotationsListView.class)
                .detail(QuotationDetailView.class)
                .title("Quotations")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("CRM", IndexView.class), new BreadcrumbsItem("Quotations"))
                        .headline("Quotations", new Span(total + " total"))
                        .subtitle(new Span(summary(service)))
                        .build())
                .filter("All", null)
                .filter("Draft", QuotationService.STATUS.eq(Quotation.STATUS_DRAFT))
                .filter("Sent", QuotationService.STATUS.eq(Quotation.STATUS_SENT))
                .filter("Accepted", QuotationService.STATUS.eq(Quotation.STATUS_ACCEPTED))
                .filter("Rejected", QuotationService.STATUS.eq(Quotation.STATUS_REJECTED))
                .filter("Expired", QuotationService.STATUS.eq(Quotation.STATUS_EXPIRED))
                .stats(() -> stats(service))
                .columns("number", "customerName", "status", "issueDate", "validUntil", "owner", "total")
                .columnHeader("number", "Quote")
                .columnHeader("customerName", "Customer")
                .columnHeader("issueDate", "Issued")
                .columnHeader("validUntil", "Valid until")
                .searchPrompt("Search by quote number or customer…")
                .columnStyler(QuotationsListView::styleColumns)
                .phoneSearchPrompt("Search quotations")
                .phoneRow(q -> new PhoneRow(UIUtils.initials(q.getCustomerName()), q.getCustomerName(),
                        q.getNumber() + " · " + q.validity(), UIUtils.formatMoneyWhole(q.getTotal(), q.getCurrency()),
                        amountTone(q)))
                .masterRow(q -> new MasterRow(q.getCustomerName(),
                        q.getNumber() + " · " + q.validity(), UIUtils.formatMoney(q.getTotal(), q.getCurrency()),
                        amountTone(q), q.getStatus(), STATUS_TONES.get(q.getStatus())))
                .idOf(Quotation::getId)
                .create("New quotation", QuotationsNewView.class);
    }

    /** The amount takes the outcome colour; an offer about to expire is flagged. */
    private static AccentColor amountTone(Quotation q) {
        return q.expiresSoon() ? AccentColor.WARNING
                : Quotation.STATUS_REJECTED.equals(q.getStatus()) || Quotation.STATUS_EXPIRED.equals(q.getStatus())
                        ? AccentColor.ERROR : Quotation.STATUS_ACCEPTED.equals(q.getStatus()) ? AccentColor.SUCCESS : null;
    }

    /** CSS suffix of the status pill for an accent colour. */
    private static String pillSuffix(AccentColor tone) {
        return tone == null ? "neutral" : tone.name().toLowerCase();
    }

    private static String summary(QuotationService service) {
        return service.count("QuotationService.STATUS.eq(Quotation.STATUS_SENT)", QuotationService.STATUS.eq(Quotation.STATUS_SENT)) + " awaiting reply · "
                + service.count("QuotationService.STATUS.eq(Quotation.STATUS_DRAFT)", QuotationService.STATUS.eq(Quotation.STATUS_DRAFT)) + " drafts · "
                + service.count("QuotationService.STATUS.eq(Quotation.STATUS_ACCEPTED)", QuotationService.STATUS.eq(Quotation.STATUS_ACCEPTED)) + " won";
    }

    private static Component stats(QuotationService service) {
        long sent = service.count("QuotationService.STATUS.eq(Quotation.STATUS_SENT)", QuotationService.STATUS.eq(Quotation.STATUS_SENT));
        long accepted = service.count("QuotationService.STATUS.eq(Quotation.STATUS_ACCEPTED)", QuotationService.STATUS.eq(Quotation.STATUS_ACCEPTED));
        long rejected = service.count("QuotationService.STATUS.eq(Quotation.STATUS_REJECTED)", QuotationService.STATUS.eq(Quotation.STATUS_REJECTED));
        long drafts = service.count("QuotationService.STATUS.eq(Quotation.STATUS_DRAFT)", QuotationService.STATUS.eq(Quotation.STATUS_DRAFT));
        BigDecimal pipeline = service.totalOf(Quotation.STATUS_SENT);
        BigDecimal won = service.totalOf(Quotation.STATUS_ACCEPTED);
        long decided = accepted + rejected;
        String winRate = decided == 0 ? "—" : String.format("%d%%", Math.round(accepted * 100.0 / decided));
        return Responsive.statRow(
                tile("Open pipeline", UIUtils.formatMoneyCompact(pipeline, "EUR"), sent + " awaiting reply", null),
                tile("Won", UIUtils.formatMoneyCompact(won, "EUR"), accepted + " accepted", AccentColor.GREEN),
                tile("Win rate", winRate, decided + " decided", null),
                tile("Drafts", String.valueOf(drafts), "not sent yet", AccentColor.WARNING)).build();
    }

    private static Component tile(String label, String value, String detail, AccentColor accent) {
        var tile = Components.highlight(label, value).details(new Span(detail));
        if (accent != null) {
            tile.accentColor(accent);
        }
        return tile.build();
    }

    private static void styleColumns(List<? extends Grid.Column<Quotation>> columns) {
        columns.forEach(c -> c.setWidth("110px").setFlexGrow(1));
        col(columns, "number").ifPresent(c -> c.setWidth("120px").setFlexGrow(0));
        col(columns, "customerName").ifPresent(c -> c.setWidth("240px").setFlexGrow(2));
        col(columns, "status").ifPresent(c -> c.setWidth("120px").setFlexGrow(0).setRenderer(
                LitRenderer.<Quotation>of("<span class=\"crm-pill crm-pill--${item.c}\">${item.l}</span>")
                        .withProperty("c", q -> pillSuffix(STATUS_TONES.get(q.getStatus())))
                        .withProperty("l", Quotation::getStatus)));
        col(columns, "issueDate").ifPresent(c -> c.setRenderer(
                LitRenderer.<Quotation>of("<span class=\"crm-muted\">${item.d}</span>")
                        .withProperty("d", q -> UIUtils.formatDate(q.getIssueDate()))));
        col(columns, "validUntil").ifPresent(c -> c.setRenderer(
                LitRenderer.<Quotation>of("<span class=\"crm-muted\">${item.d}</span>")
                        .withProperty("d", q -> UIUtils.formatDate(q.getValidUntil()))));
        col(columns, "total").ifPresent(c -> c.setWidth("130px").setTextAlign(ColumnTextAlign.END).setRenderer(
                LitRenderer.<Quotation>of("<span class=\"crm-num\">${item.v}</span>")
                        .withProperty("v", q -> UIUtils.formatMoney(q.getTotal(), q.getCurrency()))));
    }

    private static Optional<? extends Grid.Column<Quotation>> col(List<? extends Grid.Column<Quotation>> columns,
            String key) {
        return columns.stream().filter(c -> key.equals(c.getKey())).findFirst();
    }
}
