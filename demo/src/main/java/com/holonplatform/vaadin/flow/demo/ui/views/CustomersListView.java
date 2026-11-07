package com.holonplatform.vaadin.flow.demo.ui.views;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import com.holonplatform.vaadin.flow.demo.data.service.CustomerService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Chip;
import com.iyensoft.vaadin.flow.components.ChipGroup;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.MobileDetail.Platform;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.Route;

/**
 * CRM customers list. On a phone it follows {@link CustomersMobileView} (title, filter, rows, tab bar and FAB), on
 * larger screens it is the 01-customers list mockup: header, KPI strip, filter chips and a paginated table.
 */
@PageTitle("Customers — CRM")
@Route(value = "crm-customers", layout = DemoMainLayout.class)
@StyleSheet("context://" + MobileDetail.STYLESHEET)
@StyleSheet("context://crm-customers.css")
public final class CustomersListView extends Div {

    private record Filter(String label, QueryFilter filter) {
    }

    private final transient CustomerService service;
    private final List<Filter> filters;

    private boolean mobile;
    private Filter filter;
    private String text = "";
    private transient ListingBundle<Customer> bundle;

    public CustomersListView(CustomerService service) {
        super();
        this.service = service;
        addClassName("app-view");
        filters = List.of(new Filter("All", null),
                new Filter("T1", CustomerService.TIER.eq("T1")),
                new Filter("T2", CustomerService.TIER.eq("T2")),
                new Filter("Trial", CustomerService.STATUS.eq(Customer.STATUS_TRIAL)),
                new Filter("Onboarding", CustomerService.STATUS.eq(Customer.STATUS_ONBOARDING)),
                new Filter("Overdue", CustomerService.OVERDUE_DAYS.gt(0)),
                new Filter("Churn-risk", CustomerService.STATUS.eq(Customer.STATUS_CHURN_RISK)));
        filter = filters.get(0);
        mobile = ViewModeContext.getCurrent().isMobile();
        render();
        ViewModeContext.bind(this, mode -> {
            if (mode.isMobile() != mobile) {
                mobile = mode.isMobile();
                render();
            }
        });
    }

    private void render() {
        removeAll();
        add(mobile ? phone() : desktop());
    }

    private static boolean ios() {
        return MobileDetail.platform() == Platform.IOS;
    }

    private void openDetail(Customer c) {
        UI.getCurrent().navigate("crm-customer-detail", QueryParameters.simple(Map.of("id", String.valueOf(c.getId()))));
    }

    private void create() {
        UI.getCurrent().navigate(CustomersNewView.class);
    }

    private QueryFilter combined(QueryFilter other) {
        QueryFilter chip = filter.filter();
        return chip == null ? other : other == null ? chip : chip.and(other);
    }

    // ---------------------------------------------------------------- phone

    private Component phone() {
        Div root = MobileDetail.root(true);
        root.add(MobileDetail.screen(phoneBody()), CrmUi.tabBar());
        if (!ios()) {
            root.add(MobileDetail.fab("Add customer", this::create));
        }
        return root;
    }

    private Component phoneBody() {
        Div body = new Div();
        var search = MobileDetail.search("Search customers");
        search.setValue(text);
        Div rows = new Div();
        Span caption = MobileDetail.caption("");
        Runnable fill = () -> {
            rows.removeAll();
            List<Customer> found = service.fetch(0, 200, text, filter.filter(), null).toList();
            caption.setText(found.size() + " customers");
            found.forEach(c -> rows.add(MobileDetail.listRow(CrmUi.initials(c.getName()), c.getName(),
                    c.getCity() + " · " + c.getNumber(), CrmUi.amountText(c), CrmUi.amountTone(c), () -> openDetail(c))));
        };
        search.addValueChangeListener(e -> {
            text = e.getValue();
            fill.run();
        });
        if (ios()) {
            body.add(MobileDetail.topBar(null, MobileDetail.iconButton(VaadinIcon.PLUS, "Add customer", this::create)),
                    MobileDetail.title("Customers"), search);
        } else {
            body.add(MobileDetail.topBar(MobileDetail.iconButton(VaadinIcon.MENU, "Menu", null),
                    MobileDetail.iconButton(VaadinIcon.SEARCH, "Search", null)), MobileDetail.title("Customers"));
        }
        body.add(MobileDetail.filter(filters.stream().map(Filter::label).toArray(String[]::new), filter.label(), label -> {
            filter = filters.stream().filter(f -> f.label().equals(label)).findFirst().orElse(filters.get(0));
            fill.run();
        }), caption, MobileDetail.list(rows));
        fill.run();
        return body;
    }

    // -------------------------------------------------------------- desktop

    private Component desktop() {
        Div page = new Div();
        page.addClassName("crm-page");
        page.add(header(), stats(), toolbar(), table());
        return page;
    }

    private Component header() {
        long total = service.count(null);
        long t1 = service.count(CustomerService.TIER.eq("T1"));
        long t2 = service.count(CustomerService.TIER.eq("T2"));
        long trial = service.count(CustomerService.STATUS.eq(Customer.STATUS_TRIAL));
        long overdue = service.count(CustomerService.OVERDUE_DAYS.gt(0));
        return Components.materialHeader()
                .breadcrumb(new BreadcrumbsItem("CRM"), new BreadcrumbsItem("Customers"))
                .headline("Customers", new Span(total + " total"))
                .subtitle(new Span("★ T1 " + t1 + " · T2 " + t2 + " · " + trial + " trial · " + overdue + " overdue"))
                .trailing(CrmUi.iconButton(VaadinIcon.FILTER, "Filter"), CrmUi.iconButton(VaadinIcon.DOWNLOAD_ALT, "Export"),
                        CrmUi.iconButton(VaadinIcon.BAR_CHART_V, "Insights"),
                        Components.button().text("New customer").icon(VaadinIcon.PLUS).primary()
                                .withClickListener(e -> create()).build())
                .build();
    }

    private Component stats() {
        List<Customer> all = service.fetch(0, 1000, null, null, null).toList();
        long total = all.size();
        long strategic = all.stream().filter(c -> "T1".equals(c.getTier())).count();
        long overdue = all.stream().filter(c -> c.getOverdueDays() > 0).count();
        long churn = all.stream().filter(c -> Customer.STATUS_CHURN_RISK.equals(c.getStatus())).count();
        BigDecimal openAr = all.stream().map(c -> CrmUi.nz(c.getOpenAr())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal arr = all.stream().map(c -> CrmUi.nz(c.getArr())).reduce(BigDecimal.ZERO, BigDecimal::add);
        return Responsive.statRow(
                tile("Total customers", String.valueOf(total), "all accounts", VaadinIcon.USER, null),
                tile("★ T1 strategic", String.valueOf(strategic), pct(strategic, total) + " of base", null,
                        com.iyensoft.vaadin.flow.components.Highlight.AccentColor.WARNING),
                tile("Open AR balance", CrmUi.compact(openAr), overdue + " overdue", null, null),
                tile("ARR", CrmUi.compact(arr), "recurring base", null, null),
                tile("Churn risk", String.valueOf(churn), "follow-ups due", null,
                        com.iyensoft.vaadin.flow.components.Highlight.AccentColor.WARNING)).build();
    }

    private static String pct(long part, long total) {
        return total == 0 ? "0%" : String.format("%.1f%%", part * 100.0 / total);
    }

    private static Component tile(String label, String value, String detail, VaadinIcon icon,
            com.iyensoft.vaadin.flow.components.Highlight.AccentColor accent) {
        var tile = Components.highlight(label, value).details(new Span(detail));
        if (icon != null) {
            tile.prefix(Components.iconBadge(icon.create()).build());
        }
        if (accent != null) {
            tile.accentColor(accent);
        }
        return tile.build();
    }

    private Component toolbar() {
        ChipGroup chips = ChipGroup.create().wrap();
        for (Filter f : filters) {
            chips.addChip(Chip.of(f.label(), service.count(f.filter())), f == filter);
        }
        chips.onSelect(event -> {
            filter = filters.get(chips.getChips().indexOf(event.getChip()));
            bundle.listing().refresh();
        });
        Div bar = new Div(chips);
        bar.addClassName("crm-toolbar");
        return bar;
    }

    private Component table() {
        bundle = Components.listing(Customer.class)
                .viewModeSupplier(ViewModeContext::getCurrent)
                .columns("name", "region", "tier", "owner", "openAr", "openOrders", "arr", "status", "lastActivity")
                .columnHeader("name", "Customer")
                .columnHeader("openAr", "Open AR")
                .columnHeader("openOrders", "Open SOs")
                .columnHeader("arr", "ARR")
                .columnHeader("lastActivity", "Last activity")
                .search("Search by name, VAT, city, contact…")
                .paginated()
                .defaultPageSize(10)
                .onItemClick(e -> openDetail(e.getItem()))
                .fetch((query, text, f, sort) -> service.fetch(query.getOffset(), query.getLimit(), text, combined(f), sort))
                .withListingPostProcessor(listing -> styleColumns(listing.getAllColumns()))
                .build();
        Div card = new Div(bundle);
        card.addClassName("crm-table-card");
        return card;
    }

    private static void styleColumns(List<? extends com.vaadin.flow.component.grid.Grid.Column<Customer>> columns) {
        columns.forEach(c -> c.setWidth("95px").setFlexGrow(1));
        col(columns, "name").ifPresent(c -> c.setRenderer(customerCell()).setWidth("230px").setFlexGrow(0));
        col(columns, "tier").ifPresent(c -> c.setRenderer(pill(Customer::getTier, x -> "T1".equals(x.getTier()) ? "gold"
                : "T2".equals(x.getTier()) ? "blue" : "grey", x -> ("T1".equals(x.getTier()) ? "★ " : "") + x.getTier())));
        col(columns, "openAr").ifPresent(c -> c.setRenderer(number(x -> CrmUi.nz(x.getOpenAr()).toBigInteger().toString(), true))
                .setTextAlign(ColumnTextAlign.END));
        col(columns, "openOrders").ifPresent(c -> c.setTextAlign(ColumnTextAlign.CENTER));
        col(columns, "arr").ifPresent(c -> c.setRenderer(number(x -> CrmUi.nz(x.getArr()).toBigInteger().toString(), false))
                .setTextAlign(ColumnTextAlign.END));
        col(columns, "status").ifPresent(c -> c.setWidth("120px").setFlexGrow(0).setRenderer(pill(Customer::getStatus, x -> switch (x.getStatus()) {
        case Customer.STATUS_ACTIVE -> "green";
        case Customer.STATUS_CHURN_RISK -> "red";
        case Customer.STATUS_TRIAL -> "violet";
        default -> "blue";
        }, x -> x.getOverdueDays() > 0 ? x.getOverdueDays() + "d overdue" : x.getStatus())));
        col(columns, "lastActivity").ifPresent(c -> c.setRenderer(LitRenderer.<Customer>of("<span class=\"crm-muted\">${item.t}</span>")
                .withProperty("t", x -> CrmUi.ago(x.getLastActivity()))));
    }

    private static java.util.Optional<? extends com.vaadin.flow.component.grid.Grid.Column<Customer>> col(
            List<? extends com.vaadin.flow.component.grid.Grid.Column<Customer>> columns, String key) {
        return columns.stream().filter(c -> key.equals(c.getKey())).findFirst();
    }

    private static LitRenderer<Customer> customerCell() {
        return LitRenderer.<Customer>of("<div class=\"crm-cell\"><span class=\"crm-av\">${item.i}</span>"
                + "<div><div class=\"crm-cell__name\">${item.n}</div><div class=\"crm-cell__sub\">${item.s}</div></div></div>")
                .withProperty("i", c -> CrmUi.initials(c.getName()))
                .withProperty("n", c -> c.getName() + (c.isVip() ? " ★" : ""))
                .withProperty("s", c -> c.getNumber() + " · " + (c.getVatId() != null ? c.getVatId() : c.getCity()));
    }

    private static LitRenderer<Customer> pill(java.util.function.Function<Customer, String> unused,
            java.util.function.Function<Customer, String> color, java.util.function.Function<Customer, String> label) {
        return LitRenderer.<Customer>of("<span class=\"crm-pill crm-pill--${item.c}\">${item.l}</span>")
                .withProperty("c", color::apply).withProperty("l", label::apply);
    }

    private static LitRenderer<Customer> number(java.util.function.Function<Customer, String> value, boolean flagOverdue) {
        return LitRenderer.<Customer>of("<span class=\"crm-num ${item.w}\">${item.v}</span>")
                .withProperty("v", c -> {
                    String v = value.apply(c);
                    return "0".equals(v) ? "0" : String.format("%,d", Long.parseLong(v));
                })
                .withProperty("w", c -> flagOverdue && c.getOverdueDays() > 0 ? "crm-num--warn" : "");
    }
}
