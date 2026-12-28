
package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.builders.ComponentBuilder;
import com.vaadin.flow.function.SerializableFunction;

/**
 * Fluent builder that assembles a {@link ListingBundle} — a fully pre-wired set of
 * {@link com.holonplatform.vaadin.flow.components.BeanListing}, {@link ItemListingPaginationBar},
 * {@link ItemListingPageSizeSelector},
 * an optional search field, and an optional filter panel — in a single chained call.
 *
 * <p>Most build-time configuration methods are inherited from {@link ListingBundleConfigurer};
 * matrix headings and rendered-column values are specific to bean listings.
 * Post-build accessors and mutations are inherited from
 * {@link com.iyensoft.vaadin.flow.components.builders.ListingBundleConfigurator}.
 * The terminal operation is {@link #build()}, returning a fully wired {@link ListingBundle}.</p>
 *
 * <p>If you enable {@code withFilterPanel()}, use a filter-aware fetch overload so the panel's
 * filter is actually applied to your query.</p>
 *
 * @param <T> bean item type
 * @see Components#listing(Class)
 * @see ListingBundle
 * @see ListingBundleConfigurer
 * @since 10.0.1
 */
public interface ListingBundleBuilder<T> extends
        ListingBundleConfigurer<T, ListingBundleBuilder<T>>,
        ComponentBuilder<ListingBundle<T>, ListingBundleBuilder<T>> {

    /** Supplies the heading for each record column when matrix view is enabled. */
    ListingBundleBuilder<T> matrixHeading(SerializableFunction<T, String> heading);

    /**
     * Supplies plain text for a column whose Grid renderer cannot be represented as text automatically.
     * The key is the bean property name.
     */
    ListingBundleBuilder<T> matrixValue(String property, SerializableFunction<T, String> presenter);

    // ── Backward-compatible type aliases ─────────────────────────────────────
    // These extend the canonical types in ListingBundleConfigurer so that
    // existing code referencing ListingBundleBuilder.FetchCallback still compiles.

    /** @see ListingBundleConfigurer.FetchCallback */
    @FunctionalInterface
    interface FetchCallback<T> extends ListingBundleConfigurer.FetchCallback<T> {}

    /** @see ListingBundleConfigurer.FilteredFetchCallback */
    @FunctionalInterface
    interface FilteredFetchCallback<T> extends ListingBundleConfigurer.FilteredFetchCallback<T> {}

    /** @see ListingBundleConfigurer.ColumnAwareFilteredFetchCallback */
    @FunctionalInterface
    interface ColumnAwareFilteredFetchCallback<T> extends ListingBundleConfigurer.ColumnAwareFilteredFetchCallback<T> {}
}
