package com.iyensoft.vaadin.flow.lines;

import com.holonplatform.core.property.PropertyBox;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Supplies the agreed discounts of a document: per line and on the whole document. The user may change a proposed
 * value; comparing it with the proposal tells whether it was overridden.
 */
public interface DiscountPolicy {

    /**
     * @param schema the line schema, holding the context
     * @param line   the line
     * @return the agreed line discount percent, if any
     */
    Optional<BigDecimal> linePercent(LineSchema schema, PropertyBox line);

    /**
     * @param context the document context
     * @return the agreed document discount, if any
     */
    Optional<DocumentDiscount> document(LineContext context);

    /**
     * Writes the agreed line discount into {@link LineKeys#DISCOUNT_PCT}, or clears it when none applies.
     * @param schema the line schema
     * @param line   the line
     * @return the agreed percent, or {@code null}
     */
    default BigDecimal applyTo(LineSchema schema, PropertyBox line) {
        BigDecimal percent = linePercent(schema, line).orElse(null);
        schema.set(line, LineKeys.DISCOUNT_PCT, percent);
        return percent;
    }

    /**
     * @return a policy without any agreement
     */
    static DiscountPolicy none() {
        return new DiscountPolicy() {
            @Override
            public Optional<BigDecimal> linePercent(LineSchema schema, PropertyBox line) {
                return Optional.empty();
            }

            @Override
            public Optional<DocumentDiscount> document(LineContext context) {
                return Optional.empty();
            }
        };
    }
}
