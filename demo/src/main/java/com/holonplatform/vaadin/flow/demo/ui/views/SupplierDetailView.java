package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.builders.PhoneDetailPresentation;

import com.holonplatform.vaadin.flow.demo.data.entity.Supplier;
import com.holonplatform.vaadin.flow.demo.data.service.SupplierService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.KeyValueItem;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.StatusBadge;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailConfigurator.ActionType;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.UI;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import java.util.List;

/** Supplier detail: the header, the figures and the sections are declared here; the screen is the framework's. */
@PageTitle("Supplier — Purchasing")
@Route(value = "supplier-detail", layout = DemoMainLayout.class)
public final class SupplierDetailView extends EntityDetailView<Supplier> {

    private final SupplierService service;

    public SupplierDetailView(SupplierService service) {
        this.service = service;
    }

    @Override
    protected EntityDetailBuilder<Supplier> define() {
        return Components.entityDetail(new SuppliersListView(service).define())
                .entityLookup(id -> service.findById(Long.parseLong(id)))
                .initialEntity(service::findFirst)
                .masterHeading("Suppliers")
                .masterRowContent(s -> new MasterRow(s.getName(), s.getNumber() + " · " + s.getCategory(),
                        s.getPaymentTerms(), null, s.getStatus(), SuppliersListView.STATUS_TONES.get(s.getStatus())))
                .breadcrumbPrefix(new BreadcrumbsItem("Purchasing", IndexView.class),
                        new BreadcrumbsItem("Suppliers", SuppliersListView.class))
                .header(s -> Components.materialHeader()
                        .media(Components.avatar(s.getName()).build())
                        .headline(s.getName())
                        .subtitle(new Span(s.getNumber() + " · " + s.location()))
                        .tags(Components.statusBadge(s.getCategory()),
                                Components.statusBadge(s.getStatus(), statusVariant(
                                        SuppliersListView.STATUS_TONES.get(s.getStatus()))))
                        .build())
                .heroStrip(s -> Components.heroStrip().variant(HeroStrip.Variant.DARK).fullWidth()
                        .cells(List.of(
                                new HeroStrip.Cell("Status", s.getStatus(), null, false,
                                        s.blocked() ? HeroStrip.ValueVariant.ALERT : HeroStrip.ValueVariant.OK),
                                new HeroStrip.Cell("Category", s.getCategory(), null, false,
                                        HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Payment terms", s.getPaymentTerms(), null, false,
                                        HeroStrip.ValueVariant.DEFAULT),
                                new HeroStrip.Cell("Last activity", UIUtils.ago(s.getLastActivity()), null, false,
                                        HeroStrip.ValueVariant.DEFAULT)))
                        .build())
                .panel("Company", s -> {
                    KeyValueList company = Components.keyValueList().asFields()
                            .addItem("Name", display(s.getName()))
                            .addItem("Category", display(s.getCategory()));
                    KeyValueItem status = new KeyValueItem("Status", display(s.getStatus()));
                    AccentColor statusTone = SuppliersListView.STATUS_TONES.get(s.getStatus());
                    if (statusTone != null) {
                        status.getValueContainer().addClassName(CssClasses.CLASS_ENTITY_DETAIL_VALUE
                                + MobileDetail.toneOf(statusTone).name().toLowerCase(java.util.Locale.ROOT));
                    }
                    return company.addItem(status);
                })
                .panel("Contact", s -> Components.keyValueList().asFields()
                        .addItem("Contact", display(s.getContact()))
                        .addItem("Email", display(s.getEmail()))
                        .addItem("Location", display(s.location())))
                .panel("Terms", s -> {
                    KeyValueList terms = Components.keyValueList().asFields()
                            .addItem("Payment terms", display(s.getPaymentTerms()));
                    KeyValueItem orders = new KeyValueItem("Orders", s.blocked() ? "Not allowed" : "Allowed");
                    if (s.blocked()) {
                        orders.getValueContainer().addClassName(CssClasses.CLASS_ENTITY_DETAIL_VALUE_DANGER);
                    }
                    return terms.addItem(orders);
                })
                // the ellipsis menu of the header (and of the phone top bar): the same entries as the table's actions column
                .action(ActionType.MENU, "Put on hold", LucideIcon.PAUSE, Supplier::active, service::putOnHold)
                .action(ActionType.MENU, "Reactivate", LucideIcon.PLAY, s -> s.onHold() || s.blocked(),
                        service::reactivate)
                .action(ActionType.DESTRUCTIVE_MENU, "Block", LucideIcon.BAN, s -> !s.blocked(), service::block)
                .on(PhoneDetailPresentation.<Supplier>builder().tile(LucideIcon.FILE_TEXT, "New invoice", s -> UI.getCurrent().navigate(InvoicesNewView.class)).build())
                .action(ActionType.PRIMARY, "New invoice", LucideIcon.FILE_TEXT,
                        s -> UI.getCurrent().navigate(InvoicesNewView.class));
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
