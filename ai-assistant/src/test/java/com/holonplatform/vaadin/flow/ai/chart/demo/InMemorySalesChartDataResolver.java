package com.holonplatform.vaadin.flow.ai.chart.demo;

import com.holonplatform.vaadin.flow.ai.chart.ChartQuerySpec;
import com.holonplatform.vaadin.flow.ai.chart.ChartQuerySpec.ChartDataResolver;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Demo {@link ChartDataResolver} that aggregates the in-memory {@link SalesRecord} dataset.
 *
 * <p>It stands in for the production implementation, which would run the same group-by/aggregate
 * through a Holon {@code Datastore}, for example:
 *
 * <pre>{@code
 * public Map<String, Number> resolve(ChartQuerySpec spec) {
 *     PathProperty<String> groupBy = properties.get(spec.groupByProperty());
 *     PathProperty<Double> measure = properties.get(spec.aggregateProperty());
 *     Property<? extends Number> aggregate = switch (spec.operation()) {
 *         case COUNT -> groupBy.count();
 *         case SUM   -> measure.sum();
 *         case AVG   -> measure.avg();
 *         case MIN   -> measure.min();
 *         case MAX   -> measure.max();
 *     };
 *     return datastore.query(TARGET).aggregate(Aggregation.builder().path(groupBy).build())
 *             .stream(groupBy, aggregate)
 *             .collect(Collectors.toMap(pb -> pb.getValue(groupBy), pb -> pb.getValue(aggregate),
 *                     (a, b) -> a, LinkedHashMap::new));
 * }
 * }</pre>
 *
 * <p>Note that the {@code groupByProperty} / {@code aggregateProperty} names have already been
 * validated against the controller's whitelist, so they can be safely mapped to properties here —
 * no LLM-authored SQL ever reaches the data layer.
 */
public final class InMemorySalesChartDataResolver implements ChartDataResolver {

    private final List<SalesRecord> records;

    /**
     * Constructor using the {@link SalesRecord#sampleData() sample dataset}.
     */
    public InMemorySalesChartDataResolver() {
        this(SalesRecord.sampleData());
    }

    /**
     * Constructor.
     *
     * @param records the records to aggregate (not null)
     */
    public InMemorySalesChartDataResolver(List<SalesRecord> records) {
        this.records = List.copyOf(records);
    }

    @Override
    public Map<String, Number> resolve(ChartQuerySpec spec) {
        Function<SalesRecord, String> grouper = switch (spec.groupByProperty()) {
            case SalesRecord.REGION -> SalesRecord::region;
            case SalesRecord.TIER -> SalesRecord::tier;
            default -> throw new IllegalArgumentException(
                    "Unsupported group-by property: " + spec.groupByProperty());
        };

        // Group into a TreeMap for a stable, alphabetical category order, then preserve that order.
        Map<String, List<SalesRecord>> grouped = records.stream()
                .collect(Collectors.groupingBy(grouper, TreeMap::new, Collectors.toList()));

        Map<String, Number> result = new LinkedHashMap<>();
        grouped.forEach((label, group) -> result.put(label, aggregate(spec, group)));
        return result;
    }

    private static Number aggregate(ChartQuerySpec spec, List<SalesRecord> group) {
        return switch (spec.operation()) {
            case COUNT -> group.size();
            case SUM -> group.stream().mapToDouble(SalesRecord::amount).sum();
            case AVG -> group.stream().mapToDouble(SalesRecord::amount).average().orElse(0d);
            case MIN -> group.stream().map(SalesRecord::amount).min(Comparator.naturalOrder()).orElse(0d);
            case MAX -> group.stream().map(SalesRecord::amount).max(Comparator.naturalOrder()).orElse(0d);
        };
    }

}
