package com.holonplatform.vaadin.flow.demo.data.service;

import java.util.HashMap;
import java.util.Map;

import com.holonplatform.core.beans.BeanDataTarget;
import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.PathProperty;

/**
 * Row count per value of one column, read from a single live {@code GROUP BY} query by {@link #load}. It is a
 * snapshot: hold one for the whole render and read several counts from it, instead of one query for each.
 */
public final class GroupedCounts {

    private final Map<String, Long> counts;

    private GroupedCounts(Map<String, Long> counts) {
        this.counts = counts;
    }

    /** A snapshot over counts already read, for a service that reads count and total in one query. */
    public static GroupedCounts of(Map<String, Long> counts) {
        return new GroupedCounts(Map.copyOf(counts));
    }

    /** Runs the grouped query now. */
    public static GroupedCounts load(Datastore datastore, Class<?> beanType, PathProperty<String> column) {
        var count = column.count();
        Map<String, Long> result = new HashMap<>();
        datastore.query(BeanDataTarget.of(beanType)).aggregate(column).list(column, count).forEach(
                row -> result.put(row.getValue(column), row.getValue(count) == null ? 0L : row.getValue(count)));
        return new GroupedCounts(Map.copyOf(result));
    }

    /** The count per column value; a value with no rows is absent, so read it with {@code getOrDefault(v, 0L)}. */
    public Map<String, Long> get() {
        return counts;
    }

    /** Sum of the counts of the given values. */
    public long of(String... values) {
        long sum = 0;
        for (String value : values) {
            sum += counts.getOrDefault(value, 0L);
        }
        return sum;
    }

    /** Count of every row (the sum of all groups). */
    public long total() {
        return counts.values().stream().mapToLong(Long::longValue).sum();
    }
}
