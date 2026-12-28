/*
 * Copyright 2016-2026 Axioma srl.
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.Layout;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.components.builders.ComponentBuilder;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.ListingQueryContext;
import com.iyensoft.vaadin.flow.components.ListFilter;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultEntityListBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;

/**
 * Builder for a complete, responsive entity list screen. The declaration methods, and the types they use
 * ({@link PhoneRow}, {@link MediaRow}, {@link Rows}, {@link Layout}...), are inherited from
 * {@link EntityListConfigurator}; this builder adds the factory, the read-side API (including
 * {@code listTitle()}, {@code listViewRoute()}, {@code detailViewRoute()}, {@code statusToneOf()},
 * {@code entityType()}, {@code identityExtractor()}, {@code totalEntityCount()}, {@code positionInList(...)},
 * {@code provideCurrentFilter(...)}, and {@code configureMasterPane(...)}), and {@link #build()}.
 *
 * <pre>
 * EntityListBuilder.create(Product.class)
 *         .title("Products") // list noun for empty/error messages and the phone count caption
 *         .rows(productService::fetch)
 *         .count(productService::count)
 *         .header(total -&gt; Components.materialHeader()
 *                 .breadcrumb(new BreadcrumbsItem("Catalog"), new BreadcrumbsItem("Products"))
 *                 .headline("Products", new Span(total + " total"))
 *                 .build())
 *         .chips("All", null)
 *         .chips("Low stock", ProductService.STOCK.lt(10))
 *         .on(DesktopListPresentation.<Product>builder()
 *                 .columns("sku", "name", "category", "price", "stock").build())
 *         .on(PhoneListPresentation.<Product>builder()
 *                 .row(p -&gt; new EntityListBuilder.PhoneRow(initials(p.getName()), p.getName(), p.getSku(),
 *                         money(p.getPrice()), null))
 *                 .tabBar(Tabs::main).build())
 *         .onOpen(p -&gt; navigate(p))
 *         .onCreate("New product", () -&gt; navigate("products-new"))
 *         .build();
 * </pre>
 *
 * @param <T> the entity type
 *
 * @since 12.0.1
 */
public interface EntityListBuilder<T>
        extends EntityListConfigurator<T, EntityListBuilder<T>>, ComponentBuilder<Div, EntityListBuilder<T>> {

    /**
     * Content of one phone list row.
     *
     * @param initials avatar text
     * @param title    first line
     * @param subtitle second line
     * @param value    trailing value
     * @param tone     tone of the trailing value
     * @param status   optional status text under the value, e.g. "Shipped"; null for none
     * @param statusTone tone of the status text, null is neutral
     */
    record PhoneRow(String initials, String title, String subtitle, String value, AccentColor tone, String status,
            AccentColor statusTone) {

        /** A row without a status line. */
        public PhoneRow(String initials, String title, String subtitle, String value, AccentColor tone) {
            this(initials, title, subtitle, value, tone, null, null);
        }
    }

    /** A formatted fact on a media card. Formatting and business meaning belong to the application. */
    record MediaMetric(String label, String value, AccentColor tone) {
        public MediaMetric(String label, String value) {
            this(label, value, null);
        }

        public MediaMetric {
            Objects.requireNonNull(label);
            Objects.requireNonNull(value);
        }
    }

    /** Content, not layout, of an image-led or avatar-led record. */
    record MediaRow(String image, String title, String subtitle, String status, AccentColor statusTone,
            List<MediaMetric> metrics, String initials) {
        public MediaRow(String image, String title, String subtitle, String status, AccentColor statusTone,
                List<MediaMetric> metrics) {
            this(Objects.requireNonNull(image), title, subtitle, status, statusTone, metrics, null);
        }

        public MediaRow {
            Objects.requireNonNull(title);
            if ((image == null) == (initials == null)) {
                throw new IllegalArgumentException("Declare either an image or avatar initials");
            }
            metrics = List.copyOf(metrics);
        }

        /** The same compact card anatomy for a person or company, without a fabricated image. */
        public static MediaRow avatar(String initials, String title, String subtitle, String status,
                AccentColor statusTone, List<MediaMetric> metrics) {
            return new MediaRow(null, title, subtitle, status, statusTone, metrics,
                    Objects.requireNonNull(initials));
        }
    }

    /** Image-led cards or compact thumbnail records. Desktop keeps the declared table columns. */
    enum MediaPresentation { COVER, THUMBNAIL }

    /**
     * Fetches one chunk of rows. Lazy: the list never asks for more than {@code limit} rows.
     * @param <E> the entity type
     */
    @FunctionalInterface
    interface Rows<E> {
        Stream<E> fetch(int offset, int limit, String searchText, QueryFilter filter, QuerySort sort);
    }

    /**
     * Zero-based row position of an item under the given criteria, or null when unknown.
     * @param <E> the entity type
     */
    @FunctionalInterface
    interface Locator<E> {
        Integer positionOf(E item, String text, QueryFilter filter, QuerySort sort);
    }

    /** The sequence of a list screen: each call adds the next block, top to bottom. */
    interface Layout {

        /** The header with the title, breadcrumb, summary and actions. */
        Layout title();

        /** The search field. On desktop it is part of the {@link #rows()} card, so this does nothing there. */
        Layout search();

        /** The filter chips. */
        Layout filters();

        /** The row count line, e.g. "12 orders". Phone only. */
        Layout caption();

        /** Declared statistics: desktop tiles, or the phone summary when supplied. */
        Layout stats();

        /**
         * A component registered under this name in the active device's presentation. If that device has no
         * component for the name, nothing is rendered at this position.
         * @param name the device-specific slot name
         * @return this
         */
        Layout slot(String name);

        /** The rows: the grid, with its search field on desktop. */
        Layout rows();

        /**
         * Your own component, on every screen size. The supplier runs each time the screen is rendered, so a component
         * is never shared between a phone and a desktop render. On a phone it gets the platform gutter.
         * @param component supplies the component
         * @return this
         */
        Layout add(Supplier<Component> component);
    }

    /**
     * Creates a builder; supply the data with {@link #rows(Rows)}.
     * @param <T>      the entity type
     * @param beanType the entity class
     * @return a new builder
     */
    static <T> EntityListBuilder<T> create(Class<T> beanType) {
        return new DefaultEntityListBuilder<>(beanType);
    }

    /**
     * @return whether the current user may see the screen guarded with {@link #accessRequires(String, String)};
     *         true when none was declared. The detail screens of the same entity use it too, so a direct link to a
     *         record is guarded like the list.
     */
    default boolean isPermitted() {
        return true;
    }

    /**
     * @return the diagnostic line given to {@link #accessRequires(String, String)}, or null
     */
    default String accessDenialDetail() {
        return null;
    }

    /**
     * @return the title given with {@link #title(String)}, empty when none
     */
    String title();

    /**
     * @return the route given with {@link #route(Class)}, or null
     */
    Class<? extends Component> listViewRoute();

    /**
     * @return the route given with {@link EntityListConfigurator#detail(Class)}, or null
     */
    Class<? extends Component> detailViewRoute();

    /**
     * @return the colour of an entity's status as declared with {@link #statusTones}; never null, neutral is null
     */
    Function<T, AccentColor> statusToneOf();

    /**
     * @return the master row declared with {@link #masterRow}, or null
     */
    Function<T, MasterRow> masterRowFactory();

    /**
     * @return the master title declared with {@link #masterTitle}, or null
     */
    String masterPaneTitle();

    /**
     * @return the configured phone tab bar, or null; lets the detail screen show the same navigation
     */
    Consumer<MobileTabBarBuilder> tabBarConfiguration();

    /**
     * Configures the master pane's records, filters, search and one-column listing from this declaration. The detail
     * definition supplies the optional {@code masterRow}; when absent, the declared phone presentation is used.
     * @param master the master options of the layout
     */
    void configureMasterPane(MasterDetailConfigurator.MasterOptions<T> master);

    /**
     * Configures the master pane and its optional row presentation.
     * @param master the master options of the layout
     * @param masterRow creates the row summary, or null to use the declared phone presentation
     */
    default void configureMasterPane(MasterDetailConfigurator.MasterOptions<T> master,
            Function<T, MasterRow> masterRow) {
        configureMasterPane(master);
    }

    /**
     * Configures the master pane using the detail declaration's title instead of this list's title.
     * @param master the master options of the layout
     * @param masterRow creates the row summary, or null to use the declared phone presentation
     * @param masterTitle the detail-owned master-pane title; null is treated as an empty title
     */
    default void configureMasterPane(MasterDetailConfigurator.MasterOptions<T> master,
            Function<T, MasterRow> masterRow, String masterTitle) {
        configureMasterPane(master, masterRow);
    }

    /**
     * Like {@link #configureMasterPane(MasterDetailConfigurator.MasterOptions, Function, String)}, with an extra
     * component (for example a collapse button) shown after the master title action.
     * @param extraTrailing creates the extra component, or null
     */
    default void configureMasterPane(MasterDetailConfigurator.MasterOptions<T> master,
            Function<T, MasterRow> masterRow, String masterTitle,
            java.util.function.Supplier<com.vaadin.flow.component.Component> extraTrailing) {
        configureMasterPane(master, masterRow, masterTitle);
    }

    /**
     * @return the entity class
     */
    Class<T> entityType();

    /**
     * @return the identity extractor, see {@link #idOf}
     */
    Function<T, ?> identityExtractor();

    /**
     * @return the number of entities there are, with no search or filter applied; zero means the screens show their
     *         empty state
     */
    long totalCount();

    /**
     * Locates a row under the criteria the list currently shows, so a detail screen can scroll its master list to the
     * selected entity. Never reads rows.
     *
     * @param item    the entity
     * @param context the search, filter and sort in effect, may be null
     * @return the zero-based row index, or null when unknown
     */
    default Integer indexOf(T item, ListingQueryContext context) {
        return null;
    }

    /**
     * Hands out the list's current filter, e.g. to an export button in the header. The receiver is called each time the
     * list is built, with a supplier that reads the filter at the moment it is called.
     *
     * @param receiver gets the supplier
     * @return this builder
     * @see com.iyensoft.vaadin.flow.components.ListFilter
     */
    default EntityListBuilder<T> currentFilter(
            Consumer<Supplier<ListFilter>> receiver) {
        return this;
    }

}
