package com.iyensoft.vaadin.flow.components;

import java.io.Serializable;
import java.util.Objects;

/**
 * A column the user can include in an export.
 *
 * @param key      application-defined key (a Grid column key, property name, ...)
 * @param label    text shown next to the checkbox
 * @param selected whether it is ticked when the dialog opens
 */
public record ExportColumn(String key, String label, boolean selected) implements Serializable {

    public ExportColumn {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(label, "label must not be null");
    }

    /**
     * Creates a column ticked by default.
     *
     * @return a new column
     */
    public static ExportColumn of(String key, String label) {
        return new ExportColumn(key, label, true);
    }

    /**
     * Creates a column.
     *
     * @return a new column
     */
    public static ExportColumn of(String key, String label, boolean selected) {
        return new ExportColumn(key, label, selected);
    }
}
