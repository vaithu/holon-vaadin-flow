package com.iyensoft.vaadin.flow.lines;

import com.holonplatform.core.property.PropertyBox;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A {@link TaxEngine} driven by {@link TaxRule}s: each rule matching the context charges its share of the line's
 * {@link LineKeys#TAX_RATE} on the taxable amount, rounded per line and component.
 */
public class RuleTaxEngine implements TaxEngine {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final List<TaxRule> rules;
    private final int scale;
    private final RoundingMode rounding;

    /**
     * @param rules the rules, in display order
     */
    public RuleTaxEngine(List<TaxRule> rules) {
        this(rules, 2, RoundingMode.HALF_UP);
    }

    /**
     * @param rules    the rules, in display order
     * @param scale    decimals of the tax amounts
     * @param rounding the rounding mode
     */
    public RuleTaxEngine(List<TaxRule> rules, int scale, RoundingMode rounding) {
        this.rules = List.copyOf(rules);
        this.scale = scale;
        this.rounding = rounding;
    }

    @Override
    public List<TaxComponent> components(LineContext context) {
        Map<String, TaxComponent> components = new LinkedHashMap<>();
        for (TaxRule rule : rules) {
            if (context.matches(rule.when())) {
                components.putIfAbsent(rule.component().code(), rule.component());
            }
        }
        return List.copyOf(components.values());
    }

    @Override
    public List<TaxLine> taxes(LineSchema schema, PropertyBox line, BigDecimal taxable) {
        BigDecimal rate = schema.decimal(line, LineKeys.TAX_RATE);
        List<TaxLine> taxes = new ArrayList<>();
        for (TaxRule rule : rules) {
            if (schema.context().matches(rule.when())) {
                BigDecimal effective = rate.multiply(rule.share());
                BigDecimal amount = taxable.multiply(effective).divide(HUNDRED, scale, rounding);
                taxes.add(new TaxLine(rule.component(), effective.stripTrailingZeros(), amount));
            }
        }
        return taxes;
    }
}
