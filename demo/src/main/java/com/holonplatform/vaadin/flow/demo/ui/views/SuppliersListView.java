package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.builders.DesktopListPresentation;
import com.iyensoft.vaadin.flow.components.builders.PhoneListPresentation;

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
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.PhoneRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.grid.Grid;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityListView;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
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

    private final SupplierService service;

    public SuppliersListView(SupplierService service) {
        this.service = service;
    }

    /** The supplier list declaration, shared with {@link SupplierDetailView} for its master pane. */
    @Override
    protected EntityListBuilder<Supplier> define() {
        return Components.entityList(Supplier.class)
                .rows(service::fetch)
                .count(service::count)
                .positionOf(service::positionOf)
                .route(SuppliersListView.class)
                .detail(SupplierDetailView.class)
                .title("Suppliers")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("Purchasing", IndexView.class), new BreadcrumbsItem("Suppliers"))
                        .headline("Suppliers", new Span(total + " total"))
                        .subtitle(new Span(summary(service)))
                        .build())
                .chips("All", null)
                .chips("Active", SupplierService.STATUS.eq(Supplier.STATUS_ACTIVE))
                .chips("Pending", SupplierService.STATUS.eq(Supplier.STATUS_PENDING))
                .chips("On hold", SupplierService.STATUS.eq(Supplier.STATUS_ON_HOLD))
                .chips("Blocked", SupplierService.STATUS.eq(Supplier.STATUS_BLOCKED))
                .on(DesktopListPresentation.<Supplier>builder()
                    .stats(() -> stats(service))
                    .columns("number", "name", "category", "city", "paymentTerms", "status")
                    .columnHeader("number", "No.")
                    .columnHeader("name", "Supplier")
                    .columnHeader("paymentTerms", "Terms")
                    .columnStyler(SuppliersListView::styleColumns)
                .build())

                .searchPrompt("Search by name, number or category…")

                .on(PhoneListPresentation.<Supplier>builder()
                    .row(s -> new PhoneRow(UIUtils.initials(s.getName()), s.getName(),
                        s.getNumber() + " · " + s.getCity(), s.getPaymentTerms(), null, s.getStatus(),
                        STATUS_TONES.get(s.getStatus())))
                .build())

                // the actions column (desktop): the horizontal ellipsis opens the entries that apply to the row
                .rowAction(LucideIcon.PAUSE, "Put on hold", Supplier::active, service::putOnHold)
                .rowAction(LucideIcon.PLAY, "Reactivate", s -> s.onHold() || s.blocked(), service::reactivate)
                .destructiveRowAction(LucideIcon.BAN, "Block", s -> !s.blocked(), service::block)
                // the checkbox column, and toolbar buttons that appear once rows are ticked and are enabled only while every
                // ticked row is one the action applies to
                .bulkAction(LucideIcon.PAUSE, "Put on hold", Supplier::active, rows -> rows.forEach(service::putOnHold))
                .bulkAction(LucideIcon.PLAY, "Reactivate", s -> s.onHold() || s.blocked(),
                        rows -> rows.forEach(service::reactivate))
                .destructiveBulkAction(LucideIcon.BAN, "Block", s -> !s.blocked(), rows -> rows.forEach(service::block))
                .idOf(Supplier::getId)
                .create("New supplier", SuppliersNewView.class);
    }

    private static String summary(SupplierService service) {
        var counts = service.statusCounts();
        return counts.of(Supplier.STATUS_ACTIVE) + " active · "
                + counts.of(Supplier.STATUS_PENDING) + " pending · "
                + counts.of(Supplier.STATUS_ON_HOLD) + " on hold";
    }

    private static Component stats(SupplierService service) {
        var counts = service.statusCounts();
        return Responsive.statRow(
                tile("Suppliers", String.valueOf(counts.total()), "all registered", null),
                tile("Active", String.valueOf(counts.of(Supplier.STATUS_ACTIVE)),
                        "can receive orders", AccentColor.GREEN),
                tile("Pending", String.valueOf(counts.of(Supplier.STATUS_PENDING)),
                        "awaiting approval", null),
                tile("Needs attention",
                        String.valueOf(counts.of(Supplier.STATUS_ON_HOLD, Supplier.STATUS_BLOCKED)),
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
                LitRenderer.<Supplier>of("<span class=\"" + CssClasses.CLASS_CRM_PILL + " "
                        + CssClasses.CLASS_CRM_PILL_PREFIX + "${item.c}\">${item.l}</span>")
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
