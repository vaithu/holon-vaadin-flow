package com.iyensoft.vaadin.flow.lines;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Document totals produced by a {@link PricingProcedure}. The per-line values, including each line's share of the
 * document discount, are written into the lines under the {@link LineKeys}.
 *
 * @param gross            sum of quantity × rate
 * @param lineDiscount     sum of the line discounts
 * @param net              gross − line discounts
 * @param documentDiscount the document discount spread over the lines
 * @param taxable          net − document discount: the tax base
 * @param taxes            the amount of each active tax component, in display order
 * @param tax              sum of the taxes
 * @param total            taxable + tax
 */
public record PricingResult(BigDecimal gross, BigDecimal lineDiscount, BigDecimal net, BigDecimal documentDiscount,
        BigDecimal taxable, Map<TaxComponent, BigDecimal> taxes, BigDecimal tax, BigDecimal total) {
}
