package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.data.service.StockAlertService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.ThresholdAlertListing;
import com.iyensoft.vaadin.flow.components.ThresholdAlertListing.Presentation;
import com.iyensoft.vaadin.flow.components.ThresholdAlertListing.Row;
import com.iyensoft.vaadin.flow.components.ThresholdAlertListing.Summary;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.util.List;

/**
 * Inventory and finance declarations using the same core threshold listing.
 */
@PageTitle("Threshold Breakdown Listing – Holon Demo")
@Route(value = "threshold-breakdown-listing", layout = DemoMainLayout.class)
public class ThresholdBreakdownListingDemoView extends Div {

    private static final List<Row> STOCK_ROWS = List.of(
            Row.breakdown("B", "Warehouse B · Hamburg", "Bay 3 · Shelf C · Bin 12",
                    8, 40, 80, "8", "on hand", "40", "Below ROP", AccentColor.WARNING),
            Row.breakdown("C", "Warehouse C · Munich", "Bay 5 · Shelf A · Bin 04",
                    4, 40, 80, "4", "on hand", "40", "Below ROP", AccentColor.WARNING),
            Row.breakdown("A", "Warehouse A · Berlin", "—",
                    0, 40, 80, "0", "on hand", "40", "Empty", null));

    private static final List<Row> BUDGET_ROWS = List.of(
            Row.breakdown("M", "Marketing", "Monthly budget", 80_000, 100_000, 120_000,
                    "$80,000", "spent", "$100,000", "Within budget", AccentColor.SUCCESS),
            Row.breakdown("E", "Engineering", "Monthly budget", 108_000, 100_000, 120_000,
                    "$108,000", "spent", "$100,000", "Over budget", AccentColor.ERROR));

    public ThresholdBreakdownListingDemoView(StockAlertService service) {
        addClassName(CssClasses.CLASS_APP_VIEW);
        add(new H1("Threshold breakdowns with ListingBundle"),
                new Paragraph("One core API owns both presentations, responsive Lit templates and lazy listings. "
                        + "Applications supply data, business labels, report-wide summaries and action behavior."));

        add(Components.thresholdListing()
                .title("Database-backed low-stock alerts")
                .search("Search SKU, item or warehouse")
                .fetch((query, search, sort) -> service.fetchRows(query.getOffset(), query.getLimit(), search))
                .onAction((row, action) -> Notification.show(
                        (action == ThresholdAlertListing.Action.PRIMARY
                                ? row.primaryAction() : row.secondaryAction()) + " · " + row.code()))
                .build());

        add(Components.thresholdListing()
                .presentation(Presentation.BREAKDOWN)
                .title("Stock by location")
                .headers("Warehouse / location", "On hand", "Level / threshold", "Status")
                .height("280px")
                .summary(AccentColor.WARNING, () -> new Summary("Total on hand", "12", "Need 68 more"))
                .fetch((query, search, sort) -> STOCK_ROWS.stream().skip(query.getOffset()).limit(query.getLimit()))
                .build());

        add(Components.thresholdListing()
                .presentation(Presentation.BREAKDOWN)
                .title("Department budgets")
                .headers("Department", "Spend", "Level / threshold", "Status")
                .height("220px")
                .summary(AccentColor.SUCCESS, () -> new Summary("Total spend", "$188,000", "$12k remaining"))
                .fetch((query, search, sort) -> BUDGET_ROWS.stream().skip(query.getOffset()).limit(query.getLimit()))
                .build());
    }
}
