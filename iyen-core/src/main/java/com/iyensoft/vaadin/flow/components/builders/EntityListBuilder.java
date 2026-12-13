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

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.components.ListingBundleBuilder;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultEntityListBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;

/**
 * Builder for a complete, responsive entity list screen. The framework owns everything that is the same for
 * every entity: switching between the phone and desktop layouts, platform-native phone chrome (top bar, search,
 * segmented control or chips, tab bar, floating action button), the desktop header, filter chips with live
 * counts, the paginated table card, search, filtering, and navigation to the detail and create screens.
 * The application only declares what is specific to the entity.
 *
 * <pre>
 * Components.entityList(Product.class, productService)
 *         .title("Products") // navigation label used by the detail and create screens
 *         .header(total -&gt; Components.materialHeader()
 *                 .breadcrumb(new BreadcrumbsItem("Catalog"), new BreadcrumbsItem("Products"))
 *                 .headline("Products", new Span(total + " total"))
 *                 .build())
 *         .filter("All", null)
 *         .filter("Low stock", ProductService.STOCK.lt(10))
 *         .columns("sku", "name", "category", "price", "stock")
 *         .phoneRow(p -&gt; new EntityListBuilder.PhoneRow(initials(p.getName()), p.getName(), p.getSku(),
 *                 money(p.getPrice()), null))
 *         .onOpen(p -&gt; navigate(p))
 *         .onCreate("New product", () -&gt; navigate("products-new"))
 *         .tabBar(Tabs::main)
 *         .build();
 * </pre>
 *
 * @param <T> the entity type
 *
 * @since 12.0.1
 */
public interface EntityListBuilder<T> {

    /**
     * Paged, filterable access to the entities. A Spring service over a Holon Datastore implements this directly.
     *
     * @param <T> the entity type
     */
    interface DataSource<T> {

        /**
         * @param offset the first row
         * @param limit  the maximum number of rows
         * @param text   the search text, may be null or empty
         * @param filter the filter, may be null
         * @param sort   the sort, may be null
         * @return the rows
         */
        Stream<T> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort);

        /**
         * @param filter the filter, may be null
         * @return the number of matching rows
         */
        long count(QueryFilter filter);

        /**
         * The zero-based position of an entity under the given criteria, used to scroll a lazy list to it. A
         * database-backed source should answer with one indexed {@code COUNT} of the rows that sort before it, never
         * by reading rows.
         *
         * @param item   the entity
         * @param text   the search text, may be null or empty
         * @param filter the filter, may be null
         * @param sort   the sort, may be null for the default order
         * @return the row index, or null when it is unknown: the list then simply does not scroll
         */
        default Integer positionOf(T item, String text, QueryFilter filter, QuerySort sort) {
            return null;
        }
    }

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

    /**
     * Content of one row of the master pane beside a desktop detail: the name and the amount on the first line, a
     * meta line and a status badge under them.
     *
     * @param title      the name
     * @param meta       the line under the name
     * @param amount     amount, bottom left
     * @param amountTone tone of the amount
     * @param status     status badge text, bottom right
     * @param statusTone tone of the badge
     */
    record MasterRow(String title, String meta, String amount, AccentColor amountTone, String status,
            AccentColor statusTone) {
    }

    /** A formatted fact on a media card. Formatting and business meaning belong to the application. */
    record MediaMetric(String label, String value, AccentColor tone) {
        public MediaMetric(String label, String value) {
            this(label, value, null);
        }

        public MediaMetric {
            java.util.Objects.requireNonNull(label);
            java.util.Objects.requireNonNull(value);
        }
    }

    /** Content, not layout, of an image-led or avatar-led record. */
    record MediaRow(String image, String title, String subtitle, String status, AccentColor statusTone,
            List<MediaMetric> metrics, String initials) {
        public MediaRow(String image, String title, String subtitle, String status, AccentColor statusTone,
                List<MediaMetric> metrics) {
            this(java.util.Objects.requireNonNull(image), title, subtitle, status, statusTone, metrics, null);
        }

        public MediaRow {
            java.util.Objects.requireNonNull(title);
            if ((image == null) == (initials == null)) {
                throw new IllegalArgumentException("Declare either an image or avatar initials");
            }
            metrics = List.copyOf(metrics);
        }

        /** The same compact card anatomy for a person or company, without a fabricated image. */
        public static MediaRow avatar(String initials, String title, String subtitle, String status,
                AccentColor statusTone, List<MediaMetric> metrics) {
            return new MediaRow(null, title, subtitle, status, statusTone, metrics,
                    java.util.Objects.requireNonNull(initials));
        }
    }

    /** Image-led cards or compact thumbnail records. Desktop keeps the declared table columns. */
    enum MediaPresentation { COVER, THUMBNAIL }

    /**
     * Declares an image- or avatar-led phone list. Core owns cards, media sizing, status and metric layout, and retains
     * bounded lazy fetching and row navigation. No application renderer or CSS is needed.
     * @param row content for one record
     * @param presentation cover cards or compact thumbnail rows
     * @return this
     */
    EntityListBuilder<T> mediaRows(Function<T, MediaRow> row, MediaPresentation presentation);

    /** Label after the phone result count, e.g. "pieces"; defaults to the navigation title. */
    EntityListBuilder<T> resultLabel(String label);

    /**
     * Adds a phone sort choice. The selected expression is passed to the existing bounded data source;
     * desktop keeps column sorting. The first choice is the default.
     * @param label visible choice
     * @param sort expression, null for the source's default order
     * @return this
     */
    EntityListBuilder<T> sortOption(String label, QuerySort sort);

    /**
     * Creates a builder.
     * @param <T>      the entity type
     * @param beanType the entity class
     * @param source   the data source
     * @return a new builder
     */
    static <T> EntityListBuilder<T> create(Class<T> beanType, DataSource<T> source) {
        return new DefaultEntityListBuilder<>(beanType, source);
    }

    /**
     * List label used by the detail and create screens for back-navigation and by the list's count caption. The
     * visible header is declared with {@link #header(Function)}.
     * @param title the navigation label
     * @return this
     */
    EntityListBuilder<T> title(String title);

    /**
     * The visible header, created for each render. The function receives the unfiltered total row count so it can show
     * a live count in the headline or another header slot. Configure breadcrumbs, subtitle, tags, media and direct
     * components through {@link MaterialHeader}; the framework adds its platform navigation/search/create controls.
     * @param header creates a fresh header for the current total row count
     * @return this
     */
    EntityListBuilder<T> header(Function<Long, MaterialHeader> header);

    /**
     * Adds a filter shown as chips on desktop and as a segmented control or chips on phones. Desktop chips show
     * the live count of matching rows.
     * @param label  the label
     * @param filter the filter, null for "all"
     * @return this
     */
    EntityListBuilder<T> filter(String label, QueryFilter filter);

    /**
     * Desktop statistic tiles shown above the table.
     * @param stats supplier of the tiles, evaluated on every render
     * @return this
     */
    EntityListBuilder<T> stats(Supplier<Component> stats);

    /**
     * Declares desktop statistic tiles and their compact phone summary. Only the supplier for the
     * current screen mode is evaluated; no hidden duplicate component tree is created.
     * @param desktopStats supplier of desktop tiles
     * @param phoneStats supplier of the phone summary
     * @return this
     */
    EntityListBuilder<T> stats(Supplier<Component> desktopStats, Supplier<Component> phoneStats);

    /**
     * Your own component under the header, on every screen size, e.g. a banner or a summary. It is built each time
     * the list is rendered.
     * @param top supplies the component
     * @return this
     */
    EntityListBuilder<T> top(Supplier<Component> top);

    /**
     * The order of the screen, as a sequence you compose: the framework's parts and your own components in any order.
     * Without a layout the screen keeps its default order. A part you leave out is not shown; add components wherever
     * you like, as many as you like.
     * <pre>{@code
     * .layout(l -> l
     *         .title()
     *         .add(() -> kpiCards())      // yours
     *         .search()
     *         .filters()
     *         .add(() -> agingBar())      // yours, between the filters and the rows
     *         .rows()
     *         .add(() -> footnote()))     // yours, after the rows
     * }</pre>
     * {@link #top(Supplier)} only applies to the default order; in a layout use {@link Layout#add(Supplier)}.
     * Place declared statistics with {@link Layout#stats()}.
     * @param layout declares the sequence
     * @return this
     */
    EntityListBuilder<T> layout(Consumer<Layout> layout);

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
     * Your own component for a phone row, instead of the standard avatar / title / subtitle / value row declared with
     * {@link #phoneRow(Function)}. The grid still owns scrolling, lazy loading and the tap that opens the row; the
     * component only draws the row content and gets the platform row padding.
     * @param row creates the row component of an item
     * @return this
     */
    EntityListBuilder<T> phoneComponent(Function<T, Component> row);

    /**
     * Table columns, by property name.
     * @param propertyNames the property names
     * @return this
     */
    EntityListBuilder<T> columns(String... propertyNames);

    /**
     * Table columns, by Holon bean properties.
     * @param properties the properties to show, in display order
     * @return this
     */
    EntityListBuilder<T> columns(List<? extends PathProperty<?>> properties);

    /**
     * Table column header.
     * @param propertyName the property name
     * @param header       the header text
     * @return this
     */
    EntityListBuilder<T> columnHeader(String propertyName, String header);

    /**
     * Styles the table columns (width, renderers, alignment).
     * @param styler receives all columns
     * @return this
     */
    EntityListBuilder<T> columnStyler(Consumer<List<? extends Grid.Column<T>>> styler);

    /**
     * Customizes the underlying table builder, for anything not covered here.
     * @param customizer receives the listing builder
     * @return this
     */
    EntityListBuilder<T> listing(Consumer<ListingBundleBuilder<T>> customizer);

    /**
     * Table search placeholder.
     * @param prompt the placeholder
     * @return this
     */
    EntityListBuilder<T> searchPrompt(String prompt);

    /**
     * Enables the advanced filter controls in both the list and the detail's master pane.
     * Search and declared filter chips remain available when disabled.
     * @param enabled whether the data source supports advanced filters; true by default
     * @return this
     */
    EntityListBuilder<T> advancedFilters(boolean enabled);

    /**
     * Table page size, 10 by default.
     * @param size the page size
     * @return this
     */
    EntityListBuilder<T> pageSize(int size);

    /**
     * How an entity is shown as a phone row.
     * @param row the mapper
     * @return this
     */
    EntityListBuilder<T> phoneRow(Function<T, PhoneRow> row);

    /**
     * How an entity is shown in the master pane beside a desktop detail. Without it the pane shows the
     * {@link #phoneRow phone row} without its avatar.
     * @param row the mapper
     * @return this
     */
    EntityListBuilder<T> masterRow(Function<T, MasterRow> row);

    /**
     * Phone search placeholder.
     * @param prompt the placeholder
     * @return this
     */
    EntityListBuilder<T> phoneSearchPrompt(String prompt);

    /**
     * Legacy limit for eager phone lists. Current phone lists fetch bounded lazy windows and ignore this limit,
     * so all matching records remain reachable.
     * @param max the legacy maximum
     * @return this
     */
    EntityListBuilder<T> phoneLimit(int max);

    /**
     * Phone bottom tab bar.
     * @param tabs the tab bar configurer
     * @return this
     */
    EntityListBuilder<T> tabBar(Consumer<MobileTabBarBuilder> tabs);

    /**
     * Called when a row is opened.
     * @param onOpen the handler
     * @return this
     */
    EntityListBuilder<T> onOpen(Consumer<T> onOpen);

    /**
     * Create action: the desktop header button, the iOS top bar plus and the Android floating action button.
     * @param label    the label, e.g. "New product"
     * @param onCreate the handler
     * @return this
     */
    EntityListBuilder<T> onCreate(String label, Runnable onCreate);

    /**
     * The route of this list screen. The detail and the create screens use it to return here, with this list's
     * {@linkplain #title(String) title} as the label, so they need not repeat either.
     * @param listView the route class of the list view
     * @return this
     */
    EntityListBuilder<T> route(Class<? extends Component> listView);

    /**
     * Opens the given detail route when a row is tapped, passing the {@linkplain #idOf(Function) identity} of the row
     * as the {@code id} query parameter, which {@code EntityDetailView} reads. Replaces
     * {@link #onOpen(Consumer)} for the common case.
     * @param detailView the route class of the detail view
     * @return this
     */
    EntityListBuilder<T> detail(Class<? extends Component> detailView);

    /**
     * Create action that navigates to the given route: the desktop header button, the iOS top bar plus and the
     * Android floating action button. Replaces {@link #onCreate(String, Runnable)} for the common case.
     * @param label    the label, e.g. "New product"
     * @param formView the route class of the create view
     * @return this
     */
    EntityListBuilder<T> create(String label, Class<? extends Component> formView);

    /**
     * Create action driven by a shared {@link com.iyensoft.vaadin.flow.components.EntityFormDefinition}, using the
     * same rule as {@link EntityDetailBuilder#editForm}: fewer fields than the definition's threshold (default 10)
     * open an {@link com.iyensoft.vaadin.flow.components.EntityFormSheet} over the list, which refreshes after
     * saving; otherwise the create page declared with {@code pages(createView, editView)} opens.
     * @param label      the label, e.g. "New product"
     * @param definition the form body
     * @return this
     */
    EntityListBuilder<T> create(String label, com.iyensoft.vaadin.flow.components.EntityFormDefinition<?> definition);

    /**
     * Like {@link #create(String, com.iyensoft.vaadin.flow.components.EntityFormDefinition)} with the mode forced
     * instead of derived from the field count.
     * @param label      the label
     * @param definition the form body
     * @param mode       {@code AUTO}, {@code SHEET} or {@code PAGE}
     * @return this
     */
    EntityListBuilder<T> create(String label, com.iyensoft.vaadin.flow.components.EntityFormDefinition<?> definition,
                                com.iyensoft.vaadin.flow.components.EntityFormMode mode);

    /**
     * Adds an entry to the actions column of the table: a trailing column with a horizontal-ellipsis
     * ({@link VaadinIcon#ELLIPSIS_H}) button that opens the menu of the declared actions for that row. The column is
     * added when at least one action is declared. The list is refreshed after an action has run, so the row, the chip
     * counts and the summary show its effect.
     * <p>
     * The column is part of the table, which is the desktop layout. A phone shows rows without it: the same actions are
     * reached from the detail screen, see {@link EntityDetailBuilder#menuAction(VaadinIcon, String, Consumer)}.
     * </p>
     * <pre>{@code .rowAction(VaadinIcon.EDIT, "Edit", s -> UI.getCurrent().navigate(...))}</pre>
     * @param icon    the icon of the entry
     * @param label   the label of the entry
     * @param handler runs with the row's entity
     * @return this
     */
    EntityListBuilder<T> rowAction(VaadinIcon icon, String label, Consumer<T> handler);

    /**
     * Like {@link #rowAction(VaadinIcon, String, Consumer)}, offered only for the rows where {@code visibleFor} is
     * true, so every row shows the actions that apply to it. A row where none applies shows no menu.
     * <pre>{@code .rowAction(VaadinIcon.PAUSE, "Put on hold", Customer::active, service::putOnHold)}</pre>
     * @param icon       the icon of the entry
     * @param label      the label of the entry
     * @param visibleFor the rows that get this entry
     * @param handler    runs with the row's entity
     * @return this
     */
    EntityListBuilder<T> rowAction(VaadinIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler);

    /**
     * An action that is hard to undo, such as a delete or a block: shown in the error colour. Offered on every row.
     * @param icon    the icon of the entry
     * @param label   the label of the entry
     * @param handler runs with the row's entity
     * @return this
     */
    EntityListBuilder<T> destructiveRowAction(VaadinIcon icon, String label, Consumer<T> handler);

    /**
     * Like {@link #destructiveRowAction(VaadinIcon, String, Consumer)}, offered only for the rows where
     * {@code visibleFor} is true.
     * @param icon       the icon of the entry
     * @param label      the label of the entry
     * @param visibleFor the rows that get this entry
     * @param handler    runs with the row's entity
     * @return this
     */
    EntityListBuilder<T> destructiveRowAction(VaadinIcon icon, String label, Predicate<T> visibleFor,
            Consumer<T> handler);

    /**
     * Adds an action on several rows at once. Declaring one adds a checkbox column to the table; once rows are
     * ticked, the table's toolbar shows how many are selected, a Clear button and the declared bulk actions. The
     * table is rebuilt after an action has run, which also clears the selection.
     * <p>
     * The handler gets the ticked rows only, so it is the place to leave out those the action does not apply to:
     * {@code rows -> rows.stream().filter(Supplier::active).forEach(service::putOnHold)}.
     * </p>
     * <p>
     * Selection is part of the table, which is the desktop layout: a phone shows rows without checkboxes. The
     * toolbar is the one with the search field, so it is shown when the list has its default layout.
     * </p>
     * @param icon    the icon of the toolbar button
     * @param label   the label of the toolbar button
     * @param handler runs with the ticked rows, never empty
     * @return this
     */
    EntityListBuilder<T> bulkAction(VaadinIcon icon, String label, Consumer<List<T>> handler);

    /**
     * Like {@link #bulkAction(VaadinIcon, String, Consumer)}, for an action that is hard to undo, such as a delete: the
     * toolbar button is shown in the error colour.
     * @param icon    the icon of the toolbar button
     * @param label   the label of the toolbar button
     * @param handler runs with the ticked rows, never empty
     * @return this
     */
    EntityListBuilder<T> destructiveBulkAction(VaadinIcon icon, String label, Consumer<List<T>> handler);

    /**
     * Like {@link #bulkAction(VaadinIcon, String, Consumer)}, available only for rows it applies to: the toolbar button
     * is enabled while at least one row is ticked and <em>every</em> ticked row satisfies {@code appliesTo}, and
     * disabled otherwise. The handler then gets rows it can act on, so it need not filter.
     * <p>
     * The condition is asked each time the selection changes and reads only the ticked entities, so use a plain method
     * of the entity such as {@code Supplier::active}, never a query.
     * </p>
     * <pre>{@code .bulkAction(VaadinIcon.PAUSE, "Put on hold", Supplier::active, rows -> rows.forEach(service::putOnHold))}</pre>
     * @param icon      the icon of the toolbar button
     * @param label     the label of the toolbar button
     * @param appliesTo the rows the action applies to
     * @param handler   runs with the ticked rows, never empty, all of which satisfy {@code appliesTo}
     * @return this
     */
    EntityListBuilder<T> bulkAction(VaadinIcon icon, String label, Predicate<T> appliesTo, Consumer<List<T>> handler);

    /**
     * Like {@link #bulkAction(VaadinIcon, String, Predicate, Consumer)}, for an action that is hard to undo: the
     * toolbar button is shown in the error colour.
     * @param icon      the icon of the toolbar button
     * @param label     the label of the toolbar button
     * @param appliesTo the rows the action applies to
     * @param handler   runs with the ticked rows, never empty, all of which satisfy {@code appliesTo}
     * @return this
     */
    EntityListBuilder<T> destructiveBulkAction(VaadinIcon icon, String label, Predicate<T> appliesTo,
            Consumer<List<T>> handler);

    /**
     * Overrides, for this list only, the {@link com.iyensoft.vaadin.flow.components.AccessPolicy#current() application
     * policy} that decides the permissions below. Rarely needed: the application sets the policy once.
     * The table offers multi-select on desktop when the user may run at least one bulk action; the bulk actions declared with {@link #requires(String)} appear
     * in its toolbar only for users holding the permission.
     * @param permitted whether the current user holds a permission
     * @return this
     */
    EntityListBuilder<T> permissions(Predicate<String> permitted);

    /**
     * Restricts the bulk action declared just before to users holding {@code permission}, see
     * {@link #permissions(Predicate)}.
     * <pre>{@code .bulkAction(VaadinIcon.TRASH, "Delete", rows -> ...).requires("quotation:DELETE")}</pre>
     * @param permission the permission the user needs
     * @return this
     */
    EntityListBuilder<T> requires(String permission);

    /**
     * Guards the whole screen: a user who does not hold {@code permission}, see {@link #permissions(Predicate)}, gets
     * the no-access state and no data is read.
     * <pre>{@code .accessRequires("contacts:read", "scope=all_contacts · missing")}</pre>
     * @param permission the permission the user needs to see the screen
     * @param detail     the diagnostic line shown in the no-access state, or null for none
     * @return this
     */
    EntityListBuilder<T> accessRequires(String permission, String detail);

    /**
     * @return whether the current user may see the screen guarded with {@link #accessRequires(String, String)};
     *         true when none was declared. The detail screens of the same entity use it too, so a direct link to a
     *         record is guarded like the list.
     */
    default boolean screenPermitted() {
        return true;
    }

    /**
     * @return the diagnostic line given to {@link #accessRequires(String, String)}, or null
     */
    default String screenAccessDetail() {
        return null;
    }

    /**
     * Gives the line shown in the load-error state, e.g. {@code error -> "GET /v1/contacts → 503"}. The list shows
     * that state, with a "Try again" button, whenever reading the data fails; this only adds the application's detail.
     * @param detail builds the diagnostic line from the failure
     * @return this
     */
    EntityListBuilder<T> errorDetail(java.util.function.Function<Throwable, String> detail);

    /**
     * @return the title given with {@link #title(String)}, empty when none
     */
    String screenTitle();

    /**
     * @return the route given with {@link #route(Class)}, or null
     */
    Class<? extends Component> listRoute();

    /**
     * Identity of an entity, used to highlight the selected row of the master pane. Defaults to equality.
     * @param id the identity extractor
     * @return this
     */
    EntityListBuilder<T> idOf(Function<T, ?> id);

    /**
     * @return the configured phone tab bar, or null; lets the detail screen show the same navigation
     */
    Consumer<MobileTabBarBuilder> tabBarConfigurer();

    /**
     * Configures the master pane of a {@code MasterDetailLayout} from this declaration: header, filter chips with
     * live counts, search and a one-column listing of {@link #phoneRow phone rows}.
     * @param master the master options of the layout
     */
    void master(MasterDetailConfigurator.MasterOptions<T> master);

    /**
     * @return the entity class
     */
    Class<T> beanType();

    /**
     * @return the identity extractor, see {@link #idOf}
     */
    Function<T, ?> identity();

    /**
     * @return the number of entities there are, with no search or filter applied; zero means the screens show their
     *         empty state
     */
    long totalCount();

    /**
     * Locates a row under the criteria the list currently shows, so a detail screen can scroll its master list to the
     * selected entity. Delegates to {@link DataSource#positionOf}; never reads rows.
     *
     * @param item    the entity
     * @param context the search, filter and sort in effect, may be null
     * @return the zero-based row index, or null when unknown
     */
    default Integer indexOf(T item, com.iyensoft.vaadin.flow.components.ListingQueryContext context) {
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
            java.util.function.Consumer<java.util.function.Supplier<com.iyensoft.vaadin.flow.components.ListFilter>> receiver) {
        return this;
    }

    /**
     * @return the responsive list component
     */
    Component build();

}
