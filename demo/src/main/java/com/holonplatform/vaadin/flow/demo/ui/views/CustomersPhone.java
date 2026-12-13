package com.holonplatform.vaadin.flow.demo.ui.views;


import java.util.Map;

import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import com.holonplatform.vaadin.flow.demo.data.service.CustomerService;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.MobileDetail.Platform;
import com.iyensoft.vaadin.flow.components.MobileDetail.Tone;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;

/**
 * Phone screens of the Customers view (list, then detail), composed from {@link MobileDetail} blocks following the
 * iOS and Android mockups. One screen at a time with the tab bar.
 */
final class CustomersPhone extends Div {

    private static final Map<String, QueryFilter> FILTERS = new java.util.LinkedHashMap<>();
    static {
        FILTERS.put("All", null);
        FILTERS.put("Active", CustomerService.STATUS.eq(Customer.STATUS_ACTIVE));
        FILTERS.put("Overdue", CustomerService.OVERDUE_DAYS.gt(0));
    }

    private final transient CustomerService service;
    private Customer selected;
    private String filter = "All";
    private String search = "";

    CustomersPhone(CustomerService service) {
        this.service = service;
        render();
    }

    private void render() {
        removeAll();
        Div root = MobileDetail.root(true);
        if (selected == null) {
            root.add(MobileDetail.screen(listBody()), tabBar());
            if (!ios()) {
                root.add(MobileDetail.fab("Add customer", CustomersPhone::create));
            }
        } else {
            root.add(MobileDetail.screen(
                    MobileDetail.topBar(MobileDetail.backButton("Customers", () -> open(null)),
                            MobileDetail.moreButton(null)),
                    detailBody(selected)), tabBar());
        }
        add(root);
    }

    private void open(Customer customer) {
        selected = customer;
        render();
    }

    private static void create() {
        UI.getCurrent().navigate(CustomersNewView.class);
    }

    private static boolean ios() {
        return MobileDetail.platform() == Platform.IOS;
    }

    private static Component tabBar() {
        return MobileDetail.tabBar()
                .tab(VaadinIcon.HOME, "Home", false, null)
                .tab(VaadinIcon.USERS, "Customers", true, null)
                .tab(VaadinIcon.CUBE, "Orders", false, null)
                .build();
    }

    private Component listBody() {
        Div body = new Div();
        var searchField = MobileDetail.search("Search customers");
        searchField.setValue(search);
        searchField.addValueChangeListener(e -> {
            search = e.getValue();
            render();
        });
        if (ios()) {
            body.add(MobileDetail.topBar(null, MobileDetail.iconButton(VaadinIcon.PLUS, "Add customer", CustomersPhone::create)),
                    MobileDetail.title("Customers"), searchField);
        } else {
            body.add(MobileDetail.topBar(MobileDetail.iconButton(VaadinIcon.MENU, "Menu", null),
                    MobileDetail.iconButton(VaadinIcon.SEARCH, "Search", null)), MobileDetail.title("Customers"));
        }
        var customers = service.fetch(0, 200, search.isBlank() ? null : search, FILTERS.get(filter), null).toList();
        body.add(MobileDetail.filter(FILTERS.keySet().toArray(String[]::new), filter, f -> {
            filter = f;
            render();
        }), MobileDetail.caption(customers.size() + " customers"),
                MobileDetail.list(customers.stream().map(c -> MobileDetail.listRow(UIUtils.initials(c.getName()),
                        c.getName(), c.getCity(), (c.getOpenAr() == null || c.getOpenAr().signum() == 0 ? "Settled" : UIUtils.formatMoney(c.getOpenAr(), "EUR")), rowTone(c), () -> open(c)))
                        .toArray(Component[]::new)));
        return body;
    }

    private static Tone rowTone(Customer c) {
        if (c.getOverdueDays() > 0) {
            return Tone.DANGER;
        }
        return (c.getOpenAr() == null || c.getOpenAr().signum() == 0) ? Tone.INFO : Tone.NEUTRAL;
    }

    private static Component detailBody(Customer c) {
        var account = MobileDetail.section("Account")
                .row("Outstanding", UIUtils.formatMoney(c.getOpenAr(), "EUR"), c.getOverdueDays() > 0 ? Tone.DANGER : Tone.NEUTRAL)
                .row("ARR", UIUtils.formatMoney(c.getArr(), "EUR"))
                .row("Payment terms", c.getPaymentTerms())
                .row("Industry", c.getIndustry())
                .row("Account owner", c.getOwner());
        var orders = MobileDetail.section("Orders")
                .row("Open orders", String.valueOf(c.getOpenOrders()))
                .row("Contacts", String.valueOf(c.getContacts()));
        return MobileDetail.stack(
                MobileDetail.hero(UIUtils.initials(c.getName()), c.getName(), c.getCity() + " · " + c.getNumber(),
                        MobileDetail.tag(c.getOverdueDays() > 0 ? c.getOverdueDays() + "d overdue" : c.getStatus(),
                                c.getOverdueDays() > 0 ? Tone.DANGER : MobileDetail.toneOf(CustomersListView.STATUS_TONES.get(c.getStatus())))),
                MobileDetail.tiles()
                        .tile(VaadinIcon.PHONE, "Call", null)
                        .tile(VaadinIcon.ENVELOPE, "Message", null)
                        .tile(VaadinIcon.INVOICE, "Invoice", null)
                        .build(),
                MobileDetail.sections(account.build(), orders.build()));
    }
}
