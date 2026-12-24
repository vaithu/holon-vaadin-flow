package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;

import com.holonplatform.vaadin.flow.components.BeanListing;
import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.ChipGroup;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.ResponsiveDiv;
import com.iyensoft.vaadin.flow.components.StatusBadge.Variant;
import com.iyensoft.vaadin.flow.components.WidgetSize;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * A payments overview that reproduces the Payvora reference screens (KPI row, tables, toggle rules, review queue) from
 * Holon components only. It carries no colours: the active brand preset supplies them.
 */
@PageTitle("Payments \u2014 Payvora")
@Route(value = "payvora-payments", layout = DemoMainLayout.class)
public final class PayvoraPaymentsView extends ResponsiveDiv {

    private record Country(String code, String name, String volume, String share, String approval, String change,
            Variant tone) {
    }

    private record Flagged(String initials, String name, String order, String amount, String risk, Variant riskTone,
            String signal, String time) {
    }

    private record Rule(String title, String detail, boolean on) {
    }

    private static final List<Country> COUNTRIES = List.of(
            new Country("US", "United States", "$642,280", "50%", "95.1%", "+11.2%", Variant.SUCCESS),
            new Country("UK", "United Kingdom", "$256,912", "20%", "93.8%", "+9.4%", Variant.SUCCESS),
            new Country("CA", "Canada", "$128,456", "10%", "94.7%", "+14.1%", Variant.SUCCESS),
            new Country("DE", "Germany", "$102,765", "8%", "94.2%", "+6.8%", Variant.SUCCESS),
            new Country("AU", "Australia", "$77,074", "6%", "95.0%", "+18.3%", Variant.SUCCESS),
            new Country("NL", "Netherlands", "$77,073", "6%", "93.9%", "+4.2%", Variant.SUCCESS));

    private static final List<Flagged> FLAGGED = List.of(
            new Flagged("YT", "Yusuf Talbridge", "Order #MK-48204", "$648.00", "High 78", Variant.DANGER,
                    "New customer \u00b7 order over $500", "6:52 PM"),
            new Flagged("EB", "Elio Brandvold", "Order #MK-48198", "$389.00", "High 81", Variant.DANGER,
                    "3 cards tried in 8 minutes", "5:48 PM"),
            new Flagged("BA", "Benedikt Arkwright", "Order #MK-48177", "$734.90", "Medium 74", Variant.WARNING,
                    "New customer \u00b7 order over $500", "2:07 PM"),
            new Flagged("GH", "Greta Hollingworth", "Order #MK-48190", "$512.40", "Medium 72", Variant.WARNING,
                    "Shipping differs from billing", "6:31 PM"));

    private static final List<Rule> RULES = List.of(
            new Rule("Block CVC fail plus risk over 70", "96 blocked this month", true),
            new Rule("Review over $500 from new customers", "37 in review now", true),
            new Rule("Require 3DS for UK cards", "Exempt under \u00a330", true),
            new Rule("Block 5 card attempts in 10 minutes", "Card testing \u00b7 81 blocked", true),
            new Rule("Skip review for trusted customers", "Payvora AI suggests turning on", false),
            new Rule("Block card and IP country mismatch", "Would block 0.4% of payments", false));

    public PayvoraPaymentsView() {
        addClassName("app-page");
        add(header(), kpis(), body());
    }

    private Component header() {
        var title = Components.h1().text("Payments").build();
        var range = ChipGroup.create().addChip("7D").addChip("30D").addChip("MTD", true).addChip("QTD").addChip("YTD");
        var export = Components.button().text("Export").icon(LucideIcon.DOWNLOAD).primary().build();
        var actions = Responsive.flex().row().wrap().gapM().alignCenter().add(range, export).build();
        return Responsive.flex().row().wrap().gapM().alignCenter().justifyBetween().add(title, actions).build();
    }

    private Component kpis() {
        return Responsive.statRow(
                kpi("Gross volume", "$1,284,560", "12.4%", "vs $1,142,847 last period"),
                kpi("Approval rate", "94.6%", "0.6 pts", "48,920 of 51,712 payments"),
                kpi("Declined payments", "2,792", "-6.1%", "1,914 soft \u00b7 878 hard"),
                kpi("Average ticket", "$26.26", "3.7%", "Kettle Pro lifts weekend tickets"))
                .minTileWidth(150)
                .build();
    }

    private Component kpi(String label, String value, String delta, String detail) {
        return Components.highlight(label, value).valueFirst(false)
                .details(Components.span().text(detail).build())
                .suffix(Components.statusBadge("\u2197 " + delta, Variant.SUCCESS)).build();
    }

    private Component body() {
        return Components.dashboard()
                .columns(1)
                .columns(ViewMode.TABLET, 2)
                .columns(ViewMode.DESKTOP, 6)
                .gap("1rem")
                .denseLayout(true)
                .add(Components.dashboardWidget().title("By country").colspan(4).content(byCountry()).build())
                .add(Components.dashboardWidget().title("Risk rules").colspan(2).content(riskRules()).build())
                .add(Components.dashboardWidget().title("Flagged for review").size(WidgetSize.FULL)
                        .content(flagged()).build())
                .build();
    }

    private Component byCountry() {
        var listing = BeanListing.builder(Country.class, false)
                .withColumn(Country::name).header("Country").flexGrow(2).add()
                .withColumn(Country::volume).header("Volume").add()
                .withColumn(Country::share).header("Share").add()
                .withColumn(Country::approval).header("Approval").add()
                .withComponentColumn(country -> Components.statusBadge(country.change(), country.tone()))
                        .header("Change").add()
                .items(query -> COUNTRIES.stream().skip(query.getOffset()).limit(query.getLimit()),
                        query -> COUNTRIES.size())
                .build();
        listing.setMobileColumn(country -> Responsive.flex().column().gapS()
                .add(Components.span().text(country.name() + " · " + country.code()).build(),
                        Components.span().text(country.volume() + " · " + country.share()
                                + " share · " + country.approval() + " approval").build(),
                        Components.statusBadge(country.change(), country.tone()))
                .build());
        listing.setMobileHeader("Country");
        Responsive.cardsOnMobile(listing, this);
        listing.addThemeVariants(GridVariant.LUMO_NO_BORDER);
        listing.getComponent().addClassName("grid--bare");
        ((Grid<?>) listing.getComponent()).setAllRowsVisible(true);
        return listing.getComponent();
    }

    private Component riskRules() {
        var list = Responsive.flex().column().gapM();
        RULES.forEach(rule -> list.add(ruleRow(rule)));
        return list.build();
    }

    private Component ruleRow(Rule rule) {
        var text = Responsive.flex().column().gapS()
                .add(Components.span().text(rule.title()).build(), Components.span().text(rule.detail()).build())
                .build();
        var toggle = Input.switch_().withValue(rule.on()).build().getComponent();
        return Responsive.flex().row().wrap().gapM().justifyBetween().alignCenter().add(text, toggle).build();
    }

    private Component flagged() {
        var listing = BeanListing.builder(Flagged.class, false)
                .withColumn(Flagged::name).header("Customer").flexGrow(2).add()
                .withColumn(Flagged::amount).header("Amount").add()
                .withComponentColumn(flagged -> Components.statusBadge(flagged.risk(), flagged.riskTone()))
                        .header("Risk").add()
                .withColumn(Flagged::signal).header("Signals").flexGrow(3).add()
                .withColumn(Flagged::time).header("Flagged").add()
                .withComponentColumn(flagged -> decision()).header("Decision").add()
                .items(query -> FLAGGED.stream().skip(query.getOffset()).limit(query.getLimit()),
                        query -> FLAGGED.size())
                .build();
        listing.setMobileColumn(flagged -> Responsive.flex().column().gapS()
                .add(Responsive.flex().row().wrap().gapM().justifyBetween()
                                .add(Components.span().text(flagged.name() + " · " + flagged.order()).build(),
                                        Components.span().text(flagged.amount()).build())
                                .build(),
                        Responsive.flex().row().wrap().gapM().justifyBetween()
                                .add(Components.statusBadge(flagged.risk(), flagged.riskTone()),
                                        Components.span().text(flagged.signal()).build())
                                .build(),
                        decision())
                .build());
        listing.setMobileHeader("Flagged payments");
        Responsive.cardsOnMobile(listing, this);
        listing.addThemeVariants(GridVariant.LUMO_NO_BORDER);
        listing.getComponent().addClassName("grid--bare");
        ((Grid<?>) listing.getComponent()).setAllRowsVisible(true);
        return listing.getComponent();
    }

    private Component decision() {
        var block = Components.button().text("Block").small().build();
        var approve = Components.button().text("Approve").small().primary().build();
        return Components.layout().horizontal().spacing().add(block, approve).build();
    }
}
