package com.iyensoft.vaadin.flow.lines;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The document state that decides which line columns, tax components and discounts apply, for example the country,
 * the document type, the place of supply and the customer. Keys are free text so an application can add its own; the
 * common ones are constants here.
 *
 * @param values the context values by key
 */
public record LineContext(Map<String, String> values) {

    /** ISO country code of the seller, e.g. {@code IN}, {@code DE}, {@code US}. */
    public static final String COUNTRY = "country";
    /** Document type, e.g. {@code QUOTATION}, {@code INVOICE}. */
    public static final String DOCUMENT_TYPE = "docType";
    /** Place of supply, e.g. {@code INTRA} or {@code INTER} for Indian GST. */
    public static final String PLACE_OF_SUPPLY = "placeOfSupply";
    /** Customer identifier, used by discount agreements. */
    public static final String CUSTOMER = "customer";
    /** Document date in ISO format, used for validity periods. */
    public static final String DATE = "date";
    /** ISO 4217 currency code of the document, e.g. {@code INR}. */
    public static final String CURRENCY = "currency";

    /** Matches every value of a condition key. */
    public static final String ANY = "*";

    public LineContext {
        values = Collections.unmodifiableMap(new LinkedHashMap<>(values == null ? Map.of() : values));
    }

    /**
     * Creates a context from key/value pairs.
     * @param keyValues alternating keys and values
     * @return the context
     */
    public static LineContext of(String... keyValues) {
        if (keyValues.length % 2 != 0) {
            throw new IllegalArgumentException("Expected key/value pairs");
        }
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            if (keyValues[i + 1] != null) {
                map.put(keyValues[i], keyValues[i + 1]);
            }
        }
        return new LineContext(map);
    }

    /**
     * @param key the key
     * @return the value, if set
     */
    public Optional<String> get(String key) {
        return Optional.ofNullable(values.get(key));
    }

    /**
     * @param key   the key
     * @param value the value, {@code null} removes the key
     * @return a copy with the value changed
     */
    public LineContext with(String key, String value) {
        Map<String, String> map = new LinkedHashMap<>(values);
        if (value == null) {
            map.remove(key);
        } else {
            map.put(key, value);
        }
        return new LineContext(map);
    }

    /**
     * @return the {@link #DATE} value, or today when not set
     */
    public LocalDate date() {
        return get(DATE).map(LocalDate::parse).orElseGet(LocalDate::now);
    }

    /**
     * Checks a condition: every key must have a context value contained in its allowed set, or the set must contain
     * {@link #ANY}. An empty condition matches every context.
     * @param when allowed values by key
     * @return true when the condition holds
     */
    public boolean matches(Map<String, Set<String>> when) {
        for (Map.Entry<String, Set<String>> condition : when.entrySet()) {
            Set<String> allowed = condition.getValue();
            if (allowed.contains(ANY)) {
                continue;
            }
            String value = values.get(condition.getKey());
            if (value == null || !allowed.contains(value)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Parses a condition stored as text, e.g. in a configuration table: {@code key=value,value; key=value}. Blank
     * text is the empty condition, which matches every context.
     *
     * @param text the condition, may be {@code null}
     * @return allowed values by key
     */
    public static Map<String, Set<String>> conditions(String text) {
        Map<String, Set<String>> map = new LinkedHashMap<>();
        if (text == null || text.isBlank()) {
            return map;
        }
        for (String part : text.split(";")) {
            if (part.isBlank()) {
                continue;
            }
            int eq = part.indexOf('=');
            if (eq <= 0) {
                throw new IllegalArgumentException("Expected key=value in condition: " + part.trim());
            }
            Set<String> allowed = new java.util.LinkedHashSet<>();
            for (String value : part.substring(eq + 1).split(",")) {
                if (!value.isBlank()) {
                    allowed.add(value.trim());
                }
            }
            map.put(part.substring(0, eq).trim(), Collections.unmodifiableSet(allowed));
        }
        return map;
    }

    /**
     * @param when a condition
     * @return how specific it is: the number of keys not set to {@link #ANY}
     */
    static int specificity(Map<String, Set<String>> when) {
        return (int) when.values().stream().filter(v -> !v.contains(ANY)).count();
    }

    static Map<String, Set<String>> addCondition(Map<String, Set<String>> when, String key, String... allowed) {
        Map<String, Set<String>> map = new LinkedHashMap<>(when);
        map.put(key, Set.of(allowed));
        return Collections.unmodifiableMap(map);
    }
}
