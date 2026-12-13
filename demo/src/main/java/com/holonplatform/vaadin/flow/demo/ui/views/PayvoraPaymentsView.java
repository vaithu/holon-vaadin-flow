package com.holonplatform.vaadin.flow.demo.ui.views;

import java.util.List;

import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.ChipGroup;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.components.StatusBadge.Variant;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Switch;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

/**
 * A payments overview that reproduces the Payvora reference screens (KPI row, tables, toggle rules, review queue) from
 * Holon components only. It carries no colours: the active brand preset supplies them.
 */
@PageTitle("Payments \u2014 Payvora")
@Route(value = "payvora-payments", layout = DemoMainLayout.class)
public final class PayvoraPaymentsView extends Div {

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
        var title = new H1("Payments");
        var range = ChipGroup.create().addChip("7D").addChip("30D").addChip("MTD", true).addChip("QTD").addChip("YTD");
        var export = new Button("Export", VaadinIcon.DOWNLOAD_ALT.create());
        export.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        var actions = new HorizontalLayout(range, export);
        actions.setAlignItems(FlexComponent.Alignment.CENTER);
        var row = new HorizontalLayout(title, actions);
        row.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        row.setAlignItems(FlexComponent.Alignment.CENTER);
        return row;
    }

    private Component kpis() {
        return Responsive.statRow(
                kpi("Gross volume", "$1,284,560", "12.4%", "vs $1,142,847 last period"),
                kpi("Approval rate", "94.6%", "0.6 pts", "48,920 of 51,712 payments"),
                kpi("Declined payments", "2,792", "-6.1%", "1,914 soft \u00b7 878 hard"),
                kpi("Average ticket", "$26.26", "3.7%", "Kettle Pro lifts weekend tickets")).build();
    }

    private Component kpi(String label, String value, String delta, String detail) {
        return Components.highlight(label, value).valueFirst(false).details(new Span(detail))
                .suffix(Components.statusBadge("\u2197 " + delta, Variant.SUCCESS)).build();
    }

    private Component body() {
        var left = byCountry();
        var right = riskRules();
        var row = new HorizontalLayout(left, right);
        row.setWidthFull();
        row.setFlexGrow(3, left);
        row.setFlexGrow(2, right);
        row.setAlignItems(FlexComponent.Alignment.START);
        var column = new VerticalLayout(row, flagged());
        column.setPadding(false);
        column.setWidth(null);
        return column;
    }

    private Component byCountry() {
        Grid<Country> grid = bareGrid();
        grid.addColumn(Country::name).setHeader("Country").setFlexGrow(2);
        grid.addColumn(Country::volume).setHeader("Volume");
        grid.addColumn(Country::share).setHeader("Share");
        grid.addColumn(Country::approval).setHeader("Approval");
        grid.addComponentColumn(c -> Components.statusBadge(c.change(), c.tone())).setHeader("Change");
        grid.setItems(COUNTRIES);
        grid.setAllRowsVisible(true);
        return Components.panel().header("By country").content(grid).build();
    }

    private Component riskRules() {
        var list = new VerticalLayout();
        list.setPadding(false);
        RULES.forEach(r -> list.add(ruleRow(r)));
        return Components.panel().header("Risk rules").content(list).build();
    }

    private Component ruleRow(Rule rule) {
        var text = new Div(new Span(rule.title()));
        text.add(new Div(new Span(rule.detail())));
        var toggle = new Switch(rule.on());
        var row = new HorizontalLayout(text, toggle);
        row.setWidthFull();
        row.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        row.setAlignItems(FlexComponent.Alignment.CENTER);
        return row;
    }

    private Component flagged() {
        Grid<Flagged> grid = bareGrid();
        grid.addColumn(Flagged::name).setHeader("Customer").setFlexGrow(2);
        grid.addColumn(Flagged::amount).setHeader("Amount");
        grid.addComponentColumn(f -> Components.statusBadge(f.risk(), f.riskTone())).setHeader("Risk");
        grid.addColumn(Flagged::signal).setHeader("Signals").setFlexGrow(3);
        grid.addColumn(Flagged::time).setHeader("Flagged");
        grid.addComponentColumn(f -> decision()).setHeader("Decision");
        grid.setItems(FLAGGED);
        grid.setAllRowsVisible(true);
        return Components.panel().header("Flagged for review").content(grid).build();
    }

    private Component decision() {
        var block = new Button("Block");
        block.addThemeVariants(ButtonVariant.LUMO_SMALL);
        var approve = new Button("Approve");
        approve.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_PRIMARY);
        return new HorizontalLayout(block, approve);
    }

    private static <T> Grid<T> bareGrid() {
        Grid<T> grid = new Grid<>();
        grid.addClassName("grid--bare");
        grid.addThemeVariants(GridVariant.LUMO_NO_BORDER);
        return grid;
    }
}
