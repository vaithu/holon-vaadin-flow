package com.iyensoft.vaadin.flow.lines;

import java.util.Collection;
import java.util.List;

/**
 * Supplies the {@link LineSchema} of a context. Applications usually load the {@link LineField}s from a table and
 * return {@link #of(Collection, TaxEngine)}.
 */
@FunctionalInterface
public interface LineSchemaProvider {

    /**
     * @param context the document context
     * @return the schema
     */
    LineSchema resolve(LineContext context);

    /**
     * @param fields    the configured fields of every context
     * @param taxEngine supplies the active tax components
     * @return a provider resolving the given fields
     */
    static LineSchemaProvider of(Collection<LineField> fields, TaxEngine taxEngine) {
        List<LineField> copy = List.copyOf(fields);
        return context -> LineSchema.resolve(copy, context, taxEngine.components(context));
    }
}
