package com.iyensoft.vaadin.flow.lines;

import com.holonplatform.core.property.PropertyBox;

import java.math.BigDecimal;
import java.util.List;

/**
 * Works out the taxes of a line. {@link RuleTaxEngine} implements it with configured rules; an application can
 * plug in an external tax service instead.
 */
public interface TaxEngine {

    /**
     * The components that can apply in a context, in display order. The schema creates one column per component.
     * @param context the document context
     * @return the components
     */
    List<TaxComponent> components(LineContext context);

    /**
     * The taxes of one line.
     * @param schema  the line schema, holding the context and the properties
     * @param line    the line values
     * @param taxable the tax base after all discounts
     * @return the taxes, empty when none applies
     */
    List<TaxLine> taxes(LineSchema schema, PropertyBox line, BigDecimal taxable);

    /**
     * @return an engine that never charges tax
     */
    static TaxEngine none() {
        return new TaxEngine() {
            @Override
            public List<TaxComponent> components(LineContext context) {
                return List.of();
            }

            @Override
            public List<TaxLine> taxes(LineSchema schema, PropertyBox line, BigDecimal taxable) {
                return List.of();
            }
        };
    }
}
