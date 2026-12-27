package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;


import java.util.List;

import com.holonplatform.vaadin.flow.demo.data.entity.Customer;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.components.DetailSyncAware;
import com.iyensoft.vaadin.flow.components.Empty;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.KeyValueList;
import com.iyensoft.vaadin.flow.components.builders.LazyTabsBuilder;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

/**
 * Customer detail content: a hero strip and tabs, each tab built from existing components.
 */
final class CustomersDetailPane extends Div implements DetailSyncAware<Customer> {

    private final HeroStrip hero = Components.heroStrip().variant(HeroStrip.Variant.DARK).fullWidth().build();
    private final KeyValueList account = Components.keyValueList().asFields();
    private final KeyValueList financials = Components.keyValueList().asFields();

    CustomersDetailPane() {
        Div tabs = Components.div().fullWidth().build();
        LazyTabsBuilder.create(tabs)
                .withEagerTab("Overview", Components.div().fullWidth()
                        .add(Components.detailPanel("Account").content(account).build(),
                                Components.detailPanel("Financials").content(financials).build())
                        .build())
                .withLazyTab("Orders", () -> placeholder("No open orders"))
                .withLazyTab("Invoices", () -> placeholder("No invoices"))
                .withLazyTab("Activity", () -> placeholder("No activity recorded"))
                .withLazyTab("Files", () -> placeholder("No files uploaded"));
        Components.configure(this).fullWidth().add(hero, tabs);
    }

    @Override
    public void onItemSelected(Customer c) {
        hero.setCells(List.of(
                cell("Account health", c.getOverdueDays() > 0 ? "At risk" : "Healthy"),
                cell("Open AR", UIUtils.formatMoneyCompact(c.getOpenAr(), "EUR")),
                cell("Open orders", String.valueOf(c.getOpenOrders())),
                cell("ARR", UIUtils.formatMoneyCompact(c.getArr(), "EUR")),
                cell("Contacts", String.valueOf(c.getContacts()))));

        account.clearItems();
        account.addItem("Legal name", c.getLegalName());
        account.addItem("VAT ID", c.getVatId());
        account.addItem("Industry", c.getIndustry());
        account.addItem("Region", c.getRegion());
        account.addItem("Account owner", c.getOwner());

        financials.clearItems();
        Span outstanding = new Span(UIUtils.formatMoney(c.getOpenAr(), "EUR"));
        if (c.getOverdueDays() > 0) {
            outstanding.addClassName(CssClasses.CLASS_CRM_NUM_WARN);
        }
        financials.addItem("Outstanding", outstanding);
        financials.addItem("ARR", UIUtils.formatMoney(c.getArr(), "EUR"));
        financials.addItem("Payment terms", c.getPaymentTerms());
        financials.addItem("Open orders", String.valueOf(c.getOpenOrders()));
        financials.addItem("Contacts", String.valueOf(c.getContacts()));
    }

    private static HeroStrip.Cell cell(String label, String value) {
        return new HeroStrip.Cell(label, value, null, false, HeroStrip.ValueVariant.DEFAULT);
    }

    private static Div placeholder(String title) {
        Div box = new Div();
        box.add(Empty.builder().title(title).description("Nothing to show for this customer yet.").build());
        return box;
    }
}
