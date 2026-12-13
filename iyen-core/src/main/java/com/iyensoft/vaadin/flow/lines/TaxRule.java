package com.iyensoft.vaadin.flow.lines;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * A configured tax rule, typically one row of a {@code tax_rule} table: in the contexts matched by {@link #when()},
 * charge {@link #component()} at {@link #share()} of the line's tax rate. Indian intra-state GST is two rules (CGST and
 * SGST at 0.5 each), inter-state is one (IGST at 1).
 *
 * @param component the component charged
 * @param share     the fraction of the line's tax rate, e.g. {@code 0.5}
 * @param when      allowed context values by key
 */
public record TaxRule(TaxComponent component, BigDecimal share, Map<String, Set<String>> when) {

    public TaxRule {
        Objects.requireNonNull(component, "component");
        share = share == null ? BigDecimal.ONE : share;
        when = when == null ? Map.of() : Map.copyOf(when);
    }

    /**
     * @param code  component code
     * @param label component label
     * @param share fraction of the line's tax rate
     * @return a rule applying in every context
     */
    public static TaxRule of(String code, String label, String share) {
        return new TaxRule(new TaxComponent(code, label), new BigDecimal(share), Map.of());
    }

    /**
     * @param contextKey the context key
     * @param allowed    the values the rule applies to
     * @return a copy limited to those values
     */
    public TaxRule when(String contextKey, String... allowed) {
        return new TaxRule(component, share, LineContext.addCondition(when, contextKey, allowed));
    }
}
