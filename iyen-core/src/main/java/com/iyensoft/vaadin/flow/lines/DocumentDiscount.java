package com.iyensoft.vaadin.flow.lines;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * A discount on the whole document, given as a percent or a fixed amount. The {@link PricingProcedure} spreads it
 * over the lines before tax.
 *
 * @param mode  percent, amount or none
 * @param value the percent or the amount
 */
public record DocumentDiscount(Mode mode, BigDecimal value) {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** How {@link #value()} is read. */
    public enum Mode {
        NONE, PERCENT, AMOUNT
    }

    public DocumentDiscount {
        Objects.requireNonNull(mode, "mode");
        value = value == null ? BigDecimal.ZERO : value;
    }

    /** @return no discount */
    public static DocumentDiscount none() {
        return new DocumentDiscount(Mode.NONE, BigDecimal.ZERO);
    }

    /**
     * @param percent the percent, e.g. {@code 5}
     * @return a percent discount, none when {@code null}
     */
    public static DocumentDiscount percent(BigDecimal percent) {
        return percent == null ? none() : new DocumentDiscount(Mode.PERCENT, percent);
    }

    /**
     * @param amount the amount
     * @return a fixed amount discount, none when {@code null}
     */
    public static DocumentDiscount amount(BigDecimal amount) {
        return amount == null ? none() : new DocumentDiscount(Mode.AMOUNT, amount);
    }

    /**
     * @param base     the amount the discount applies to
     * @param scale    decimals of the result
     * @param rounding the rounding mode
     * @return the discount amount, never more than the base nor negative
     */
    public BigDecimal amountOf(BigDecimal base, int scale, RoundingMode rounding) {
        BigDecimal amount = switch (mode) {
            case NONE -> BigDecimal.ZERO;
            case PERCENT -> base.multiply(value).divide(HUNDRED, scale, rounding);
            case AMOUNT -> value.setScale(scale, rounding);
        };
        if (base.signum() <= 0 || amount.signum() <= 0) {
            return BigDecimal.ZERO.setScale(scale);
        }
        return amount.min(base.setScale(scale, rounding));
    }
}
