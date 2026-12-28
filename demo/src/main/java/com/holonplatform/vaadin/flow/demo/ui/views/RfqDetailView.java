package com.holonplatform.vaadin.flow.demo.ui.views;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.RequestForQuotation;
import com.holonplatform.vaadin.flow.demo.data.service.RfqService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.iyensoft.vaadin.flow.components.KeyValueItem;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** RFQ detail: Overview (hero and panels) and Activity tabs; Edit opens the shared form. */
@PageTitle("RFQ")
@Route(value = "rfq-detail", layout = DemoMainLayout.class)
public final class RfqDetailView extends EntityDetailView<RequestForQuotation> {

    private final RfqService service;

    public RfqDetailView(RfqService service) {
        this.service = service;
    }

    @Override
    protected EntityDetailBuilder<RequestForQuotation> define() {
        return Components.entityDetail(new RfqListView(service).define())
                .entityLookup(id -> service.findById(Long.parseLong(id)))
                .initialEntity(service::findFirst)
                .masterHeading("Requests for quotation")
                .masterRowContent(r -> new MasterRow(r.getTitle(),
                        r.getNumber() + " · " + r.getSupplierName(), null, null, r.getStatus(),
                        RfqListView.STATUS_TONES.get(r.getStatus())))
                .breadcrumbPrefix(new BreadcrumbsItem("Purchasing", IndexView.class),
                        new BreadcrumbsItem("RFQ", RfqListView.class))
                .header(r -> Components.materialHeader()
                        .media(Components.avatar(r.getSupplierName()).build())
                        .headline(r.getTitle())
                        .subtitle(new Span(r.getNumber() + " · respond by "
                                + UIUtils.formatDateShort(r.getResponseDeadline())))
                        .tags(Components.statusBadge(r.getStatus(),
                                badge(RfqListView.STATUS_TONES.get(r.getStatus()))))
                        .build())
                .heroStrip(RfqDetailView::hero)
                .panel("Request", r -> Components.keyValueList().asFields()
                        .addItem("Number", display(r.getNumber()))
                        .addItem("Owner", display(r.getOwner()))
                        .addItem(KeyValueItem.of("Title", display(r.getTitle())).setWide(true))
                        .addItem(KeyValueItem.of("Notes", display(r.getNotes())).setWide(true)))
                .panel("Supplier", r -> Components.keyValueList().asFields()
                        .addItem("Supplier", display(r.getSupplierName()))
                        .addItem("Contact", display(r.getContact()))
                        .addItem(KeyValueItem.of("Email", email(r.getEmail())).setWide(true)))
                .overviewTabLabel("Overview")
                .tab("Activity", RfqDetailView::activity)
                .editFormDefinition(new RfqFormView(service).defineShared());
    }

    private static HeroStrip hero(RequestForQuotation r) {
        long days = r.getResponseDeadline() == null ? 0
                : ChronoUnit.DAYS.between(LocalDate.now(), r.getResponseDeadline());
        return Components.heroStrip().variant(HeroStrip.Variant.DARK).fullWidth()
                .cells(List.of(
                        new HeroStrip.Cell("Budget", UIUtils.formatMoney(r.getBudget(), r.getCurrency()), null, false,
                                HeroStrip.ValueVariant.DEFAULT),
                        new HeroStrip.Cell("Status", r.getStatus(), null, false, HeroStrip.ValueVariant.DEFAULT),
                        new HeroStrip.Cell("Respond by", UIUtils.formatDateShort(r.getResponseDeadline()), null, false,
                                HeroStrip.ValueVariant.DEFAULT),
                        new HeroStrip.Cell("Time left", days < 0 ? "Overdue" : days + " days", null, false,
                                HeroStrip.ValueVariant.DEFAULT)))
                .build();
    }

    private static KeyValueList activity(RequestForQuotation r) {
        return Components.keyValueList().asFields()
                .addItem("Owner", display(r.getOwner()))
                .addItem("Status", display(r.getStatus()))
                .addItem("Response deadline", UIUtils.formatDate(r.getResponseDeadline()));
    }

    private static StatusBadge.Variant badge(AccentColor tone) {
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

    private static Component email(String value) {
        if (value == null || value.isBlank()) {
            return new Span("—");
        }
        return new Anchor("mailto:" + value, value);
    }

    private static String display(Object value) {
        return value == null ? "—" : String.valueOf(value);
    }
}
