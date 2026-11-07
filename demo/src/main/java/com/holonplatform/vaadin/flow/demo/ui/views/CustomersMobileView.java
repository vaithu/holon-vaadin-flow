package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;

import com.holonplatform.vaadin.flow.components.Input;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.MobileDetail;
import com.iyensoft.vaadin.flow.components.MobileDetail.Platform;
import com.iyensoft.vaadin.flow.components.MobileDetail.Tone;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;

/**
 * The Customers list, customer detail and New customer form, built only from {@link MobileDetail} blocks and Holon
 * builders. One state (screen, selected customer, filter) and two trees: on a phone one screen at a time with a tab bar,
 * on a desktop the master list beside the detail. The tree is rebuilt when the view mode crosses the phone boundary.
 */
public class CustomersMobileView extends Div {

    public enum Screen {
        LIST, DETAIL, FORM
    }

    private record Order(String number, String date, String amount, String status, Tone tone) {
    }

    private record Customer(String initials, String name, String city, String outstanding, Tone tone, String email, String owner) {
    }

    private static final List<Order> ORDERS = List.of(
            new Order("SO-2045", "2 Oct", "₹82,000", "Overdue", Tone.DANGER),
            new Order("SO-2040", "18 Sep", "₹42,000", "Overdue", Tone.DANGER));

    private static final List<Customer> CUSTOMERS = List.of(
            new Customer("LT", "Lakshmi Textiles", "Tiruppur", "₹1,24,000", Tone.DANGER, "accounts@lakshmitextiles.in", "Karthik R"),
            new Customer("AM", "Asha Menon", "Chennai", "₹42,500", Tone.DANGER, "asha@menon.in", "Karthik R"),
            new Customer("MI", "Meera Iyer", "Coimbatore", "₹18,200", Tone.NEUTRAL, "meera@iyer.in", "Divya S"),
            new Customer("SA", "Senthil Agencies", "Erode", "₹9,800", Tone.NEUTRAL, "hello@senthil.in", "Divya S"),
            new Customer("RK", "Ravi Kumar", "Madurai", "Settled", Tone.INFO, "ravi@kumar.in", "Karthik R"),
            new Customer("FB", "Farida Begum", "Trichy", "Settled", Tone.INFO, "farida@begum.in", "Divya S"),
            new Customer("DP", "Dev Patel", "Salem", "Settled", Tone.INFO, "dev@patel.in", "Karthik R"));

    private static final String[] FILTERS = { "All", "Active", "Overdue" };

    private Screen screen;
    private Customer selected = CUSTOMERS.get(0);
    private String filter = "All";
    private boolean mobile;

    public CustomersMobileView(Screen initial) {
        super();
        this.screen = initial;
        this.mobile = ViewModeContext.getCurrent().isMobile();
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

    private void go(Screen next) {
        screen = next;
        render();
    }

    private static boolean ios() {
        return MobileDetail.platform() == Platform.IOS;
    }

    // ---------------------------------------------------------------- phone

    private Component phone() {
        Div root = MobileDetail.root(true);
        switch (screen) {
        case LIST -> {
            root.add(MobileDetail.screen(listBody()), tabBar());
            if (!ios()) {
                root.add(MobileDetail.fab("Add customer", () -> go(Screen.FORM)));
            }
        }
        case DETAIL -> root.add(MobileDetail.screen(backBar(), detailBody()), tabBar());
        case FORM -> root.add(MobileDetail.screen(backBar(), formBody()),
                MobileDetail.stickyActions(button("Discard", Screen.LIST), button("Save customer", Screen.LIST)));
        }
        return root;
    }

    private Component tabBar() {
        return MobileDetail.tabBar()
                .tab(VaadinIcon.HOME_O, "Home", false, null)
                .tab(VaadinIcon.USERS, "Customers", true, null)
                .tab(VaadinIcon.CUBE, "Orders", false, null)
                .build();
    }

    private Component backBar() {
        return MobileDetail.topBar(MobileDetail.backButton("Customers", () -> go(Screen.LIST)), MobileDetail.moreButton(null));
    }

    private Component listBody() {
        Div body = new Div();
        if (ios()) {
            body.add(MobileDetail.topBar(null, MobileDetail.iconButton(VaadinIcon.PLUS, "Add customer", () -> go(Screen.FORM))),
                    MobileDetail.title("Customers"), MobileDetail.search("Search customers"));
        } else {
            body.add(MobileDetail.topBar(MobileDetail.iconButton(VaadinIcon.MENU, "Menu", null),
                    MobileDetail.iconButton(VaadinIcon.SEARCH, "Search", null)), MobileDetail.title("Customers"));
        }
        body.add(filterBar(), MobileDetail.caption(CUSTOMERS.size() + " customers"), MobileDetail.list(rows(false)));
        return body;
    }

    private Component filterBar() {
        return MobileDetail.filter(FILTERS, filter, f -> {
            filter = f;
            render();
        });
    }

    private Component[] rows(boolean markSelected) {
        return CUSTOMERS.stream().filter(this::matchesFilter).map(c -> {
            Div row = MobileDetail.listRow(c.initials(), c.name(), c.city(), c.outstanding(), c.tone(), () -> {
                selected = c;
                go(Screen.DETAIL);
            });
            return markSelected && c == selected ? MobileDetail.selected(row) : row;
        }).toArray(Component[]::new);
    }

    private boolean matchesFilter(Customer c) {
        return switch (filter) {
        case "Overdue" -> c.tone() == Tone.DANGER;
        case "Active" -> c.tone() != Tone.INFO;
        default -> true;
        };
    }

    // --------------------------------------------------------------- detail

    private Component detailBody() {
        Customer c = selected;
        var orders = MobileDetail.section("Orders");
        ORDERS.forEach(o -> orders.item(o.number(), o.date(), o.amount(), MobileDetail.tag(o.status(), o.tone())));

        return MobileDetail.stack(
                MobileDetail.hero(c.initials(), c.name(), c.city() + " · customer since 2022", MobileDetail.tag("Overdue", Tone.DANGER)),
                MobileDetail.tiles()
                        .tile(VaadinIcon.PHONE, "Call", null)
                        .tile(VaadinIcon.ENVELOPE_O, "Message", null)
                        .tile(VaadinIcon.INVOICE, "Invoice", null)
                        .build(),
                MobileDetail.sections(
                        MobileDetail.section("Account")
                                .row("Outstanding", c.outstanding(), Tone.DANGER)
                                .row("Credit limit", "₹3,00,000")
                                .row("Phone", "+91 98420 11823")
                                .row("Email", c.email())
                                .row("Account owner", c.owner())
                                .build(),
                        orders.build()));
    }

    // ----------------------------------------------------------------- form

    private Component formBody() {
        Input<String> name = Components.input.string().label("Account name").clearButtonVisible(true).fullWidth().build();
        name.setValue("Atelier Tremblay");
        Input<String> legal = Components.input.string().label("Legal name").clearButtonVisible(true).fullWidth().build();
        legal.setValue("Atelier Tremblay GmbH");
        Input<String> id = Components.input.string().label("Account ID").readOnly(true).fullWidth().build();
        id.setValue("AT-00287");
        if (ios()) {
            name.getComponent().getElement().setProperty("helperText", "Available · no duplicate");
            MobileDetail.valid(name.getComponent());
            id.getComponent().getElement().setProperty("helperText", "Auto-assigned · cannot be changed");
        }

        var options = (ios() ? MobileDetail.section("Options") : MobileDetail.section((String) null))
                .add(MobileDetail.switchRow("Key account", "Shown first in reports", true, v -> {
                }));

        return MobileDetail.stack(
                MobileDetail.title("Atelier Tremblay"),
                MobileDetail.statusRow(MobileDetail.tag("Unsaved draft", Tone.WARNING)),
                MobileDetail.hint("Required fields are marked with *"),
                MobileDetail.section("Step 1 of 6 · Organization")
                        .add(MobileDetail.identityRow("AT", MobileDetail.chip("Initials", null), MobileDetail.chip("Upload logo", null)),
                                name.getComponent(), legal.getComponent(), id.getComponent())
                        .build(),
                options.build(),
                MobileDetail.section("Next steps")
                        .add(MobileDetail.navRow("2", "Contacts", "People at this company"),
                                MobileDetail.navRow("3", "Billing", "Tax details and terms"),
                                MobileDetail.navRow("4", "Delivery", "Addresses and carriers"))
                        .build());
    }

    private Button button(String text, Screen target) {
        return Components.button().text(text).withClickListener(e -> go(target)).build();
    }

    // -------------------------------------------------------------- desktop

    private Component desktop() {
        Button add = MobileDetail.primaryAction("New customer", VaadinIcon.PLUS, () -> go(Screen.FORM));
        Component head = MobileDetail.masterHead(MobileDetail.title("Customers"), add, MobileDetail.search("Search customers"), filterBar());

        Component detail = screen == Screen.FORM
                ? MobileDetail.stack(formBody(), MobileDetail.stickyActions(button("Discard", Screen.DETAIL), button("Save customer", Screen.DETAIL)))
                : detailBody();

        Div root = MobileDetail.root(false);
        root.add(MobileDetail.master(head, MobileDetail.caption(CUSTOMERS.size() + " customers"), MobileDetail.list(rows(true))),
                MobileDetail.detail(detail));
        return root;
    }
}
