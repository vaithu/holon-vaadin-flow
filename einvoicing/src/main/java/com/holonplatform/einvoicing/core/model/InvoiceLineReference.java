package com.holonplatform.einvoicing.core.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * One line of an {@link InvoiceReference} snapshot.
 *
 * @param description line description, not {@code null}
 * @param quantity    quantity, not {@code null}
 * @param unitAmount  unit price, not {@code null}
 * @param taxAmount   tax amount for this line; {@code null} when the jurisdiction/profile does
 *                    not require line-level tax detail
 * @param lineTotal   extended amount for this line (excluding tax), not {@code null}
 */
public record InvoiceLineReference(String description, BigDecimal quantity, BigDecimal unitAmount,
        BigDecimal taxAmount, BigDecimal lineTotal) implements Serializable {

    public InvoiceLineReference {
        Objects.requireNonNull(description, "description must not be null");
        Objects.requireNonNull(quantity, "quantity must not be null");
        Objects.requireNonNull(unitAmount, "unitAmount must not be null");
        Objects.requireNonNull(lineTotal, "lineTotal must not be null");
    }
}
