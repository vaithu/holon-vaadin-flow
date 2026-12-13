package com.holonplatform.vaadin.flow.demo.ui.views;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import com.holonplatform.vaadin.flow.demo.data.service.CustomerService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.AccessPolicy;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.ExportColumn;
import com.iyensoft.vaadin.flow.components.ExportDialog;
import com.iyensoft.vaadin.flow.components.ListFilter;
import com.iyensoft.vaadin.flow.components.ExportFormat;
import com.iyensoft.vaadin.flow.components.ExportOption;
import com.iyensoft.vaadin.flow.components.ExportRequest;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder.MasterRow;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.server.VaadinResponse;
import jakarta.servlet.http.Cookie;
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

/**
 * CRM customers list. The framework's {@link EntityListBuilder} provides the responsive phone and desktop
 * layouts; this class only declares what is specific to customers.
 */
@PageTitle("Customers — CRM")
@Route(value = "crm-customers", layout = DemoMainLayout.class)
@StyleSheet("context://crm-customers.css")
public final class CustomersListView extends EntityListView<Customer> {

    /** One status-to-colour declaration for the badge and the tag. */
    static final Map<String, AccentColor> STATUS_TONES = Map.of(Customer.STATUS_ACTIVE, AccentColor.SUCCESS,
            Customer.STATUS_CHURN_RISK, AccentColor.ERROR, Customer.STATUS_TRIAL, AccentColor.WARNING,
            Customer.STATUS_ONBOARDING, AccentColor.INFO);

    public CustomersListView(CustomerService service) {
        super(definition(service));
    }

    /**
     * The customer list declaration, shared with {@link CustomersDetailView} for its master pane.
     */
    static EntityListBuilder<Customer> definition(CustomerService service) {
        java.util.concurrent.atomic.AtomicReference<java.util.function.Supplier<ListFilter>> currentFilter = new java.util.concurrent.atomic.AtomicReference<>(
                ListFilter::none);
        var list = Components.entityList(Customer.class, service)
                .currentFilter(currentFilter::set)
                .route(CustomersListView.class)
                .detail(CustomersDetailView.class)
                .title("Customers")
                .header(total -> Components.materialHeader()
                        .breadcrumb(new BreadcrumbsItem("CRM", IndexView.class), new BreadcrumbsItem("Customers"))
                        .headline("Customers", new Span(total + " total"))
                        .subtitle(new Span("Accounts / receivables and relationships"))
                        .trailing(exportButton(service, currentFilter))
                        .build())
                .filter("All", null)
                .filter("Active", CustomerService.STATUS.eq(Customer.STATUS_ACTIVE))
                .filter("Overdue", CustomerService.OVERDUE_DAYS.gt(0))
                .filter("Churn-risk", CustomerService.STATUS.eq(Customer.STATUS_CHURN_RISK))
                .columns(Customer.LIST_COLUMNS)
                .searchPrompt("Search by name, VAT, city, contact…")
                .columnStyler(CustomersListView::styleColumns)
                .phoneSearchPrompt("Search customers")
                .mediaRows(c -> EntityListBuilder.MediaRow.avatar(UIUtils.initials(c.getName()), c.getName(),
                        c.getCity() + " / " + c.getNumber(),
                        c.overdue() ? c.getOverdueDays() + "d overdue" : c.getStatus(),
                        c.overdue() ? AccentColor.ERROR : STATUS_TONES.get(c.getStatus()),
                        List.of(new EntityListBuilder.MediaMetric("Outstanding",
                                        UIUtils.formatMoneyWhole(c.openArOrZero(), "EUR") + " outstanding",
                                        c.overdue() ? AccentColor.ERROR : null),
                                new EntityListBuilder.MediaMetric("Open orders",
                                        c.getOpenOrders() + (c.getOpenOrders() == 1 ? " order" : " orders")))),
                        EntityListBuilder.MediaPresentation.THUMBNAIL)
                .resultLabel("customers")
                .sortOption("Name", CustomerService.NAME.asc())
                .sortOption("Outstanding: high to low", CustomerService.OPEN_AR.desc())
                .sortOption("Recently active", CustomerService.LAST_ACTIVITY.desc())
                .stats(() -> portfolioCards(service), () -> portfolioSummary(service))
                .layout(l -> l.title().stats().search().filters().caption().rows())
                .masterRow(c -> new MasterRow(c.getName(),
                        c.getNumber() + " · " + c.getCity(), openArText(c), amountTone(c),
                        c.overdue() ? c.getOverdueDays() + "d overdue" : c.getStatus(), STATUS_TONES.get(c.getStatus())))
                .idOf(Customer::getId)
                // Multi-select is on by default; each toolbar action is shown only to users holding its permission.
                // Try /crm-customers?as=viewer, ?as=manager or ?as=admin.
                .bulkAction(VaadinIcon.DOWNLOAD_ALT, "Export selected",
                        rows -> Notification.show("Exporting " + rows.size() + " customers"))
                .requires(PERM_EXPORT)
                .bulkAction(VaadinIcon.WARNING, "Flag churn risk", c -> !Customer.STATUS_CHURN_RISK.equals(c.getStatus()),
                        rows -> rows.forEach(c -> {
                            c.setStatus(Customer.STATUS_CHURN_RISK);
                            service.save(c);
                        }))
                .requires(PERM_UPDATE);
        if (AccessPolicy.current().permits(CustomersNewView.PERM_CREATE)) {
            list.create("New customer", CustomersNewView.class);
        }
        return list;
    }

    static final String PERM_EXPORT = "crm:EXPORT";
    static final String PERM_UPDATE = "crm:UPDATE";

    private static final Map<String, Function<Customer, Object>> EXPORT_VALUES = new java.util.LinkedHashMap<>();
    static {
        EXPORT_VALUES.put("number", Customer::getNumber);
        EXPORT_VALUES.put("name", Customer::getName);
        EXPORT_VALUES.put("city", Customer::getCity);
        EXPORT_VALUES.put("region", Customer::getRegion);
        EXPORT_VALUES.put("tier", Customer::getTier);
        EXPORT_VALUES.put("status", Customer::getStatus);
        EXPORT_VALUES.put("owner", Customer::getOwner);
        EXPORT_VALUES.put("openAr", Customer::getOpenAr);
        EXPORT_VALUES.put("arr", Customer::getArr);
        EXPORT_VALUES.put("openOrders", Customer::getOpenOrders);
    }

    private static final int EXPORT_CHUNK = 200;

    /** Opens the generic export dialog; the CSV is written chunk by chunk from the service. */
    private static Component exportButton(CustomerService service,
            java.util.concurrent.atomic.AtomicReference<java.util.function.Supplier<ListFilter>> currentFilter) {
        return Components.button().text("Export").icon(VaadinIcon.DOWNLOAD_ALT)
                .withClickListener(e -> openExport(service, currentFilter.get().get()))
                .build();
    }

    private static void openExport(CustomerService service, ListFilter listFilter) {
        ExportOption filterOption = listFilter.isActive()
                ? ExportOption.of("Apply current filters", listFilter.description(), true)
                : ExportOption.of("Export all records",
                        "No filter is set. Set a filter in the list first, or turn this on to export every record", false);
        ExportDialog.builder()
                        .title("Export customers")
                        .format(ExportFormat.of("csv", "CSV", "Best for spreadsheets", VaadinIcon.FILE_TABLE, "csv",
                                "text/csv", (request, out) -> writeDelimited(service, listFilter, request, out, ',')))
                        .format(ExportFormat.of("tsv", "TSV", "Tab separated text", VaadinIcon.FILE_TEXT, "tsv",
                                "text/tab-separated-values", (request, out) -> writeDelimited(service, listFilter, request, out, '\t')))
                        .format(ExportFormat.of("json", "JSON", "Best for developers", VaadinIcon.CODE, "json",
                                "application/json", (request, out) -> writeJson(service, listFilter, request, out)))
                        .applyFiltersOption(filterOption)
                        .applyFiltersRequired(!listFilter.isActive())
                        .scheduleOption(ExportOption.of("Email me a copy",
                                "Send the file to your inbox when it is ready", false))
                        .columns(List.of(ExportColumn.of("number", "Number"), ExportColumn.of("name", "Customer"),
                                ExportColumn.of("city", "City"), ExportColumn.of("region", "Region"),
                                ExportColumn.of("tier", "Tier"), ExportColumn.of("status", "Status"),
                                ExportColumn.of("owner", "Owner"), ExportColumn.of("openAr", "Open AR"),
                                ExportColumn.of("arr", "ARR"), ExportColumn.of("openOrders", "Open SOs")))
                        .dateRange(null, null)
                        .fileName("customers")
                        .estimatedSize(r -> r.columns().size() * 20 + " KB")
                        .autoOpen()
                        .build();
    }

    private static void writeDelimited(CustomerService service, ListFilter listFilter, ExportRequest request, OutputStream out, char separator)
            throws IOException {
        Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
        String sep = String.valueOf(separator);
        writer.write(request.columns().stream().map(c -> csv(c.label(), separator)).collect(Collectors.joining(sep))
                + "\n");
        for (int offset = 0;; offset += EXPORT_CHUNK) {
            List<Customer> chunk = service.fetch(offset, EXPORT_CHUNK, searchOf(listFilter, request), exportFilter(listFilter, request), null).toList();
            for (Customer customer : chunk) {
                writer.write(request.columns().stream()
                        .map(c -> csv(EXPORT_VALUES.get(c.key()).apply(customer), separator))
                        .collect(Collectors.joining(sep)) + "\n");
            }
            if (chunk.size() < EXPORT_CHUNK) {
                break;
            }
        }
        writer.flush();
    }

    private static void writeJson(CustomerService service, ListFilter listFilter, ExportRequest request, OutputStream out)
            throws IOException {
        Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
        writer.write("[");
        boolean first = true;
        for (int offset = 0;; offset += EXPORT_CHUNK) {
            List<Customer> chunk = service.fetch(offset, EXPORT_CHUNK, searchOf(listFilter, request), exportFilter(listFilter, request), null).toList();
            for (Customer customer : chunk) {
                writer.write(first ? "\n  {" : ",\n  {");
                first = false;
                writer.write(request.columns().stream()
                        .map(c -> json(c.key()) + ": " + json(EXPORT_VALUES.get(c.key()).apply(customer)))
                        .collect(Collectors.joining(", ")));
                writer.write("}");
            }
            if (chunk.size() < EXPORT_CHUNK) {
                break;
            }
        }
        writer.write("\n]\n");
        writer.flush();
    }

    /** The dialog's date range, applied to the customer's last activity. */
    private static String searchOf(ListFilter listFilter, ExportRequest request) {
        return request.applyFilters() ? listFilter.searchText() : "";
    }

    private static QueryFilter exportFilter(ListFilter listFilter, ExportRequest request) {
        QueryFilter filter = request.applyFilters() ? listFilter.filter() : null;
        if (request.from() != null) {
            QueryFilter from = CustomerService.LAST_ACTIVITY.goe(request.from().atStartOfDay(ZoneId.systemDefault()).toInstant());
            filter = filter == null ? from : filter.and(from);
        }
        if (request.to() != null) {
            QueryFilter to = CustomerService.LAST_ACTIVITY.lt(request.to().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
            filter = filter == null ? to : filter.and(to);
        }
        return filter;
    }

    private static String json(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Number) {
            return value.toString();
        }
        return "\"" + value.toString().replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    private static String csv(Object value, char separator) {
        String text = value == null ? "" : value.toString();
        return text.indexOf(separator) >= 0 || text.contains("\"") || text.contains("\n")
                ? "\"" + text.replace("\"", "\"\"") + "\"" : text;
    }

    private static String openArText(Customer c) {
        return c.settled() ? "Settled"
                : UIUtils.formatMoney(c.getOpenAr(), "EUR");
    }

    /** Overdue accounts are flagged, settled ones read as good. */
    private static AccentColor amountTone(Customer c) {
        if (c.overdue()) {
            return AccentColor.ERROR;
        }
        return c.settled() ? AccentColor.SUCCESS : null;
    }

    private static Component portfolioCards(CustomerService service) {
        long total = service.count(null);
        long strategic = service.count("customers:strategic", CustomerService.TIER.eq(Customer.TIER_STRATEGIC));
        long overdue = service.count("CustomerService.OVERDUE_DAYS.gt(0)", CustomerService.OVERDUE_DAYS.gt(0));
        long churn = service.count("CustomerService.STATUS.eq(Customer.STATUS_CHURN_RISK)", CustomerService.STATUS.eq(Customer.STATUS_CHURN_RISK));
        return Responsive.statRow(
                Components.highlight("Total customers", String.valueOf(total))
                        .details(new Span("all accounts"))
                        .prefix(Components.iconBadge(VaadinIcon.USER.create()).build()).build(),
                Components.highlight("★ T1 strategic", String.valueOf(strategic))
                        .details(new Span(String.format(java.util.Locale.ROOT, "%.1f%% of base",
                                total == 0 ? 0 : strategic * 100.0 / total)))
                        .accentColor(AccentColor.WARNING).build(),
                Components.highlight("Open AR balance", UIUtils.formatMoneyCompact(service.totalOpenAr(), "EUR"))
                        .details(new Span(overdue + " overdue")).build(),
                Components.highlight("ARR", UIUtils.formatMoneyCompact(service.totalArr(), "EUR"))
                        .details(new Span("recurring base")).build(),
                Components.highlight("Churn risk", String.valueOf(churn))
                        .details(new Span("follow-ups due")).accentColor(AccentColor.WARNING).build())
                .build();
    }

    private static Component portfolioSummary(CustomerService service) {
        long total = service.count(null);
        long overdue = service.count("CustomerService.OVERDUE_DAYS.gt(0)", CustomerService.OVERDUE_DAYS.gt(0));
        long churn = service.count("CustomerService.STATUS.eq(Customer.STATUS_CHURN_RISK)", CustomerService.STATUS.eq(Customer.STATUS_CHURN_RISK));
        return Components.heroStrip().variant(HeroStrip.Variant.DARK).summary().fullWidth()
                .cell(c -> c.header("Outstanding receivables")
                        .content(UIUtils.formatMoneyCompact(service.totalOpenAr(), "EUR"))
                        .footer(total + " customers / all accounts"))
                .cell(c -> c.header("Overdue").content(String.valueOf(overdue)))
                .cell(c -> c.header("Churn risk").content(String.valueOf(churn)))
                .cell(c -> c.header("ARR").content(UIUtils.formatMoneyCompact(service.totalArr(), "EUR")))
                .build();
    }

    private static void styleColumns(List<? extends Grid.Column<Customer>> columns) {
        columns.forEach(c -> c.setWidth("90px").setFlexGrow(1));
        col(columns, "name").ifPresent(c -> c.setRenderer(customerCell()).setWidth("220px").setFlexGrow(0));
        col(columns, "region").ifPresent(c -> c.setWidth("135px"));
        col(columns, "tier").ifPresent(c -> c.setWidth("80px"));
        col(columns, "owner").ifPresent(c -> c.setWidth("125px"));
        col(columns, "openAr").ifPresent(c -> c.setWidth("105px"));
        col(columns, "openOrders").ifPresent(c -> c.setWidth("105px"));
        col(columns, "lastActivity").ifPresent(c -> c.setWidth("125px"));
        col(columns, "tier").ifPresent(c -> c.setRenderer(pill(x -> x.strategic() ? "gold"
                : Customer.TIER_GROWTH.equals(x.getTier()) ? "blue" : "grey", x -> (x.strategic() ? "★ " : "") + x.getTier())));
        col(columns, "openAr").ifPresent(c -> c.setRenderer(number(x -> x.openArOrZero().toBigInteger().toString(), true))
                .setTextAlign(ColumnTextAlign.END));
        col(columns, "openOrders").ifPresent(c -> c.setTextAlign(ColumnTextAlign.CENTER));
        col(columns, "arr").ifPresent(c -> c.setRenderer(number(x -> x.arrOrZero().toBigInteger().toString(), false))
                .setTextAlign(ColumnTextAlign.END));
        col(columns, "status").ifPresent(c -> c.setWidth("120px").setFlexGrow(0).setRenderer(pill(x -> switch (x.getStatus()) {
        case Customer.STATUS_ACTIVE -> "green";
        case Customer.STATUS_CHURN_RISK -> "red";
        case Customer.STATUS_TRIAL -> "violet";
        default -> "blue";
        }, x -> x.overdue() ? x.getOverdueDays() + "d overdue" : x.getStatus())));
        col(columns, "lastActivity").ifPresent(c -> c.setRenderer(LitRenderer.<Customer>of("<span class=\"crm-muted\">${item.t}</span>")
                .withProperty("t", x -> UIUtils.ago(x.getLastActivity()))));
    }

    private static Optional<? extends Grid.Column<Customer>> col(List<? extends Grid.Column<Customer>> columns, String key) {
        return columns.stream().filter(c -> key.equals(c.getKey())).findFirst();
    }

    private static LitRenderer<Customer> customerCell() {
        return LitRenderer.<Customer>of("""
                <div class="crm-cell"><span class="crm-av">${item.i}</span>
                  <div><div class="crm-cell__name">${item.n}</div><div class="crm-cell__sub">${item.s}</div></div></div>
                """)
                .withProperty("i", c -> UIUtils.initials(c.getName()))
                .withProperty("n", c -> c.getName() + (c.isVip() ? " ★" : ""))
                .withProperty("s", c -> c.getNumber() + " · " + (c.getVatId() != null ? c.getVatId() : c.getCity()));
    }

    private static LitRenderer<Customer> pill(Function<Customer, String> color, Function<Customer, String> label) {
        return LitRenderer.<Customer>of("<span class=\"crm-pill crm-pill--${item.c}\">${item.l}</span>")
                .withProperty("c", color::apply).withProperty("l", label::apply);
    }

    private static LitRenderer<Customer> number(Function<Customer, String> value, boolean flagOverdue) {
        return LitRenderer.<Customer>of("<span class=\"crm-num ${item.w}\">${item.v}</span>")
                .withProperty("v", c -> {
                    String v = value.apply(c);
                    return "0".equals(v) ? "0" : String.format("%,d", Long.parseLong(v));
                })
                .withProperty("w", c -> flagOverdue && c.overdue() ? "crm-num--warn" : "");
    }
}
