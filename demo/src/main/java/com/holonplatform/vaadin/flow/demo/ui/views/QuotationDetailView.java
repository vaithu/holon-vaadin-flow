package com.holonplatform.vaadin.flow.demo.ui.views;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.DocumentLine;
import com.holonplatform.vaadin.flow.demo.data.entity.Quotation;
import com.holonplatform.vaadin.flow.demo.data.entity.QuotationLine;
import com.holonplatform.vaadin.flow.demo.data.service.DocumentLineService;
import com.holonplatform.vaadin.flow.demo.data.service.QuotationService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.KeyValueItem;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * Quotation detail: the header, the figures and the commercial terms are declared here; the line items and the
 * activity are your own components in tabs. The phone flow and the desktop split are the framework's.
 */
@PageTitle("Quotation — CRM")
@Route(value = "quotation-detail", layout = DemoMainLayout.class)
public final class QuotationDetailView extends EntityDetailView<Quotation> {

    public QuotationDetailView(QuotationService service, DocumentLineService documentLines) {
        super(definition(service, documentLines));
    }

    static EntityDetailBuilder<Quotation> definition(QuotationService service, DocumentLineService documentLines) {
        return Components.entityDetail(QuotationsListView.definition(service))
                .lookup(id -> service.findById(Long.parseLong(id)))
                .initial(service::findFirst)
                .breadcrumb(new BreadcrumbsItem("CRM", IndexView.class),
                        new BreadcrumbsItem("Quotations", QuotationsListView.class))
                .header(q -> Components.materialHeader()
                        .media(Components.avatar(q.getCustomerName()).build())
                        .headline(q.getCustomerName())
                        .subtitle(new Span(q.getNumber() + " · valid until "
                                + UIUtils.formatDateShort(q.getValidUntil())))
                        .tags(Components.statusBadge(q.getStatus(), statusVariant(
                                QuotationsListView.STATUS_TONES.get(q.getStatus()))))
                        .trailing()
                        .build())
                .hero(q -> Components.heroStrip().variant(HeroStrip.Variant.DARK).fullWidth()
                        .cells(List.of(
                                new HeroStrip.Cell("Total", UIUtils.formatMoney(q.getTotal(), q.getCurrency()), null, false,
                                        HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Items", String.valueOf(q.getItemCount()), null, false,
                                        HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Discount", pct(q.getDiscountPct()), null, false,
                                        HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Valid for",
                                        q.daysLeft() < 0 ? "Expired" : q.daysLeft() + " days", null, q.expiresSoon(),
                                        q.expiresSoon() || q.daysLeft() < 0 ? HeroStrip.ValueVariant.ALERT
                                                : HeroStrip.ValueVariant.DEFAULT)))
                        .build())
                .panel("Customer", q -> Components.keyValueList().asFields()
                        .addItem("Customer", display(q.getCustomerName()))
                        .addItem("Contact", display(q.getContact()))
                        .addItem("Email", display(q.getEmail()))
                        .addItem("Account owner", display(q.getOwner())))
                .panel("Terms", q -> {
                    KeyValueList terms = Components.keyValueList().asFields()
                            .addItem("Issued", UIUtils.formatDate(q.getIssueDate()));
                    KeyValueItem validUntil = new KeyValueItem("Valid until", UIUtils.formatDate(q.getValidUntil()));
                    if (q.daysLeft() < 0 || q.expiresSoon()) {
                        validUntil.getValueContainer().addClassName("entity-detail__value--warning");
                    }
                    return terms.addItem(validUntil)
                            .addItem("Payment terms", display(q.getPaymentTerms()))
                            .addItem("Currency", display(q.getCurrency()));
                })
                .panel("Totals", q -> {
                    KeyValueList totals = Components.keyValueList().asFields()
                            .addItem("Subtotal", UIUtils.formatMoney(q.getSubtotal(), q.getCurrency()))
                            .addItem("Discount", pct(q.getDiscountPct()))
                            .addItem("Tax", pct(q.getTaxPct()));
                    KeyValueItem total = new KeyValueItem("Total", UIUtils.formatMoney(q.getTotal(), q.getCurrency()));
                    AccentColor tone = QuotationsListView.STATUS_TONES.get(q.getStatus());
                    if (tone != null) {
                        total.getValueContainer().addClassName("entity-detail__value--"
                                + MobileDetail.toneOf(tone).name().toLowerCase(java.util.Locale.ROOT));
                    }
                    return totals.addItem(total);
                })
                .panel("Notes", q -> Components.keyValueList().asFields()
                        .addItem("Internal note", display(q.getNotes())))
                // tabs with your own content: the first tab is the overview above
                .tab("Line items", q -> lineItems(service, documentLines, q))
                .tab("Activity", QuotationDetailView::activity)
                .tile(VaadinIcon.PAPERPLANE, "Send",
                        q -> Quotation.STATUS_DRAFT.equals(q.getStatus()), q -> send(service, q))
                .tile(VaadinIcon.COPY, "Duplicate", q -> duplicate(service, q))
                .iconAction(VaadinIcon.PRINT, "Print", q -> UI.getCurrent().getPage().executeJs("window.print()"))
                .action("Duplicate", VaadinIcon.COPY, q -> duplicate(service, q))
                .primaryAction("Send", VaadinIcon.PAPERPLANE,
                        q -> Quotation.STATUS_DRAFT.equals(q.getStatus()), q -> send(service, q));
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

    private static void send(QuotationService service, Quotation q) {
        if (service.send(q)) {
            Notification.show("Quotation " + q.getNumber() + " sent");
            UI.getCurrent().getPage().reload();
        } else {
            Notification.show("Only a draft can be sent");
        }
    }

    private static void duplicate(QuotationService service, Quotation q) {
        Quotation copy = service.duplicate(q);
        Notification.show("Created draft " + copy.getNumber());
        UI.getCurrent().navigate("quotation-detail",
                QueryParameters.simple(Map.of("id", String.valueOf(copy.getId()))));
    }

    private static String pct(BigDecimal value) {
        return value == null ? "—" : value.stripTrailingZeros().toPlainString() + "%";
    }

    private static String display(Object value) {
        return value == null ? "—" : String.valueOf(value);
    }

    private static Component lineItems(QuotationService service, DocumentLineService documentLines, Quotation q) {
        List<DocumentLine> stored = service.documentLines(q.getNumber());
        if (!stored.isEmpty()) {
            return documentLines.viewer(DocumentLineService.context(DocumentLine.QUOTATION, q.getCountry(),
                    q.getPlaceOfSupply(), q.getCustomerName(), q.getIssueDate()), stored);
        }
        List<QuotationLine> lines = service.lines(q.getNumber());
        KeyValueList list = Components.keyValueList();
        for (QuotationLine l : lines) {
            String discount = l.getDiscountPct() != null && l.getDiscountPct().signum() > 0
                    ? " (−" + pct(l.getDiscountPct()) + ")" : "";
            list.addItem(l.getQuantity() + " × " + l.getDescription() + discount,
                    UIUtils.formatMoney(l.lineTotal(), q.getCurrency()));
        }
        BigDecimal sum = lines.stream().map(QuotationLine::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        list.addItem("Subtotal", UIUtils.formatMoney(sum, q.getCurrency()));
        return list;
    }

    private static Component activity(Quotation q) {
        KeyValueList list = Components.keyValueList();
        list.addItem("Created", UIUtils.formatDate(q.getIssueDate()) + " by " + q.getOwner());
        if (!Quotation.STATUS_DRAFT.equals(q.getStatus())) {
            list.addItem("Sent to " + q.getContact(), UIUtils.formatDate(q.getIssueDate()));
        }
        list.addItem("Last activity", UIUtils.ago(q.getLastActivity()));
        list.addItem("Status", q.getStatus());
        return list;
    }
}
