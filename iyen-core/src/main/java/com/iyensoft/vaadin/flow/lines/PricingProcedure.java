package com.iyensoft.vaadin.flow.lines;

import com.holonplatform.core.property.PropertyBox;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Prices the lines of a document in fixed steps and writes every intermediate value into the lines:
 * <ol>
 * <li>gross = quantity × rate</li>
 * <li>line discount = gross × discount %</li>
 * <li>net = gross − line discount</li>
 * <li>document discount: worked out on the sum of the nets and spread over the lines in proportion to their net;
 * the rounding remainder goes to the line with the largest net, so the shares add up exactly</li>
 * <li>taxable = net − document discount share</li>
 * <li>taxes from the {@link TaxEngine}, on the taxable amount</li>
 * <li>total = taxable + taxes</li>
 * </ol>
 * Spreading the document discount before tax keeps each line's tax base equal to what the customer pays, as GST and
 * VAT require.
 */
public class PricingProcedure {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final TaxEngine taxEngine;
    private final int scale;
    private final RoundingMode rounding;

    /**
     * @param taxEngine the tax engine
     */
    public PricingProcedure(TaxEngine taxEngine) {
        this(taxEngine, 2, RoundingMode.HALF_UP);
    }

    /**
     * @param taxEngine the tax engine
     * @param scale     decimals of the amounts
     * @param rounding  the rounding mode
     */
    public PricingProcedure(TaxEngine taxEngine, int scale, RoundingMode rounding) {
        this.taxEngine = Objects.requireNonNull(taxEngine, "taxEngine");
        this.scale = scale;
        this.rounding = rounding;
    }

    /**
     * Prices the lines and writes the computed values into them.
     * @param schema   the schema the lines are built on
     * @param lines    the lines
     * @param discount the document discount
     * @return the document totals
     */
    public PricingResult price(LineSchema schema, List<PropertyBox> lines, DocumentDiscount discount) {
        BigDecimal[] nets = new BigDecimal[lines.size()];
        BigDecimal gross = zero(), lineDiscount = zero(), net = zero();
        int largest = -1;
        for (int i = 0; i < lines.size(); i++) {
            PropertyBox line = lines.get(i);
            BigDecimal lineGross = round(schema.decimal(line, LineKeys.QUANTITY)
                    .multiply(schema.decimal(line, LineKeys.RATE)));
            BigDecimal lineDisc = lineGross.multiply(schema.decimal(line, LineKeys.DISCOUNT_PCT))
                    .divide(HUNDRED, scale, rounding);
            nets[i] = lineGross.subtract(lineDisc);
            schema.set(line, LineKeys.GROSS, lineGross);
            schema.set(line, LineKeys.LINE_DISCOUNT, lineDisc);
            schema.set(line, LineKeys.NET, nets[i]);
            gross = gross.add(lineGross);
            lineDiscount = lineDiscount.add(lineDisc);
            net = net.add(nets[i]);
            if (largest < 0 || nets[i].compareTo(nets[largest]) > 0) {
                largest = i;
            }
        }

        BigDecimal documentDiscount = (discount == null ? DocumentDiscount.none() : discount)
                .amountOf(net, scale, rounding);
        BigDecimal[] shares = spread(documentDiscount, nets, net, largest);

        Map<String, BigDecimal> taxByCode = new LinkedHashMap<>();
        schema.taxComponents().forEach(c -> taxByCode.put(c.code(), zero()));
        BigDecimal taxable = zero(), tax = zero(), total = zero();
        for (int i = 0; i < lines.size(); i++) {
            PropertyBox line = lines.get(i);
            BigDecimal lineTaxable = nets[i].subtract(shares[i]);
            schema.taxComponents().forEach(c -> schema.set(line, LineKeys.tax(c.code()), zero()));
            BigDecimal lineTax = zero();
            for (TaxLine taxLine : taxEngine.taxes(schema, line, lineTaxable)) {
                String code = taxLine.component().code();
                if (schema.property(LineKeys.tax(code)).isPresent()) {
                    schema.set(line, LineKeys.tax(code), taxLine.amount());
                }
                taxByCode.merge(code, taxLine.amount(), BigDecimal::add);
                lineTax = lineTax.add(taxLine.amount());
            }
            BigDecimal lineTotal = lineTaxable.add(lineTax);
            schema.set(line, LineKeys.DOCUMENT_DISCOUNT, shares[i]);
            schema.set(line, LineKeys.TAXABLE, lineTaxable);
            schema.set(line, LineKeys.TAX, lineTax);
            schema.set(line, LineKeys.TOTAL, lineTotal);
            taxable = taxable.add(lineTaxable);
            tax = tax.add(lineTax);
            total = total.add(lineTotal);
        }

        Map<TaxComponent, BigDecimal> taxes = new LinkedHashMap<>();
        schema.taxComponents().forEach(c -> taxes.put(c, taxByCode.get(c.code())));
        return new PricingResult(gross, lineDiscount, net, documentDiscount, taxable,
                Collections.unmodifiableMap(taxes), tax, total);
    }

    private BigDecimal[] spread(BigDecimal amount, BigDecimal[] nets, BigDecimal totalNet, int largest) {
        BigDecimal[] shares = new BigDecimal[nets.length];
        BigDecimal allocated = zero();
        for (int i = 0; i < nets.length; i++) {
            shares[i] = totalNet.signum() <= 0 || amount.signum() == 0 ? zero()
                    : amount.multiply(nets[i]).divide(totalNet, scale, rounding);
            allocated = allocated.add(shares[i]);
        }
        if (largest >= 0) {
            shares[largest] = shares[largest].add(amount.subtract(allocated));
        }
        return shares;
    }

    private BigDecimal round(BigDecimal value) {
        return value.setScale(scale, rounding);
    }

    private BigDecimal zero() {
        return BigDecimal.ZERO.setScale(scale);
    }
}
