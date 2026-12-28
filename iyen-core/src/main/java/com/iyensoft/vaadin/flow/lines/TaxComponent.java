package com.iyensoft.vaadin.flow.lines;

import java.util.Objects;

/**
 * A tax a line can carry, e.g. CGST, SGST, IGST or VAT. Each active component gets its own column and totals row.
 *
 * @param code  the stable code, used in the line key {@link LineKeys#tax(String)}
 * @param label the display label
 */
public record TaxComponent(String code, String label) {

    public TaxComponent {
        Objects.requireNonNull(code, "code");
        label = label == null ? code : label;
    }
}
