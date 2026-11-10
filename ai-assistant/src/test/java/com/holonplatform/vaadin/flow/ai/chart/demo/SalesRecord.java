package com.holonplatform.vaadin.flow.ai.chart.demo;

import java.util.List;

/**
 * Sample bean used by the {@link ChartJsAIDemoView} demo.
 *
 * <p>In a real application this would be a Holon bean (or {@code PropertyBox}) read through a
 * {@code Datastore}; here it is a plain record with a small in-memory dataset so the demo can run
 * without a database.
 *
 * @param region the sales region (a chart-groupable dimension)
 * @param tier   the customer tier (a chart-groupable dimension)
 * @param amount the order amount (an aggregatable measure)
 */
public record SalesRecord(String region, String tier, double amount) {

    /** Property name of {@link #region()}, whitelisted as a group-by dimension. */
    public static final String REGION = "region";

    /** Property name of {@link #tier()}, whitelisted as a group-by dimension. */
    public static final String TIER = "tier";

    /** Property name of {@link #amount()}, whitelisted as an aggregatable measure. */
    public static final String AMOUNT = "amount";

    /**
     * Returns the demo dataset.
     *
     * @return a fixed, in-memory list of sales records
     */
    public static List<SalesRecord> sampleData() {
        return List.of(
                new SalesRecord("North", "Gold", 1200.00),
                new SalesRecord("North", "Silver", 300.00),
                new SalesRecord("North", "Gold", 800.00),
                new SalesRecord("South", "Silver", 450.00),
                new SalesRecord("South", "Bronze", 150.00),
                new SalesRecord("East", "Gold", 2000.00),
                new SalesRecord("East", "Bronze", 100.00),
                new SalesRecord("West", "Silver", 650.00));
    }

}
