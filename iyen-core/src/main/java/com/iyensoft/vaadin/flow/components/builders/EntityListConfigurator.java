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
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToLongFunction;

import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.iyensoft.vaadin.flow.components.EntityFormMode;
import com.iyensoft.vaadin.flow.components.EntityFormDefinition;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.ListingBundleBuilder;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.internal.components.builders.EntityListPresentationTarget;
import com.vaadin.flow.component.Component;
import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * Configurator for a complete, responsive entity list screen. The framework owns everything that is the same for
 * every entity: switching between the phone and desktop layouts, platform-native phone chrome (top bar, search,
 * segmented control or chips, tab bar, floating action button), the desktop header, filter chips with live
 * counts, the paginated table card, search, filtering, and navigation to the detail and create screens.
 * The application only declares what is specific to the entity.
 * <p>
 * Every method returns the concrete configurator type {@code C}, so {@link EntityListBuilder} and any specialised
 * builder keep chaining on their own type. Use {@link EntityListBuilder#create(Class)} (or
 * {@code Components.entityList(...)}) to obtain a builder.
 * </p>
 *
 * @param <T> the entity type
 * @param <C> the concrete configurator type
 *
 * @since 12.0.1
 * @see EntityListBuilder
 */
public interface EntityListConfigurator<T, C extends EntityListConfigurator<T, C>> extends ComponentConfigurator<C> {

    /**
     * Label after the phone result count, e.g. "pieces"; defaults to the navigation title.
     * @param label the label
     * @return this
     */
    C resultLabel(String label);

    /**
     * Where the rows come from, normally a service method reference such as {@code service::fetch}.
     * @param rows the chunked fetch
     * @return this
     */
    C rows(EntityListBuilder.Rows<T> rows);

    /**
     * Optional row count for a filter ({@code null} = unfiltered). Without it the list never counts: it shows no total
     * and pages without a size.
     * @param count the count, may return -1 for unknown
     * @return this
     */
    C count(ToLongFunction<QueryFilter> count);

    /**
     * Locates a row so a lazy list can scroll to an item and the detail screen can open on it. Required: a list
     * cannot be built without it. Return null when the item is not in the result.
     * @param locator the lookup
     * @return this
     */
    C positionOf(EntityListBuilder.Locator<T> locator);

    /**
     * The order of the rows until the user picks one, e.g. {@code defaultSort(Model.CREATED_AT, DESCENDING)} to list
     * the newest first. It reaches {@link #rows} and {@link #positionOf} whenever no sort is chosen, so the highlighted
     * row and the scroll position agree with what is shown. Index the sorted column together with the id.
     * @param property the property to sort by
     * @param direction the direction
     * @return this
     */
    C defaultSort(com.holonplatform.core.Path<?> property, QuerySort.SortDirection direction);

    /**
     * Declares a figure for the statistics, computed by any query you like (a count, a sum, a grouped or native SQL).
     * Read it in {@code stats(kpis -> ...)} with {@code kpis.get(name, type)} or {@code kpis.count(name)}. The query
     * runs once per render, on first read, and is never cached across renders.
     * @param name the figure name
     * @param query runs the query and returns the figure
     * @return this
     */
    C kpi(String name, Supplier<?> query);

    /**
     * List-local noun used by empty/error messages and, unless overridden with {@link #resultLabel(String)}, the
     * phone result-count caption. The visible header is declared with {@link #header(Function)}. Detail and form
     * screens declare their own master/back labels.
     * @param title the list noun
     * @return this
     */
    C title(String title);

    /**
     * The visible header, created for each render. The function receives the unfiltered total row count so it can show
     * a live count in the headline or another header slot. Configure breadcrumbs, subtitle, tags, media and direct
     * components through {@link MaterialHeader}; the framework adds its platform navigation/search/create controls.
     * @param header creates a fresh header for the current total row count
     * @return this
     */
    C header(Function<Long, MaterialHeader> header);

    /**
     * Adds a filter shown as chips on desktop and as a segmented control or chips on phones. Desktop chips show
     * the live count of matching rows.
     * @param label  the label
     * @param filter the filter, null for "all"
     * @return this
     */
    C chips(String label, QueryFilter filter);

    /**
     * Declares how the list looks on one kind of device. Call it once with a {@link DesktopListPresentation} and once
     * with a {@link PhoneListPresentation}; what is shared by every device (data, filters, actions, routes) is
     * declared on this configurator.
     * @param presentation the device's presentation
     * @return this
     */
    @SuppressWarnings("unchecked")
    default C on(ListPresentation<T> presentation) {
        Objects.requireNonNull(presentation, "presentation must not be null")
                .applyTo((EntityListPresentationTarget<T>) this);
        return (C) this;
    }

    /**
     * Your own component under the header, on every screen size, e.g. a banner or a summary. It is built each time
     * the list is rendered.
     * @param top supplies the component
     * @return this
     */
    C banner(Supplier<Component> top);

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
     * {@link #banner(Supplier)} only applies to the default order; in a layout use
     * {@link EntityListBuilder.Layout#add(Supplier)}. Place declared statistics with
     * {@link EntityListBuilder.Layout#stats()}, and device-specific components registered by
     * {@link DesktopListPresentation.Builder#slot(String, Supplier)} or
     * {@link PhoneListPresentation.Builder#slot(String, Supplier)} with
     * {@link EntityListBuilder.Layout#slot(String)}.
     * @param layout declares the sequence
     * @return this
     */
    C layout(Consumer<EntityListBuilder.Layout> layout);

    /**
     * Customizes the underlying table builder, for anything not covered here.
     * @param customizer receives the listing builder
     * @return this
     */
    C listing(Consumer<ListingBundleBuilder<T>> customizer);

    /**
     * Table search placeholder.
     * @param prompt the placeholder
     * @return this
     */
    C searchPrompt(String prompt);

    /**
     * Enables the advanced filter controls in both the list and the detail's master pane.
     * Search and declared filter chips remain available when disabled.
     * @param enabled whether the data source supports advanced filters; true by default
     * @return this
     */
    C advancedFilters(boolean enabled);

    /**
     * Called when a row is opened.
     * @param onOpen the handler
     * @return this
     */
    C onOpen(Consumer<T> onOpen);

    /**
     * Create action: the desktop header button, the iOS top bar plus and the Android floating action button.
     * @param label    the label, e.g. "New product"
     * @param onCreate the handler
     * @return this
     */
    C onCreate(String label, Runnable onCreate);

    /**
     * Takes over the Refresh action of the table's menu. The starter does the work (typically off the screen) and
     * runs the callback it is given when it ends, from any thread; the callback renders the list again, header and
     * figures included.
     * @param starter the starter
     * @return this
     */
    C onRefresh(Consumer<Runnable> starter);

    /**
     * Adds an entry, with an icon, to the header's vertical-ellipsis menu on desktop and phone. Refresh is always
     * the first entry; the entries declared here follow in declaration order.
     * @param icon    the icon of the entry
     * @param label   the label, e.g. "Export"
     * @param handler runs when the entry is chosen
     * @return this
     */
    C menuAction(LucideIcon icon, String label, Runnable handler);

    /**
     * The route of this list screen. The detail and the create screens use it to return here, with this list's
     * {@linkplain #title(String) title} as the label, so they need not repeat either.
     * @param listView the route class of the list view
     * @return this
     */
    C route(Class<? extends Component> listView);

    /**
     * Opens the given detail route when a row is tapped, passing the {@linkplain #idOf(Function) identity} of the row
     * as the {@code id} query parameter, which {@code EntityDetailView} reads. Replaces
     * {@link #onOpen(Consumer)} for the common case.
     * @param detailView the route class of the detail view
     * @return this
     */
    C detail(Class<? extends Component> detailView);

    /**
     * Create action that navigates to the given route: the desktop header button, the iOS top bar plus and the
     * Android floating action button. Replaces {@link #onCreate(String, Runnable)} for the common case.
     * @param label    the label, e.g. "New product"
     * @param formView the route class of the create view
     * @return this
     */
    C create(String label, Class<? extends Component> formView);

    /**
     * Create action driven by a shared {@link com.iyensoft.vaadin.flow.components.EntityFormDefinition}, using the
     * same rule as {@link EntityDetailBuilder#editFormMode(EntityFormMode)}: fewer fields than the definition's threshold (default 10)
     * open an {@link com.iyensoft.vaadin.flow.components.EntityFormSheet} over the list, which refreshes after
     * saving; otherwise the create page declared with {@code pages(createView, editView)} opens.
     * @param label      the label, e.g. "New product"
     * @param definition the form body
     * @return this
     */
    C create(String label, EntityFormDefinition<?> definition);

    /**
     * Like {@link #create(String, com.iyensoft.vaadin.flow.components.EntityFormDefinition)} with the mode forced
     * instead of derived from the field count.
     * @param label      the label
     * @param definition the form body
     * @param mode       {@code AUTO}, {@code SHEET} or {@code PAGE}
     * @return this
     */
    C create(String label, EntityFormDefinition<?> definition, EntityFormMode mode);

    /**
     * Adds an entry to the actions column of the table: a trailing column with a horizontal-ellipsis
     * ({@code LucideIcon.ELLIPSIS_H}) button that opens the menu of the declared actions for that row. The column is
     * added when at least one action is declared. The list is refreshed after an action has run, so the row, the chip
     * counts and the summary show its effect.
     * <p>
     * The column is part of the table, which is the desktop layout. A phone shows rows without it: the same actions are
     * reached from the detail screen, see
     * {@link EntityDetailConfigurator#action(EntityDetailConfigurator.ActionType, String, LucideIcon, Consumer)}.
     * </p>
     * <pre>{@code .rowAction(LucideIcon.EDIT, "Edit", s -> UI.getCurrent().navigate(...))}</pre>
     * @param icon    the icon of the entry
     * @param label   the label of the entry
     * @param handler runs with the row's entity
     * @return this
     */
    C rowAction(LucideIcon icon, String label, Consumer<T> handler);

    /**
     * Like {@link #rowAction(LucideIcon, String, Consumer)}, offered only for the rows where {@code visibleFor} is
     * true, so every row shows the actions that apply to it. A row where none applies shows no menu.
     * <pre>{@code .rowAction(LucideIcon.PAUSE, "Put on hold", Customer::active, service::putOnHold)}</pre>
     * @param icon       the icon of the entry
     * @param label      the label of the entry
     * @param visibleFor the rows that get this entry
     * @param handler    runs with the row's entity
     * @return this
     */
    C rowAction(LucideIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler);

    /**
     * An action that is hard to undo, such as a delete or a block: shown in the error colour. Offered on every row.
     * @param icon    the icon of the entry
     * @param label   the label of the entry
     * @param handler runs with the row's entity
     * @return this
     */
    C destructiveRowAction(LucideIcon icon, String label, Consumer<T> handler);

    /**
     * Like {@link #destructiveRowAction(LucideIcon, String, Consumer)}, offered only for the rows where
     * {@code visibleFor} is true.
     * @param icon       the icon of the entry
     * @param label      the label of the entry
     * @param visibleFor the rows that get this entry
     * @param handler    runs with the row's entity
     * @return this
     */
    C destructiveRowAction(LucideIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler);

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
    C bulkAction(LucideIcon icon, String label, Consumer<List<T>> handler);

    /**
     * Like {@link #bulkAction(LucideIcon, String, Consumer)}, for an action that is hard to undo, such as a delete: the
     * toolbar button is shown in the error colour.
     * @param icon    the icon of the toolbar button
     * @param label   the label of the toolbar button
     * @param handler runs with the ticked rows, never empty
     * @return this
     */
    C destructiveBulkAction(LucideIcon icon, String label, Consumer<List<T>> handler);

    /**
     * Like {@link #bulkAction(LucideIcon, String, Consumer)}, available only for rows it applies to: the toolbar button
     * is enabled while at least one row is ticked and <em>every</em> ticked row satisfies {@code appliesTo}, and
     * disabled otherwise. The handler then gets rows it can act on, so it need not filter.
     * <p>
     * The condition is asked each time the selection changes and reads only the ticked entities, so use a plain method
     * of the entity such as {@code Supplier::active}, never a query.
     * </p>
     * <pre>{@code .bulkAction(LucideIcon.PAUSE, "Put on hold", Supplier::active, rows -> rows.forEach(service::putOnHold))}</pre>
     * @param icon      the icon of the toolbar button
     * @param label     the label of the toolbar button
     * @param appliesTo the rows the action applies to
     * @param handler   runs with the ticked rows, never empty, all of which satisfy {@code appliesTo}
     * @return this
     */
    C bulkAction(LucideIcon icon, String label, Predicate<T> appliesTo, Consumer<List<T>> handler);

    /**
     * Like {@link #bulkAction(LucideIcon, String, Predicate, Consumer)}, for an action that is hard to undo: the
     * toolbar button is shown in the error colour.
     * @param icon      the icon of the toolbar button
     * @param label     the label of the toolbar button
     * @param appliesTo the rows the action applies to
     * @param handler   runs with the ticked rows, never empty, all of which satisfy {@code appliesTo}
     * @return this
     */
    C destructiveBulkAction(LucideIcon icon, String label, Predicate<T> appliesTo, Consumer<List<T>> handler);

    /**
     * Overrides, for this list only, the {@link com.iyensoft.vaadin.flow.components.AccessPolicy#current() application
     * policy} that decides the permissions below. Rarely needed: the application sets the policy once.
     * The table offers multi-select on desktop when the user may run at least one bulk action; the bulk actions
     * declared with {@link #requires(String)} appear in its toolbar only for users holding the permission.
     * @param permitted whether the current user holds a permission
     * @return this
     */
    C permissions(Predicate<String> permitted);

    /**
     * Restricts the bulk action declared just before to users holding {@code permission}, see
     * {@link #permissions(Predicate)}.
     * <pre>{@code .bulkAction(LucideIcon.TRASH, "Delete", rows -> ...).requires("quotation:DELETE")}</pre>
     * @param permission the permission the user needs
     * @return this
     */
    C requires(String permission);

    /**
     * Guards the whole screen: a user who does not hold {@code permission}, see {@link #permissions(Predicate)}, gets
     * the no-access state and no data is read.
     * <pre>{@code .accessRequires("contacts:read", "scope=all_contacts · missing")}</pre>
     * @param permission the permission the user needs to see the screen
     * @param detail     the diagnostic line shown in the no-access state, or null for none
     * @return this
     */
    C accessRequires(String permission, String detail);

    /**
     * Gives the line shown in the load-error state, e.g. {@code error -> "GET /v1/contacts → 503"}. The list shows
     * that state, with a "Try again" button, whenever reading the data fails; this only adds the application's detail.
     * @param detail builds the diagnostic line from the failure
     * @return this
     */
    C errorDetail(Function<Throwable, String> detail);

    /**
     * Identity of an entity, used to highlight the selected row of the master pane. Defaults to equality.
     * @param id the identity extractor
     * @return this
     */
    C idOf(Function<T, ?> id);

    /**
     * Content of each row when this list is the master pane of a detail. Declare it inside
     * {@code EntityDetailConfigurator#masterList(java.util.function.Consumer)} so the whole master pane is in one place.
     * @param row creates the master-pane row for an entity
     * @return this
     */
    C masterRow(Function<T, EntityDetailBuilder.MasterRow> row);

    /**
     * Label above the master pane of a detail (and the phone back link). Declare it inside
     * {@code EntityDetailConfigurator#masterList(java.util.function.Consumer)}.
     * @param title the master pane label
     * @return this
     */
    C masterTitle(String title);

    /**
     * Like {@link #masterTitle(String)}, with a component (for example a plus button) shown at the end of the
     * master pane header, opposite the title.
     * @param title the master pane label
     * @param action creates the trailing component when the master header is built
     * @return this
     */
    C masterTitle(String title, Supplier<Component> action);

    /**
     * Declares once how an entity's status maps to a colour. The detail screen that uses this list as its master
     * reads the same mapping through {@code EntityListBuilder#statusToneOf()}.
     * @param status extracts the status of an entity
     * @param tones status to colour; a status without an entry is neutral
     * @return this
     */
    C statusTones(Function<T, String> status, Map<String, AccentColor> tones);

}
