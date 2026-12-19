package com.iyensoft.vaadin.flow.components;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * The figures of one render of a list's statistics, declared with {@code kpi(name, query)} on the list builder. A
 * query runs the first time its figure is read and is reused for the rest of that render, so a card and a summary
 * that show the same figure cost one statement. Nothing is kept between renders: every render reads the database.
 */
public final class Kpis {

    private final Map<String, Supplier<?>> queries;
    private final Map<String, Object> values = new HashMap<>();

    public Kpis(Map<String, Supplier<?>> queries) {
        this.queries = Objects.requireNonNull(queries);
    }

    /**
     * The value of a declared figure.
     * @param name the name given to {@code kpi(name, query)}
     * @param type the expected type
     * @throws IllegalArgumentException when no figure has that name
     */
    public <V> V get(String name, Class<V> type) {
        if (!values.containsKey(name)) {
            Supplier<?> query = queries.get(name);
            if (query == null) {
                throw new IllegalArgumentException("No kpi named '" + name + "'");
            }
            values.put(name, query.get());
        }
        return type.cast(values.get(name));
    }

    /** A figure that is a row count; a missing value reads as zero. */
    public long count(String name) {
        Number number = get(name, Number.class);
        return number == null ? 0 : number.longValue();
    }
}
