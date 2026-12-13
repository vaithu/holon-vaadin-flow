package com.iyensoft.vaadin.flow.lines;

import java.math.BigDecimal;

/**
 * One tax on one line, as returned by a {@link TaxEngine}.
 *
 * @param component the tax component
 * @param rate      the effective rate in percent
 * @param amount    the rounded amount
 */
public record TaxLine(TaxComponent component, BigDecimal rate, BigDecimal amount) {
}
