package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.data.entity.Invoice;
import com.holonplatform.vaadin.flow.demo.data.service.InvoiceService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.KeyValueItem;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailConfigurator.ActionType;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import java.util.List;

/** Invoice detail: the header, the figures, the sections and the decisions are declared here; the screen is the framework's. */
@PageTitle("Invoice — Purchasing")
@Route(value = "invoice-detail", layout = DemoMainLayout.class)
public final class InvoiceDetailView extends EntityDetailView<Invoice> {

    private final InvoiceService service;

    public InvoiceDetailView(InvoiceService service) {
        this.service = service;
    }

    @Override
    protected EntityDetailBuilder<Invoice> define() {
        return Components.entityDetail(new InvoicesListView(service).define())
                .entityLookup(id -> service.findById(Long.parseLong(id)))
                .initialEntity(service::findFirst)
                .masterHeading("Invoices")
                .masterRowContent(i -> new MasterRow(i.getSupplierName(), i.getNumber() + " · " + i.dueText(),
                        UIUtils.formatMoney(i.getTotal(), i.getCurrency()),
                        i.late() ? AccentColor.ERROR : i.dueSoon() ? AccentColor.WARNING
                                : Invoice.STATUS_PAID.equals(i.getStatus()) ? AccentColor.SUCCESS : null,
                        i.getStatus(), InvoicesListView.STATUS_TONES.get(i.getStatus())))
                .breadcrumbPrefix(new BreadcrumbsItem("Purchasing", IndexView.class),
                        new BreadcrumbsItem("Invoices", InvoicesListView.class))
                .header(i -> Components.materialHeader()
                        .media(Components.avatar(i.getSupplierName()).build())
                        .headline(i.getSupplierName())
                        .subtitle(new Span(i.getNumber() + " · " + i.dueText()))
                        .tags(Components.statusBadge(i.getStatus(), statusVariant(
                                InvoicesListView.STATUS_TONES.get(i.getStatus()))))
                        .build())
                .heroStrip(i -> Components.heroStrip().variant(HeroStrip.Variant.DARK).fullWidth()
                        .cells(List.of(
                                new HeroStrip.Cell("Total", UIUtils.formatMoney(i.getTotal(), i.getCurrency()), null,
                                        false, HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Amount", UIUtils.formatMoney(i.getAmount(), i.getCurrency()), null,
                                        false, HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Due", UIUtils.formatDateShort(i.getDueDate()), null, false,
                                        i.late() ? HeroStrip.ValueVariant.ALERT : HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Status", i.dueText(), null, i.late(),
                                        i.late() ? HeroStrip.ValueVariant.ALERT : HeroStrip.ValueVariant.DEFAULT)))
                        .build())
                .panel("Supplier", i -> Components.keyValueList().asFields()
                        .addItem("Supplier", display(i.getSupplierName()))
                        .addItem("Their reference", display(i.getSupplierRef())))
                .panel("Dates", i -> {
                    KeyValueList dates = Components.keyValueList().asFields()
                            .addItem("Issued", UIUtils.formatDate(i.getIssueDate()));
                    KeyValueItem due = new KeyValueItem("Due", UIUtils.formatDate(i.getDueDate()));
                    if (i.late()) {
                        due.getValueContainer().addClassName(CssClasses.CLASS_ENTITY_DETAIL_VALUE_DANGER);
                    } else if (i.dueSoon()) {
                        due.getValueContainer().addClassName(CssClasses.CLASS_ENTITY_DETAIL_VALUE_WARNING);
                    }
                    return dates.addItem(due).addItem("Currency", display(i.getCurrency()));
                })
                .panel("Amounts", i -> {
                    KeyValueList amounts = Components.keyValueList().asFields()
                            .addItem("Amount", UIUtils.formatMoney(i.getAmount(), i.getCurrency()))
                            .addItem("Tax", i.getTaxPct() == null ? "—"
                                    : i.getTaxPct().stripTrailingZeros().toPlainString() + "%");
                    KeyValueItem total = new KeyValueItem("Total", UIUtils.formatMoney(i.getTotal(), i.getCurrency()));
                    AccentColor tone = InvoicesListView.STATUS_TONES.get(i.getStatus());
                    if (tone != null) {
                        total.getValueContainer().addClassName(CssClasses.CLASS_ENTITY_DETAIL_VALUE
                                + MobileDetail.toneOf(tone).name().toLowerCase(java.util.Locale.ROOT));
                    }
                    return amounts.addItem(total);
                })
                .panel("Notes", i -> Components.keyValueList().asFields()
                        .addItem("Note", display(i.getNotes())))
                .action(ActionType.DECISION, "Dispute", LucideIcon.TRIANGLE_ALERT, AccentColor.WARNING, service::dispute)
                .action(ActionType.DECISION, "Mark paid", LucideIcon.CHECK, AccentColor.SUCCESS, service::markPaid);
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

    private static String display(Object value) {
        return value == null ? "—" : String.valueOf(value);
    }

}
