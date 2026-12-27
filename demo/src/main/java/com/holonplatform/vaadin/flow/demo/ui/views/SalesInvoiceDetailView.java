package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.builders.DesktopDetailPresentation;

import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.DocumentLine;
import com.holonplatform.vaadin.flow.demo.data.entity.SalesInvoice;
import com.holonplatform.vaadin.flow.demo.data.service.DocumentLineService;
import com.holonplatform.vaadin.flow.demo.data.service.SalesInvoiceService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.KeyValueItem;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Sales invoice detail: header, figures and terms are declared here; the line items are a tab. */
@PageTitle("Sales invoice — CRM")
@Route(value = "sales-invoice-detail", layout = DemoMainLayout.class)
public final class SalesInvoiceDetailView extends EntityDetailView<SalesInvoice> {

    private final SalesInvoiceService service;
    private final DocumentLineService lines;

    public SalesInvoiceDetailView(SalesInvoiceService service, DocumentLineService lines) {
        this.service = service;
        this.lines = lines;
    }

    @Override
    protected EntityDetailBuilder<SalesInvoice> define() {
        return Components.entityDetail(new SalesInvoicesListView(service).define())
                .entityLookup(id -> service.findById(Long.parseLong(id)))
                .initialEntity(service::findFirst)
                .masterHeading("Sales invoices")
                .masterRowContent(i -> new MasterRow(i.getCustomerName(), i.getNumber() + " · " + i.dueText(),
                        UIUtils.formatMoney(i.getTotal(), i.getCurrency()),
                        SalesInvoicesListView.STATUS_TONES.get(i.getStatus()), i.getStatus(),
                        SalesInvoicesListView.STATUS_TONES.get(i.getStatus())))
                .breadcrumbPrefix(new BreadcrumbsItem("CRM", IndexView.class),
                        new BreadcrumbsItem("Sales invoices", SalesInvoicesListView.class))
                .header(i -> Components.materialHeader()
                        .media(Components.avatar(i.getCustomerName()).build())
                        .headline(i.getCustomerName())
                        .subtitle(new Span(i.getNumber() + " · " + i.dueText()))
                        .tags(Components.statusBadge(i.getStatus(),
                                statusVariant(SalesInvoicesListView.STATUS_TONES.get(i.getStatus()))))
                        .build())
                .heroStrip(i -> Components.heroStrip()
                        .variant(i.late() ? HeroStrip.Variant.DANGER : HeroStrip.Variant.DARK)
                        .fullWidth()
                        .cells(List.of(
                                new HeroStrip.Cell("Total", UIUtils.formatMoney(i.getTotal(), i.getCurrency()), null,
                                        false, HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Tax", UIUtils.formatMoney(i.getTax(), i.getCurrency()), null,
                                        false, HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Items", String.valueOf(i.getItemCount()), null, false,
                                        HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Due", i.dueText(), null, i.late(),
                                        i.late() ? HeroStrip.ValueVariant.ALERT
                                                : HeroStrip.ValueVariant.DEFAULT)))
                        .build())
                .panel("Customer", i -> Components.keyValueList().asFields()
                        .addItem("Customer", display(i.getCustomerName()))
                        .addItem("Country", display(i.getCountry()))
                        .addItem("Place of supply", display(i.getPlaceOfSupply()))
                        .addItem("PO number", display(i.getPoNumber())))
                .panel("Terms", i -> {
                    KeyValueList terms = Components.keyValueList().asFields()
                            .addItem("Issued", UIUtils.formatDate(i.getIssueDate()));
                    KeyValueItem due = new KeyValueItem("Due", UIUtils.formatDate(i.getDueDate()));
                    if (i.late()) {
                        due.getValueContainer().addClassName(CssClasses.CLASS_ENTITY_DETAIL_VALUE_WARNING);
                    }
                    return terms.addItem(due)
                            .addItem("Payment terms", display(i.getPaymentTerms()))
                            .addItem("Currency", display(i.getCurrency()));
                })
                .panel("Totals", i -> Components.keyValueList().asFields()
                        .addItem("Gross", UIUtils.formatMoney(i.getGross(), i.getCurrency()))
                        .addItem("Discount", UIUtils.formatMoney(i.getDiscount(), i.getCurrency()))
                        .addItem("Tax", UIUtils.formatMoney(i.getTax(), i.getCurrency()))
                        .addItem("Total", UIUtils.formatMoney(i.getTotal(), i.getCurrency())))
                .panel("Notes", i -> Components.keyValueList().asFields()
                        .addItem("Note", display(i.getNotes())))
                .tab("Line items", i -> lines.viewer(DocumentLineService.context(DocumentLine.INVOICE,
                        i.getCountry(), i.getPlaceOfSupply(), i.getCustomerName(), i.getIssueDate()),
                        service.lines(i.getNumber())))
                .on(DesktopDetailPresentation.<SalesInvoice>builder().iconAction(LucideIcon.PRINTER, "Print", i -> UI.getCurrent().getPage().executeJs("window.print()")).build());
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
