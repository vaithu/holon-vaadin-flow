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

import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultEntityDetailBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.icon.VaadinIcon;

/**
 * Builder for a complete, responsive master-detail screen. The master is the {@link EntityListBuilder} that already
 * describes the list, so rows, filters and search are declared once. The framework owns the phone flow (list, then a
 * detail screen with a back bar and the same tab bar), the desktop split (master pane beside the detail), the hero or
 * header, the statistic strip, the field cards and navigation by id. The application declares only what is
 * specific to the entity.
 *
 * <pre>
 * Components.entityDetail(listDefinition)
 *         .lookup(id -&gt; service.findById(Long.parseLong(id)))
 *         .initial(service::findFirst)
 *         .breadcrumb("Catalog", "Products")
 *         .backLabel("Products")
 *         .header(p -&gt; Components.materialHeader()
 *                 .headline(p.getName())
 *                 .subtitle(new Span(p.getSku() + " · " + p.getCategory()))
 *                 .tags(Components.statusBadge(p.getStatus(), StatusBadge.Variant.SUCCESS))
 *                 .build())
 *         .hero(p -&gt; Components.heroStrip().cells(java.util.List.of(
 *                 new HeroStrip.Cell("Stock", String.valueOf(p.getStock()), null, false,
 *                         HeroStrip.ValueVariant.DEFAULT))).build())
 *         .panel("Pricing", p -&gt; Components.keyValueList().asFields()
 *                 .addItem("List price", String.valueOf(p.getPrice()))
 *                 .addItem("Cost", String.valueOf(p.getCost())))
 *         .build();
 * </pre>
 *
 * @param <T> the entity type
 *
 * @since 12.0.1
 */
public interface EntityDetailBuilder<T> {

    /**
     * The built screen.
     *
     * @param <T> the entity type
     */
    interface Detail<T> {

        /**
         * @return the component to add to the view
         */
        Component component();

        /**
         * Shows the entity with the given id, from the route.
         * @param id the id
         * @return true when found and shown
         */
        boolean openById(String id);
    }

    /**
     * Creates a builder.
     * @param <T>  the entity type
     * @param list the list definition that provides the master (rows, filters, search)
     * @return a new builder
     */
    static <T> EntityDetailBuilder<T> create(EntityListBuilder<T> list) {
        return new DefaultEntityDetailBuilder<>(list);
    }

    /**
     * How an entity is found from the route id.
     * @param lookup the lookup
     * @return this
     */
    EntityDetailBuilder<T> lookup(Function<String, Optional<T>> lookup);

    /**
     * Replaces the desktop master list by a lazy tree. Choosing an item of the tree shows it in the detail pane, so
     * the items of every level are of the entity type and the lookup must resolve the ids the source returns from
     * {@link MasterDetailConfigurator.HierarchicalDataSource#id(Object)}. The phone flow keeps the list.
     * @param source  the hierarchy
     * @param options presentation of the tree (label, trailing cell, expanded items, refresh signals)
     * @return this
     */
    EntityDetailBuilder<T> tree(MasterDetailConfigurator.HierarchicalDataSource<T> source,
            Consumer<MasterDetailConfigurator.TreeOptions<T>> options);

    /**
     * The entity shown when none is requested.
     * @param initial the supplier
     * @return this
     */
    EntityDetailBuilder<T> initial(Supplier<Optional<T>> initial);

    /**
     * Desktop breadcrumb prefix; the entity title is appended.
     * @param labels the labels, outermost first
     * @return this
     */
    EntityDetailBuilder<T> breadcrumb(String... labels);

    /**
     * Desktop breadcrumb prefix with navigation: items that carry a route are links; the entity title is appended.
     * @param items the items, outermost first
     * @return this
     */
    EntityDetailBuilder<T> breadcrumb(BreadcrumbsItem... items);

    /**
     * Phone back label, e.g. the list title. Without a back declaration the detail returns to the route the list
     * declared with {@link EntityListBuilder#route(Class)}, labelled with the list title.
     * @param label the label
     * @return this
     */
    EntityDetailBuilder<T> backLabel(String label);

    /**
     * Phone back navigation to the list screen. Going back navigates to the list route, so the address bar and
     * the browser history follow.
     * @param label  the label of the list screen, e.g. "Customers"
     * @param target the list route class
     * @return this
     */
    EntityDetailBuilder<T> backLabel(String label, Class<? extends com.vaadin.flow.component.Component> target);

    /** Supplies host-owned route navigation, including query parameters, for an embedded detail's back link. */
    EntityDetailBuilder<T> onBack(Runnable action);

    /**
     * Shows the selected record without mounting a master list. Use for a dedicated detail route whose directory
     * is a separate screen; phone and desktop keep the same declared detail content.
     * @return this
     */
    EntityDetailBuilder<T> standalone();

    /**
     * Creates the entity header. The function is called for each entity shown and must return a fresh header.
     * The framework adds its breadcrumb and declared actions to the returned header. If omitted, the header is
     * derived from the entity bean.
     * @param header creates the header for an entity
     * @return this
     */
    EntityDetailBuilder<T> header(Function<T, MaterialHeader> header);

    /**
     * Cover media for an image-led record. On phones the cover leads, navigation overlays it, and the header
     * follows the tabs in the overview. Desktop retains its master/detail structure and shows the same media.
     * Content tabs on phones replace the cover with a compact presentation of that same header and navigation.
     * @param cover a fresh image, carousel or other media component for the current item
     * @return this
     */
    EntityDetailBuilder<T> cover(Function<T, Component> cover);

    /**
     * Record action area at the end of the detail content on every screen size.
     * On phones it scrolls with the page; only the bottom navigation stays fixed.
     * Use a concise value/label and a real action, never an application-owned fixed layout.
     * @param footer fresh footer content for the current item
     * @return this
     */
    EntityDetailBuilder<T> footer(Function<T, Component> footer);

    /**
     * Adds a hero strip created for the item on display. The complete {@link HeroStrip} component is supplied, so its
     * header, tags, cells, variants and other options are available. It appears on desktop and phone.
     * @param hero creates the hero strip for an item
     * @return this
     */
    EntityDetailBuilder<T> hero(Function<T, HeroStrip> hero);

    /**
     * A titled panel that holds a component. It sits among the other panels in the
     * order declared and is rebuilt for each item shown. On a phone it is a grouped card (iOS) or a flat block
     * under an accent heading (Android). Use {@code Components.keyValueList()} for label/value rows.
     * <pre>{@code .panel("Orders", customer -> ordersGrid(customer))}</pre>
     * @param title   the panel title
     * @param content creates the component for an item
     * @return this
     */
    EntityDetailBuilder<T> panel(String title, Function<T, com.vaadin.flow.component.Component> content);

    /**
     * A titled panel like {@link #panel(String, Function)}, whose header you can configure for the item shown: a
     * trailing button, supporting details. The header function runs for each item shown, so a click handler sees the
     * current entity.
     * <pre>{@code
     * .panel("Orders", c -> ordersGrid(c),
     *        (c, header) -> header.actions(Components.button().text("Add").tertiary()
     *                .withClickListener(e -> addOrder(c)).build()))
     * }</pre>
     * @param title   the panel title
     * @param content creates the component for an item
     * @param header  configures the panel header for an item, e.g. {@code header.actions(...)}
     * @return this
     */
    EntityDetailBuilder<T> panel(String title, Function<T, com.vaadin.flow.component.Component> content,
            java.util.function.BiConsumer<T, DetailPanelConfigurator<?>> header);

    /**
     * Your own component below the sections, without a panel around it, e.g. a grid or a chart. It is rebuilt for
     * each item shown.
     * @param content creates the component for an item
     * @return this
     */
    EntityDetailBuilder<T> content(Function<T, com.vaadin.flow.component.Component> content);

    /**
     * The order of what the detail shows below its header and tab bar (the overview, the first tab), as a sequence you
     * compose: the framework's blocks and your own components in any order. Without a layout the default order applies:
     * the hero, panels as declared, then {@link #content(Function)}. Anything you leave out is
     * not shown. The header, the tiles and the tab bar stay where they are.
     * <pre>{@code
     * .layout(l -> l
     *         .hero()
     *         .section("Customer")
     *         .add(order -> agingBar(order))     // yours, between two sections
     *         .section("Price details")
     *         .sections()                        // every section not placed yet
     *         .add(order -> footnote(order)))    // yours, at the end
     * }</pre>
     * @param layout declares the sequence
     * @return this
     */
    EntityDetailBuilder<T> layout(Consumer<Layout<T>> layout);

    /**
     * The sequence of the overview: each call adds the next block, top to bottom.
     *
     * @param <T> the entity type
     */
    interface Layout<T> {

        /** The hero strip declared with {@link EntityDetailBuilder#hero(Function)}. */
        Layout<T> hero();

        /**
         * One declared panel, by its title.
         * @param title the title given to {@code panel}
         * @return this
         */
        Layout<T> panel(String title);

        /** @deprecated use {@link #panel(String)} */
        @Deprecated(forRemoval = true)
        default Layout<T> section(String title) {
            return panel(title);
        }

        /** Every declared panel not placed yet, in the order declared. */
        Layout<T> panels();

        /** @deprecated use {@link #panels()} */
        @Deprecated(forRemoval = true)
        default Layout<T> sections() {
            return panels();
        }

        /** The component declared with {@link EntityDetailBuilder#content(Function)}. */
        Layout<T> content();

        /**
         * Your own component, on every screen size, built for the item on display and rebuilt when the item changes.
         * On a phone it gets the platform gutter.
         * @param block creates the component for an item
         * @return this
         */
        Layout<T> add(Function<T, Component> block);
    }

    /**
     * A tab with your own component. When any tab is declared, the detail shows a tab bar on every screen size: the
     * first tab is the overview (the hero, sections, panels and content declared above) and each declared tab shows
     * its component for the item on display. The component is built when the tab is selected and rebuilt when the
     * item changes.
     * <pre>{@code .tab("Orders", customer -> ordersGrid(customer))}</pre>
     * @param label   the tab label
     * @param content creates the tab component for an item
     * @return this
     */
    EntityDetailBuilder<T> tab(String label, Function<T, com.vaadin.flow.component.Component> content);

    /**
     * Like {@link #tab(String, Function)}, offered only for the entities where {@code visibleFor} is true. The
     * predicate may capture the current user's permission check.
     * @param label      the tab label
     * @param visibleFor the entities whose tab is shown
     * @param content    creates the tab component for an item
     * @return this
     */
    EntityDetailBuilder<T> tab(String label, Predicate<T> visibleFor,
            Function<T, com.vaadin.flow.component.Component> content);

    /**
     * The label of the first (overview) tab when tabs are declared with {@link #tab(String, Function)}; "Overview" by
     * default.
     * @param label the label
     * @return this
     */
    EntityDetailBuilder<T> overviewTab(String label);

    /**
     * Adds a phone quick-action tile.
     * @param icon    the icon
     * @param label   the label
     * @param handler the handler (required)
     * @return this
     */
    EntityDetailBuilder<T> tile(VaadinIcon icon, String label, Consumer<T> handler);

    /**
     * Like {@link #tile(VaadinIcon, String, Consumer)}, offered only for entities where {@code visibleFor} is true.
     * @param icon       the icon
     * @param label      the label
     * @param visibleFor the entities whose tile is shown
     * @param handler    the handler (required)
     * @return this
     */
    EntityDetailBuilder<T> tile(VaadinIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler);

    /**
     * Registers the Edit action (primary desktop button and phone tile) driven by a shared
     * {@link com.iyensoft.vaadin.flow.components.EntityFormDefinition}. Few fields (below the definition's threshold,
     * default 10) open an {@link com.iyensoft.vaadin.flow.components.EntityFormSheet} over the detail, which
     * refreshes after saving. Otherwise the page declared with the definition's
     * {@code pages(createView, editView)} opens. Override with {@link #formMode}.
     * @param definition the form body (required)
     * @return this
     */
    EntityDetailBuilder<T> editForm(com.iyensoft.vaadin.flow.components.EntityFormDefinition<T> definition);

    /**
     * Forces the Edit form into a sheet or a page; {@code AUTO} (the default) decides from the field count.
     * @param mode the mode (required)
     * @return this
     */
    EntityDetailBuilder<T> formMode(com.iyensoft.vaadin.flow.components.EntityFormMode mode);

    /**
     * Adds a desktop header button.
     * @param label   the label
     * @param icon    the icon
     * @param handler the handler (required)
     * @return this
     */
    EntityDetailBuilder<T> action(String label, VaadinIcon icon, Consumer<T> handler);

    /**
     * Like {@link #action(String, VaadinIcon, Consumer)}, offered only for entities where {@code visibleFor} is true.
     * @param label      the label
     * @param icon       the icon
     * @param visibleFor the entities whose action is shown
     * @param handler    the handler (required)
     * @return this
     */
    EntityDetailBuilder<T> action(String label, VaadinIcon icon, Predicate<T> visibleFor, Consumer<T> handler);

    /**
     * Adds the primary desktop header button.
     * @param label   the label
     * @param icon    the icon
     * @param handler the handler (required)
     * @return this
     */
    EntityDetailBuilder<T> primaryAction(String label, VaadinIcon icon, Consumer<T> handler);

    /**
     * Like {@link #primaryAction(String, VaadinIcon, Consumer)}, offered only for entities where {@code visibleFor}
     * is true.
     * @param label      the label
     * @param icon       the icon
     * @param visibleFor the entities whose action is shown
     * @param handler    the handler (required)
     * @return this
     */
    EntityDetailBuilder<T> primaryAction(String label, VaadinIcon icon, Predicate<T> visibleFor,
            Consumer<T> handler);

    /**
     * Adds a decision button such as Accept or Reject. On a phone it is a coloured button in the action row at the
     * end of the scrollable content; on desktop it is a coloured button in the header. Declare at most two.
     * <pre>{@code .decision("Reject", VaadinIcon.CLOSE, AccentColor.ERROR, order -> service.reject(order))}</pre>
     * @param label   the label
     * @param icon    the icon
     * @param tone    the colour: SUCCESS, ERROR, WARNING or INFO; null is the accent colour
     * @param handler the handler (required)
     * @return this
     */
    EntityDetailBuilder<T> decision(String label, VaadinIcon icon, AccentColor tone, Consumer<T> handler);

    /**
     * Like {@link #decision(String, VaadinIcon, AccentColor, Consumer)}, offered only for entities where
     * {@code visibleFor} is true.
     * @param label      the label
     * @param icon       the icon
     * @param tone       the colour
     * @param visibleFor the entities whose decision is shown
     * @param handler    the handler (required)
     * @return this
     */
    EntityDetailBuilder<T> decision(String label, VaadinIcon icon, AccentColor tone, Predicate<T> visibleFor,
            Consumer<T> handler);

    /**
     * Adds a desktop header icon button.
     * @param icon    the icon
     * @param label   the accessible label
     * @param handler the handler (required)
     * @return this
     */
    EntityDetailBuilder<T> iconAction(VaadinIcon icon, String label, Consumer<T> handler);

    /**
     * Like {@link #iconAction(VaadinIcon, String, Consumer)}, offered only for entities where {@code visibleFor} is
     * true.
     * @param icon       the icon
     * @param label      the accessible label
     * @param visibleFor the entities whose action is shown
     * @param handler    the handler (required)
     * @return this
     */
    EntityDetailBuilder<T> iconAction(VaadinIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler);

    /**
     * Adds an entry to the header's menu: a horizontal-ellipsis ({@link VaadinIcon#ELLIPSIS_H}) button, the last one in
     * the desktop header, that opens the menu of the declared entries. On a phone the same entries follow the
     * {@code action} entries in the "more" menu of the top bar. After an entry has run, the screen shows the entity as
     * it is stored then (read again with {@link #lookup(Function)}), so an entry that changes the entity is reflected
     * at once. The button is not shown for an item that none of the entries applies to.
     * <p>
     * This is the detail's counterpart of {@link EntityListBuilder#rowAction(VaadinIcon, String, Consumer)}.
     * </p>
     * <pre>{@code .menuAction(VaadinIcon.PAUSE, "Put on hold", Customer::active, service::putOnHold)}</pre>
     * @param icon    the icon of the entry
     * @param label   the label of the entry
     * @param handler runs with the entity on display (required)
     * @return this
     */
    EntityDetailBuilder<T> menuAction(VaadinIcon icon, String label, Consumer<T> handler);

    /**
     * Like {@link #menuAction(VaadinIcon, String, Consumer)}, offered only for the entities where {@code visibleFor}
     * is true.
     * @param icon       the icon of the entry
     * @param label      the label of the entry
     * @param visibleFor the entities that get this entry
     * @param handler    runs with the entity on display (required)
     * @return this
     */
    EntityDetailBuilder<T> menuAction(VaadinIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler);

    /**
     * An entry that is hard to undo, such as delete or a block: shown in the error colour.
     * @param icon    the icon of the entry
     * @param label   the label of the entry
     * @param handler runs with the entity on display (required)
     * @return this
     */
    EntityDetailBuilder<T> destructiveMenuAction(VaadinIcon icon, String label, Consumer<T> handler);

    /**
     * Like {@link #destructiveMenuAction(VaadinIcon, String, Consumer)}, offered only for the entities where
     * {@code visibleFor} is true.
     * @param icon       the icon of the entry
     * @param label      the label of the entry
     * @param visibleFor the entities that get this entry
     * @param handler    runs with the entity on display (required)
     * @return this
     */
    EntityDetailBuilder<T> destructiveMenuAction(VaadinIcon icon, String label, Predicate<T> visibleFor,
            Consumer<T> handler);

    /**
     * @return the responsive screen
     */
    Detail<T> build();

}
