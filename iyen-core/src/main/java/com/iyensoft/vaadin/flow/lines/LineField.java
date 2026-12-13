package com.iyensoft.vaadin.flow.lines;

import com.holonplatform.core.config.ConfigProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * One configurable line column, typically one row of a {@code line_field} table. A field applies to the contexts its
 * {@link #when()} condition matches, so the same key can be declared several times, e.g. {@code taxRate} labelled
 * "GST Rate" for {@code country=IN} and "VAT Rate" for {@code country=DE}.
 *
 * @param key      the line value key
 * @param label    the column header
 * @param kind     input or computed
 * @param type     the value type
 * @param when     allowed context values by key; empty matches every context
 * @param order    the column position, ascending
 * @param width    the CSS column width, {@code null} for the default
 * @param detail   shown only when details are expanded
 * @param required   a value is required
 * @param visibleTo  permissions that may see the column, any one is enough; empty for everyone
 * @param editableBy permissions that may change the value, any one is enough; empty for everyone who sees it
 */
public record LineField(String key, String label, Kind kind, Type type, Map<String, Set<String>> when, int order,
        String width, boolean detail, boolean required, Set<String> visibleTo, Set<String> editableBy) {

    /** The field a schema property was created from, stored in the property configuration. */
    public static final ConfigProperty<LineField> CONFIG = ConfigProperty.create("lineField", LineField.class);

    /** Who sets the value. */
    public enum Kind {
        /** The user. */
        INPUT,
        /** The pricing procedure. */
        COMPUTED
    }

    /** Value type of a field. */
    public enum Type {
        TEXT(String.class),
        /** A reference picked from a list, stored as its identifier. */
        LOOKUP(String.class),
        INTEGER(Integer.class),
        DECIMAL(BigDecimal.class),
        MONEY(BigDecimal.class),
        PERCENT(BigDecimal.class),
        DATE(LocalDate.class),
        BOOLEAN(Boolean.class);

        private final Class<?> javaType;

        Type(Class<?> javaType) {
            this.javaType = javaType;
        }

        /** @return the Java type of the value */
        public Class<?> javaType() {
            return javaType;
        }
    }

    public LineField {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(type, "type");
        label = label == null ? key : label;
        when = when == null ? Map.of() : Map.copyOf(when);
        visibleTo = visibleTo == null ? Set.of() : Set.copyOf(visibleTo);
        editableBy = editableBy == null ? Set.of() : Set.copyOf(editableBy);
    }

    /** A field everyone may see and edit. */
    public LineField(String key, String label, Kind kind, Type type, Map<String, Set<String>> when, int order,
            String width, boolean detail, boolean required) {
        this(key, label, kind, type, when, order, width, detail, required, Set.of(), Set.of());
    }

    /**
     * @param key   the key
     * @param label the header
     * @param type  the type
     * @return an input field shown in every context
     */
    public static LineField input(String key, String label, Type type) {
        return new LineField(key, label, Kind.INPUT, type, Map.of(), 0, null, false, false);
    }

    /**
     * @param key   the key
     * @param label the header
     * @param type  the type
     * @return a computed field shown in every context
     */
    public static LineField computed(String key, String label, Type type) {
        return new LineField(key, label, Kind.COMPUTED, type, Map.of(), 0, null, false, false);
    }

    /**
     * @param contextKey the context key, e.g. {@link LineContext#COUNTRY}
     * @param allowed    the values the field applies to
     * @return a copy limited to those values
     */
    public LineField when(String contextKey, String... allowed) {
        return new LineField(key, label, kind, type, LineContext.addCondition(when, contextKey, allowed), order, width,
                detail, required, visibleTo, editableBy);
    }

    /**
     * @param order the column position
     * @return a copy with the position
     */
    public LineField order(int order) {
        return new LineField(key, label, kind, type, when, order, width, detail, required, visibleTo, editableBy);
    }

    /**
     * @param width CSS width
     * @return a copy with the width
     */
    public LineField width(String width) {
        return new LineField(key, label, kind, type, when, order, width, detail, required, visibleTo, editableBy);
    }

    /** @return a copy shown only when details are expanded */
    public LineField asDetail() {
        return new LineField(key, label, kind, type, when, order, width, true, required, visibleTo, editableBy);
    }

    /** @return a copy that requires a value */
    public LineField asRequired() {
        return new LineField(key, label, kind, type, when, order, width, detail, true, visibleTo, editableBy);
    }

    /**
     * @param permissions the permissions that may see the column; none for everyone
     * @return a copy shown only to users holding one of them
     */
    public LineField visibleTo(String... permissions) {
        return new LineField(key, label, kind, type, when, order, width, detail, required, Set.of(permissions),
                editableBy);
    }

    /**
     * @param permissions the permissions that may change the value; none for everyone who sees it
     * @return a copy that is read-only for users holding none of them
     */
    public LineField editableBy(String... permissions) {
        return new LineField(key, label, kind, type, when, order, width, detail, required, visibleTo,
                Set.of(permissions));
    }

    /**
     * @param permitted answers whether the current user holds a permission
     * @return whether the user may see the column
     */
    public boolean isVisibleTo(Predicate<String> permitted) {
        return visibleTo.isEmpty() || visibleTo.stream().anyMatch(permitted);
    }

    /**
     * @param permitted answers whether the current user holds a permission
     * @return whether the user may change the value: an input the user sees and may edit
     */
    public boolean isEditableBy(Predicate<String> permitted) {
        return !isComputed() && isVisibleTo(permitted)
                && (editableBy.isEmpty() || editableBy.stream().anyMatch(permitted));
    }

    /**
     * Parses a permission list stored as text, e.g. {@code LINES_COST, SALES_MANAGER}.
     *
     * @param text the permissions separated by commas, may be {@code null}
     * @return the permissions, empty for blank text
     */
    public static Set<String> permissions(String text) {
        if (text == null || text.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(text.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    /** @return true for computed fields */
    public boolean isComputed() {
        return kind == Kind.COMPUTED;
    }
}
