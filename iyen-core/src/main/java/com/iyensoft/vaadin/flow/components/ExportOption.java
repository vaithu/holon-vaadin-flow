package com.iyensoft.vaadin.flow.components;

import java.io.Serializable;
import java.util.Objects;

/**
 * An on/off switch row of the {@link ExportDialog} (for example "Apply current filters"). The dialog only
 * reports the value in the {@link ExportRequest}; the application acts on it.
 *
 * @param label       switch title
 * @param description line below the title; may be null
 * @param value       initial state
 */
public record ExportOption(String label, String description, boolean value) implements Serializable {

    public ExportOption {
        Objects.requireNonNull(label, "label must not be null");
    }

    /**
     * Creates an option.
     *
     * @return a new option
     */
    public static ExportOption of(String label, String description, boolean value) {
        return new ExportOption(label, description, value);
    }
}
