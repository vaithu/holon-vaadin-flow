package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.holonplatform.vaadin.flow.demo.data.entity.Supplier;
import com.holonplatform.vaadin.flow.demo.data.service.SupplierService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.grid.Grid;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/** Suppliers list: only what is specific to suppliers is declared, the phone and desktop screens are the framework's. */
@PageTitle("Suppliers — Purchasing")
@Route(value = "suppliers", layout = DemoMainLayout.class)
@StyleSheet("context://crm-customers.css")
public final class SuppliersListView extends EntityListView<Supplier> {

    /** One status-to-colour declaration, used by the pill, the badge and the tag. */
    static final Map<String, AccentColor> STATUS_TONES = Map.of(Supplier.STATUS_ACTIVE, AccentColor.SUCCESS,
            Supplier.STATUS_PENDING, AccentColor.INFO, Supplier.STATUS_ON_HOLD, AccentColor.WARNING,
            Supplier.STATUS_BLOCKED, AccentColor.ERROR);

    public SuppliersListView(SupplierService service) {
        super(definition(service));
    }

    /** The supplier list declaration, shared with {@link SupplierDetailView} for its master pane. */
    static EntityListBuilder<Supplier> definition(SupplierService service) {
        return Components.entityList(Supplier.class, service)
                .route(SuppliersListView.class)
                .detail(SupplierDetailView.class)
                .title("Suppliers")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("Purchasing", IndexView.class), new BreadcrumbsItem("Suppliers"))
                        .headline("Suppliers", new Span(total + " total"))
                        .subtitle(new Span(summary(service)))
                        .build())
                .filter("All", null)
                .filter("Active", SupplierService.STATUS.eq(Supplier.STATUS_ACTIVE))
                .filter("Pending", SupplierService.STATUS.eq(Supplier.STATUS_PENDING))
                .filter("On hold", SupplierService.STATUS.eq(Supplier.STATUS_ON_HOLD))
                .filter("Blocked", SupplierService.STATUS.eq(Supplier.STATUS_BLOCKED))
                .stats(() -> stats(service))
                .columns("number", "name", "category", "city", "paymentTerms", "status")
                .columnHeader("number", "No.")
                .columnHeader("name", "Supplier")
                .columnHeader("paymentTerms", "Terms")
                .searchPrompt("Search by name, number or category…")
                .columnStyler(SuppliersListView::styleColumns)
                .phoneSearchPrompt("Search suppliers")
                .phoneRow(s -> new PhoneRow(UIUtils.initials(s.getName()), s.getName(),
                        s.getNumber() + " · " + s.getCity(), s.getPaymentTerms(), null, s.getStatus(),
                        STATUS_TONES.get(s.getStatus())))
                .masterRow(s -> new MasterRow(s.getName(), s.getNumber() + " · " + s.getCategory(),
                        s.getPaymentTerms(), null, s.getStatus(), STATUS_TONES.get(s.getStatus())))
                // the actions column (desktop): the horizontal ellipsis opens the entries that apply to the row
                .rowAction(VaadinIcon.PAUSE, "Put on hold", Supplier::active, service::putOnHold)
                .rowAction(VaadinIcon.PLAY, "Reactivate", s -> s.onHold() || s.blocked(), service::reactivate)
                .destructiveRowAction(VaadinIcon.BAN, "Block", s -> !s.blocked(), service::block)
                // the checkbox column, and toolbar buttons that appear once rows are ticked and are enabled only while every
                // ticked row is one the action applies to
                .bulkAction(VaadinIcon.PAUSE, "Put on hold", Supplier::active, rows -> rows.forEach(service::putOnHold))
                .bulkAction(VaadinIcon.PLAY, "Reactivate", s -> s.onHold() || s.blocked(),
                        rows -> rows.forEach(service::reactivate))
                .destructiveBulkAction(VaadinIcon.BAN, "Block", s -> !s.blocked(), rows -> rows.forEach(service::block))
                .idOf(Supplier::getId)
                .create("New supplier", SuppliersNewView.class);
    }

    private static String summary(SupplierService service) {
        return service.count("SupplierService.STATUS.eq(Supplier.STATUS_ACTIVE)", SupplierService.STATUS.eq(Supplier.STATUS_ACTIVE)) + " active · "
                + service.count("SupplierService.STATUS.eq(Supplier.STATUS_PENDING)", SupplierService.STATUS.eq(Supplier.STATUS_PENDING)) + " pending · "
                + service.count("SupplierService.STATUS.eq(Supplier.STATUS_ON_HOLD)", SupplierService.STATUS.eq(Supplier.STATUS_ON_HOLD)) + " on hold";
    }

    private static Component stats(SupplierService service) {
        return Responsive.statRow(
                tile("Suppliers", String.valueOf(service.count(null)), "all registered", null),
                tile("Active", String.valueOf(service.count("SupplierService.STATUS.eq(Supplier.STATUS_ACTIVE)", SupplierService.STATUS.eq(Supplier.STATUS_ACTIVE))),
                        "can receive orders", AccentColor.GREEN),
                tile("Pending", String.valueOf(service.count("SupplierService.STATUS.eq(Supplier.STATUS_PENDING)", SupplierService.STATUS.eq(Supplier.STATUS_PENDING))),
                        "awaiting approval", null),
                tile("Needs attention",
                        String.valueOf(service.count("on hold or blocked", SupplierService.STATUS.eq(Supplier.STATUS_ON_HOLD)
                                .or(SupplierService.STATUS.eq(Supplier.STATUS_BLOCKED)))),
                        "on hold or blocked", AccentColor.WARNING)).build();
    }

    private static Component tile(String label, String value, String detail, AccentColor accent) {
        var tile = Components.highlight(label, value).details(new Span(detail));
        if (accent != null) {
            tile.accentColor(accent);
        }
        return tile.build();
    }

    private static void styleColumns(List<? extends Grid.Column<Supplier>> columns) {
        columns.forEach(c -> c.setWidth("120px").setFlexGrow(1));
        col(columns, "number").ifPresent(c -> c.setWidth("90px").setFlexGrow(0));
        col(columns, "name").ifPresent(c -> c.setWidth("260px").setFlexGrow(2));
        col(columns, "status").ifPresent(c -> c.setWidth("120px").setFlexGrow(0).setRenderer(
                LitRenderer.<Supplier>of("<span class=\"crm-pill crm-pill--${item.c}\">${item.l}</span>")
                        .withProperty("c", s -> pillSuffix(STATUS_TONES.get(s.getStatus())))
                        .withProperty("l", Supplier::getStatus)));
    }

    /** CSS suffix of the status pill for an accent colour. */
    private static String pillSuffix(AccentColor tone) {
        return tone == null ? "neutral" : tone.name().toLowerCase();
    }

    private static Optional<? extends Grid.Column<Supplier>> col(List<? extends Grid.Column<Supplier>> columns,
            String key) {
        return columns.stream().filter(c -> key.equals(c.getKey())).findFirst();
    }
}
