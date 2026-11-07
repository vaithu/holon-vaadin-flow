package com.holonplatform.vaadin.flow.demo.ui.views;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder;
import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder.MobileListItemBuilder.ChipVariant;
import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder.MobileListItemBuilder.StatusVariant;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.Chip;
import com.iyensoft.vaadin.flow.components.ChipGroup;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import com.holonplatform.vaadin.flow.demo.data.service.CustomerService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.MobileDetail.Platform;
import com.iyensoft.vaadin.flow.components.MobileDetail.Tone;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * CRM customer master-detail (M2/D2), built from {@link MobileDetail} blocks over {@link CustomerService}, following
 * {@link CustomersMobileView}: on a phone one screen at a time (list, then detail with a back bar), on a desktop the
 * master list beside the selected customer. The tree is rebuilt when the view mode crosses the phone boundary.
 */
@PageTitle("Customer — CRM")
@Route(value = "crm-customer-detail", layout = DemoMainLayout.class)
@StyleSheet("context://" + MobileDetail.STYLESHEET)
@StyleSheet("context://crm-customers.css")
public final class CustomersDetailView extends Div implements BeforeEnterObserver {

    private static final NumberFormat MONEY = NumberFormat.getCurrencyInstance(Locale.GERMANY);

    private final transient CustomerService service;

    private Customer selected;
    private boolean detailScreen;
    private QueryFilter chipFilter;
    private transient ListingBundle<Customer> bundle;
    private boolean mobile;

    public CustomersDetailView(CustomerService service) {
        super();
        this.service = service;
        addClassName("app-view");
        selected = service.findFirst().orElse(null);
        mobile = ViewModeContext.getCurrent().isMobile();
        render();
        ViewModeContext.bind(this, mode -> {
            if (mode.isMobile() != mobile) {
                mobile = mode.isMobile();
                render();
            }
        });
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        event.getLocation().getQueryParameters().getParameters().getOrDefault("id", List.of()).stream().findFirst()
                .flatMap(id -> service.findById(Long.parseLong(id))).ifPresent(c -> {
                    selected = c;
                    detailScreen = true;
                    render();
                });
    }

    private void render() {
        removeAll();
        add(mobile ? phone() : desktop());
    }

    private void showDetail(Customer c) {
        selected = c;
        detailScreen = true;
        render();
    }

    private void showList() {
        detailScreen = false;
        render();
    }

    private void create() {
        UI.getCurrent().navigate(CustomersNewView.class);
    }

    private static boolean ios() {
        return MobileDetail.platform() == Platform.IOS;
    }

    // ---------------------------------------------------------------- phone

    private Component phone() {
        Div root = MobileDetail.root(true);
        if (detailScreen && selected != null) {
            root.add(MobileDetail.screen(backBar(), detailBody()), tabBar());
        } else {
            root.add(MobileDetail.screen(listBody()), tabBar());
            root.add(Components.button().text("Add customer").icon(VaadinIcon.PLUS).styleName("md-fab")
                    .withClickListener(e -> create()).build());
        }
        return root;
    }

    private Component tabBar() {
        return MobileDetail.tabBar()
                .tab(VaadinIcon.HOME, "Home", false, null)
                .tab(VaadinIcon.USERS, "Customers", true, null)
                .tab(VaadinIcon.CUBE, "Orders", false, null)
                .build();
    }

    private Component backBar() {
        var back = Components.button().icon(ios() ? VaadinIcon.ANGLE_LEFT : VaadinIcon.ARROW_LEFT).tertiary()
                .ariaLabel("Back").styleName("md-icon-btn").withClickListener(e -> showList());
        if (ios()) {
            back.text("Customers").styleName("md-back--labelled");
        }
        return MobileDetail.topBar(back.build(), Components.button()
                .icon(ios() ? VaadinIcon.ELLIPSIS_H : VaadinIcon.ELLIPSIS_V).tertiary().ariaLabel("More")
                .styleName("md-icon-btn").build());
    }

    private Component listBody() {
        Div body = new Div();
        // the app shell already provides the top bar, so the list starts with the title
        body.add(header(ViewMode.MOBILE), filterBar(), list());
        return body;
    }

    // --------------------------------------------------------------- shared

    private Component iconButton(VaadinIcon icon, String label, Runnable action) {
        return Components.button().icon(icon).tertiary().ariaLabel(label).styleName("md-icon-btn")
                .withClickListener(e -> {
                    if (action != null) {
                        action.run();
                    }
                }).build();
    }

    private Component header(ViewMode mode) {
        var header = Components.materialHeader().viewMode(mode).headline("Customers")
                .subtitle(new Span(service.count(null) + " customers"));
        if (!mode.isMobile()) {
            header.trailing(Components.button().text("New customer").icon(VaadinIcon.PLUS).primary().small()
                    .withClickListener(e -> create()).build());
        }
        return header.build();
    }

    private Component filterBar() {
        record Option(String label, QueryFilter filter) {
        }
        List<Option> options = List.of(new Option("All", null), new Option("T1", CustomerService.TIER.eq("T1")),
                new Option("T2", CustomerService.TIER.eq("T2")),
                new Option("Overdue", CustomerService.OVERDUE_DAYS.gt(0)),
                new Option("Trial", CustomerService.STATUS.eq(Customer.STATUS_TRIAL)));
        ChipGroup chips = ChipGroup.create().wrap();
        for (int i = 0; i < options.size(); i++) {
            Option option = options.get(i);
            chips.addChip(Chip.of(option.label(), service.count(option.filter())), option.filter() == chipFilter);
        }
        chips.onSelect(event -> {
            chipFilter = options.get(chips.getChips().indexOf(event.getChip())).filter();
            if (mobile) {
                bundle.listing().refresh();
            } else {
                render();
            }
        });
        return chips;
    }

    private ListingBundle<Customer> list() {
        bundle = Components.listing(Customer.class)
                .viewModeSupplier(ViewModeContext::getCurrent)
                .autoCreateColumns(false)
                .columns("name", "city", "tier", "status", "owner", "openAr")
                .mobileViewColumn(mobileRow())
                .search("Search customers")
                .onItemClick(e -> showDetail(e.getItem()))
                .fetch((query, text, f, sort) -> service.fetch(query.getOffset(), query.getLimit(), text,
                        f == null ? chipFilter : chipFilter == null ? f : f.and(chipFilter), sort))
                .build();
        // the master list always uses the compact row, also in the desktop master pane
        bundle.listing().showMobileColumn(true);
        if (mobile) {
            // phone: rows flow with the page instead of scrolling inside a short box
            bundle.grid().setAllRowsVisible(true);
        }
        return bundle;
    }

    private static LitRenderer<Customer> mobileRow() {
        return LitRendererBuilder.<Customer>mobileListItem()
                .withAvatar(c -> initials(c.getName()))
                .withVendor(Customer::getName)
                .withMetaRef(c -> c.getNumber() + " · " + c.getCity())
                .withAmount(c -> MONEY.format(c.getOpenAr() != null ? c.getOpenAr() : BigDecimal.ZERO))
                .withStatus(Customer::getStatus, c -> status(c.getStatus()))
                .build();
    }

    private static StatusVariant status(String status) {
        return switch (status) {
        case Customer.STATUS_ACTIVE -> StatusVariant.PAID;
        case Customer.STATUS_ONBOARDING -> StatusVariant.APPROVED;
        case Customer.STATUS_TRIAL -> StatusVariant.AWAITING;
        case Customer.STATUS_CHURN_RISK -> StatusVariant.OVERDUE;
        default -> StatusVariant.DEFAULT;
        };
    }

    // --------------------------------------------------------------- detail

    private Component detailBody() {
        Customer c = selected;
        BigDecimal open = c.getOpenAr() != null ? c.getOpenAr() : BigDecimal.ZERO;
        return MobileDetail.stack(
                MobileDetail.hero(initials(c.getName()), c.getName(), c.getCity() + " · " + c.getNumber(),
                        tag(c.getStatus(), tone(c)), tag(c.getTier(), Tone.NEUTRAL)),
                MobileDetail.tiles()
                        .tile(VaadinIcon.PHONE, "Call", null)
                        .tile(VaadinIcon.ENVELOPE, "Message", null)
                        .tile(VaadinIcon.INVOICE, "Invoice", null)
                        .build(),
                MobileDetail.sections(
                        MobileDetail.section("Account")
                                .row("Legal name", c.getLegalName())
                                .row("VAT ID", c.getVatId())
                                .row("Industry", c.getIndustry())
                                .row("Region", c.getRegion())
                                .row("Account owner", c.getOwner())
                                .build(),
                        MobileDetail.section("Financials")
                                .row("Outstanding", MONEY.format(open), overdue(c) ? Tone.DANGER : Tone.NEUTRAL)
                                .row("ARR", MONEY.format(c.getArr() != null ? c.getArr() : BigDecimal.ZERO))
                                .row("Payment terms", c.getPaymentTerms())
                                .row("Open orders", String.valueOf(c.getOpenOrders()))
                                .row("Contacts", String.valueOf(c.getContacts()))
                                .build()));
    }

    // -------------------------------------------------------------- desktop

    private Component desktop() {
        Div root = new Div(masterPane(), selected != null ? detailPane() : new Div());
        root.addClassName("crm-split");
        return root;
    }

    private Component masterPane() {
        Div pane = new Div();
        pane.addClassName("crm-master");
        Div items = new Div();
        items.addClassName("crm-master__items");
        var search = new com.vaadin.flow.component.textfield.TextField();
        search.setPlaceholder("Search customers");
        search.setPrefixComponent(VaadinIcon.SEARCH.create());
        search.setValueChangeMode(ValueChangeMode.LAZY);
        search.setWidthFull();
        Span count = new Span();
        Runnable fill = () -> {
            items.removeAll();
            List<Customer> found = service.fetch(0, 100, search.getValue(), chipFilter, null).toList();
            count.setText(String.valueOf(found.size()));
            found.forEach(c -> items.add(masterItem(c)));
        };
        search.addValueChangeListener(e -> fill.run());
        Div title = new Div(new Span("Customers"), count);
        title.addClassName("crm-master__title");
        pane.add(title, search, filterBar(), items);
        fill.run();
        return pane;
    }

    private Component masterItem(Customer c) {
        Div row = new Div();
        row.addClassName("crm-master__item");
        if (selected != null && selected.getId().equals(c.getId())) {
            row.addClassName("crm-master__item--active");
        }
        Span av = new Span(initials(c.getName()));
        av.addClassName("crm-av");
        Div text = new Div(new Span(c.getName()), new Span(c.getNumber() + " · " + c.getCity()));
        text.addClassName("crm-master__text");
        Span status = new Span(c.getStatus());
        status.addClassNames("crm-pill", switch (tone(c)) {
        case SUCCESS -> "crm-pill--green";
        case DANGER -> "crm-pill--red";
        case WARNING -> "crm-pill--gold";
        case INFO -> "crm-pill--blue";
        default -> "crm-pill--grey";
        });
        Div side = new Div(new Span(CrmUi.amountText(c)), status);
        side.addClassName("crm-master__side");
        row.add(av, text, side);
        row.addClickListener(e -> {
            selected = c;
            render();
        });
        return row;
    }

    private Component detailPane() {
        Customer c = selected;
        Span avatar = new Span(initials(c.getName()));
        avatar.addClassNames("crm-av", "crm-av--lg");
        Div pane = new Div();
        pane.addClassName("crm-detail");
        pane.add(Components.materialHeader()
                .breadcrumb(new com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem("CRM"),
                        new com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem("Customers"),
                        new com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem(c.getName()))
                .media(avatar)
                .headline(c.getName(), tag(c.getTier(), Tone.NEUTRAL))
                .subtitle(new Span(c.getNumber() + " · " + c.getCity() + " · " + c.getRegion()))
                .trailing(iconButton(VaadinIcon.PRINT, "Print", null), iconButton(VaadinIcon.DOWNLOAD_ALT, "Download", null),
                        Components.button().text("Send via WhatsApp").icon(VaadinIcon.COMMENT).build(),
                        Components.button().text("Re-send dunning").icon(VaadinIcon.ENVELOPE).primary().build())
                .build(), tabs(c), health(c), accountCard(c));
        return pane;
    }

    private Component tabs(Customer c) {
        var tabs = new com.vaadin.flow.component.tabs.Tabs();
        for (String t : new String[] { "Overview", "Orders (" + c.getOpenOrders() + ")", "Invoices", "Activity", "Files" }) {
            tabs.add(new com.vaadin.flow.component.tabs.Tab(t));
        }
        return tabs;
    }

    private Component health(Customer c) {
        Div strip = new Div(stat("Account health", c.getOverdueDays() > 0 ? "At risk" : "Healthy"),
                stat("Open AR", CrmUi.compact(CrmUi.nz(c.getOpenAr()))), stat("Open orders", String.valueOf(c.getOpenOrders())),
                stat("ARR", CrmUi.compact(CrmUi.nz(c.getArr()))), stat("Contacts", String.valueOf(c.getContacts())));
        strip.addClassName("crm-health");
        return strip;
    }

    private static Component stat(String label, String value) {
        Div d = new Div(new Span(label), new Span(value));
        d.addClassName("crm-health__item");
        return d;
    }

    private Component accountCard(Customer c) {
        Div card = new Div(new Span("Account & terms"));
        card.addClassName("crm-card");
        Div grid = new Div();
        grid.addClassName("crm-card__grid");
        field(grid, "Legal name", c.getLegalName());
        field(grid, "VAT ID", c.getVatId());
        field(grid, "Industry", c.getIndustry());
        field(grid, "Account owner", c.getOwner());
        field(grid, "Payment terms", c.getPaymentTerms());
        field(grid, "Region", c.getRegion());
        card.add(grid);
        return card;
    }

    private static void field(Div grid, String label, String value) {
        Div f = new Div(new Span(label), new Span(value != null ? value : "—"));
        f.addClassName("crm-field");
        grid.add(f);
    }

    private static Span tag(String text, Tone tone) {
        return Components.span().text(text).styleName("md-tag").styleName(MobileDetail.toneClass(tone)).build();
    }

    private static boolean overdue(Customer c) {
        return c.getOverdueDays() > 0;
    }

    private static Tone tone(Customer c) {
        return switch (c.getStatus()) {
        case Customer.STATUS_ACTIVE -> Tone.SUCCESS;
        case Customer.STATUS_CHURN_RISK -> Tone.DANGER;
        case Customer.STATUS_TRIAL -> Tone.WARNING;
        default -> Tone.INFO;
        };
    }

    private static String initials(String name) {
        String[] parts = name.trim().split("\\s+");
        return parts.length > 1 ? ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase()
                : name.substring(0, Math.min(2, name.length())).toUpperCase();
    }
}
