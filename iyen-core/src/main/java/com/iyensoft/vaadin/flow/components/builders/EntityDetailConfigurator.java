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
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.iyensoft.vaadin.flow.components.EntityFormDefinition;
import com.iyensoft.vaadin.flow.components.EntityFormMode;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.internal.components.builders.EntityDetailPresentationTarget;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * Declarations of a complete, responsive master-detail screen. The master uses the {@link EntityListBuilder} for its
 * data, filters and search; this configurator declares how each master-pane row summarizes an entity, and the header,
 * hero, panels, tabs and actions the detail shows. The framework owns the phone flow (list, then a detail screen with
 * a back bar and the same tab bar), the desktop split, the statistic strip, the field cards and navigation by id.
 *
 * <p>
 * It is the {@link ComponentConfigurator} of the screen, so the host component can also be configured with the common
 * options ({@code id}, {@code visible}, style...); {@link EntityDetailBuilder} adds {@code build()}.
 * </p>
 *
 * @param <T> the entity type
 * @param <C> the concrete configurator type
 *
 * @since 12.0.1
 */
public interface EntityDetailConfigurator<T, C extends EntityDetailConfigurator<T, C>> extends ComponentConfigurator<C> {

    /**
     * How an entity is found from the route id.
     * @param lookup the lookup
     * @return this
     */
    C entityLookup(Function<String, Optional<T>> lookup);

    /**
     * Replaces the desktop master list by a lazy tree. Choosing an item of the tree shows it in the detail pane, so
     * the items of every level are of the entity type and the lookup must resolve the ids the source returns from
     * {@link MasterDetailConfigurator.HierarchicalDataSource#id(Object)}. The phone flow keeps the list.
     * @param source  the hierarchy
     * @param options presentation of the tree (label, trailing cell, expanded items, refresh signals)
     * @return this
     */
    C masterTree(MasterDetailConfigurator.HierarchicalDataSource<T> source,
            Consumer<MasterDetailConfigurator.TreeOptions<T>> options);

    /**
     * Content of each row in the desktop master pane. The list definition supplies its data, filters and search;
     * this detail definition owns how those records are summarized beside the selected item.
     * @param row creates the master-pane row for an entity
     * @return this
     */
    C masterRowContent(Function<T, EntityDetailBuilder.MasterRow> row);

    /**
     * Declares the master pane of this detail itself, so the detail needs no list declaration. The callback receives a
     * list declaration that is only a source of the pane: set its {@code rows}, {@code count}, {@code positionOf},
     * {@code filter} chips, {@code idOf} and {@code searchPrompt}. It is never shown as a screen of its own, and the
     * list screen keeps its own copy of these declarations.
     * @param master configures the rows, chips and identity of the pane
     * @return this
     */
    C masterList(Consumer<EntityListBuilder<T>> master);

    /**
     * Declares the detail pane in one place: the breadcrumb, header, hero, panels, tabs, actions and presentations of
     * the selected entity. The callback receives this declaration, so everything the detail shows is set inside it,
     * as the master pane is inside {@link #masterList(Consumer)}.
     * @param detail configures how the selected entity is shown
     * @return this
     */
    C detailContent(Consumer<C> detail);

    /**
     * Label above the desktop master pane and, unless overridden with {@link #backLinkLabel(String)}, the phone back link.
     * When omitted, the desktop pane has no heading and the phone back link uses the generic "Back" label.
     * @param title the master list label
     * @return this
     */
    C masterHeading(String title);

    /**
     * Lets the user collapse the desktop master pane with a button next to the master title, and expand it again
     * with a button shown while collapsed. No effect on phones.
     * @return this
     */
    C collapsibleMaster();

    /**
     * The entity shown when none is requested.
     * @param initial the supplier
     * @return this
     */
    C initialEntity(Supplier<Optional<T>> initial);

    /**
     * Desktop breadcrumb prefix; the entity title is appended.
     * @param labels the labels, outermost first
     * @return this
     */
    C breadcrumbPrefix(String... labels);

    /**
     * Desktop breadcrumb prefix with navigation: items that carry a route are links; the entity title is appended.
     * @param items the items, outermost first
     * @return this
     */
    C breadcrumbPrefix(BreadcrumbsItem... items);

    /**
     * Phone back label, e.g. the master list name. Without a back declaration, {@link #masterHeading(String)} supplies
     * the label, or the generic "Back" label is used. The destination comes from the route the list declared with
     * {@link EntityListConfigurator#route(Class)}.
     * @param label the label
     * @return this
     */
    C backLinkLabel(String label);

    /**
     * Phone back navigation to the list screen. Going back navigates to the list route, so the address bar and
     * the browser history follow.
     * @param label  the label of the list screen, e.g. "Customers"
     * @param target the list route class
     * @return this
     */
    C backLinkLabel(String label, Class<? extends Component> target);

    /**
     * Supplies host-owned route navigation, including query parameters, for an embedded detail's back link.
     * @param action runs when the back link is used
     * @return this
     */
    C backAction(Runnable action);

    /**
     * Shows the selected record without mounting a master list. Use for a dedicated detail route whose directory
     * is a separate screen; phone and desktop keep the same declared detail content.
     * @return this
     */
    C detailOnly();

    /**
     * Creates the entity header. The function is called for each entity shown and must return a fresh header.
     * The framework adds its breadcrumb and declared actions to the returned header. If omitted, the header is
     * derived from the entity bean.
     * @param header creates the header for an entity
     * @return this
     */
    C header(Function<T, MaterialHeader> header);

    /**
     * Cover media for an image-led record. On phones the cover leads, navigation overlays it, and the header
     * follows the tabs in the overview. Desktop retains its master/detail structure and shows the same media.
     * Content tabs on phones replace the cover with a compact presentation of that same header and navigation.
     * @param cover a fresh image, carousel or other media component for the current item
     * @return this
     */
    C coverMedia(Function<T, Component> cover);

    /**
     * Record action area at the end of the detail content on every screen size.
     * On phones it scrolls with the page; only the bottom navigation stays fixed.
     * Use a concise value/label and a real action, never an application-owned fixed layout.
     * @param footer fresh footer content for the current item
     * @return this
     */
    C detailFooter(Function<T, Component> footer);

    /**
     * Adds a hero strip created for the item on display. The complete {@link HeroStrip} component is supplied, so its
     * header, tags, cells, variants and other options are available. It appears on desktop and phone.
     * @param hero creates the hero strip for an item
     * @return this
     */
    C heroStrip(Function<T, HeroStrip> hero);

    /**
     * A titled panel that holds a component. It sits among the other panels in the
     * order declared and is rebuilt for each item shown. On a phone it is a grouped card (iOS) or a flat block
     * under an accent heading (Android). Use {@code Components.keyValueList()} for label/value rows.
     * <pre>{@code .panel("Orders", customer -> ordersGrid(customer))}</pre>
     * @param title   the panel title
     * @param content creates the component for an item
     * @return this
     */
    C panel(String title, Function<T, Component> content);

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
    C panel(String title, Function<T, Component> content, BiConsumer<T, DetailPanelConfigurator<?>> header);

    /**
     * Your own component below the sections, without a panel around it, e.g. a grid or a chart. It is rebuilt for
     * each item shown.
     * @param content creates the component for an item
     * @return this
     */
    C detailBody(Function<T, Component> content);

    /**
     * The order of what the detail shows below its header and tab bar (the overview, the first tab), as a sequence you
     * compose: the framework's blocks and your own components in any order. Without a layout the default order applies:
     * the hero, panels as declared, then {@link #detailBody(Function)}. Anything you leave out is
     * not shown. The header, the tiles and the tab bar stay where they are.
     * <pre>{@code
     * .detailLayout(l -> l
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
    C detailLayout(Consumer<EntityDetailBuilder.Layout<T>> layout);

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
    C tab(String label, Function<T, Component> content);

    /**
     * Like {@link #tab(String, Function)}, offered only for the entities where {@code visibleFor} is true. The
     * predicate may capture the current user's permission check.
     * @param label      the tab label
     * @param visibleFor the entities whose tab is shown
     * @param content    creates the tab component for an item
     * @return this
     */
    C tab(String label, Predicate<T> visibleFor, Function<T, Component> content);

    /**
     * The label of the first (overview) tab when tabs are declared with {@link #tab(String, Function)}; "Overview" by
     * default.
     * @param label the label
     * @return this
     */
    C overviewTabLabel(String label);

    /**
     * Registers the Edit action (primary desktop button and phone tile) driven by a shared
     * {@link EntityFormDefinition}. Few fields (below the definition's threshold, default 10) open an
     * {@link com.iyensoft.vaadin.flow.components.EntityFormSheet} over the detail, which refreshes after saving.
     * Otherwise the page declared with the definition's {@code pages(createView, editView)} opens. Override with
     * {@link #editFormMode}.
     * @param definition the form body (required)
     * @return this
     */
    C editFormDefinition(EntityFormDefinition<T> definition);

    /**
     * Forces the Edit form into a sheet or a page; {@code AUTO} (the default) decides from the field count.
     * @param mode the mode (required)
     * @return this
     */
    C editFormMode(EntityFormMode mode);

    /** The presentation of an action beyond the standard desktop header button. */
    enum ActionType {
        /** A prominent desktop header button. */
        PRIMARY,
        /** A coloured button in the detail header and the phone action row. */
        DECISION,
        /**
         * An entry in the header's overflow menu. On phones it follows the other actions in the top bar's "more"
         * menu. After it runs, the entity is read again with {@link EntityDetailConfigurator#entityLookup(Function)}.
         */
        MENU,
        /** A hard-to-undo menu entry, shown in the error colour. */
        DESTRUCTIVE_MENU
    }

    /**
     * Adds a standard desktop header button.
     * @param label   the label
     * @param icon    the icon
     * @param handler the handler (required)
     * @return this
     */
    C action(String label, LucideIcon icon, Consumer<T> handler);

    /**
     * Like {@link #action(String, LucideIcon, Consumer)}, offered only for entities where {@code visibleFor} is true.
     * @param label      the label
     * @param icon       the icon
     * @param visibleFor the entities whose action is shown
     * @param handler    the handler (required)
     * @return this
     */
    C action(String label, LucideIcon icon, Predicate<T> visibleFor, Consumer<T> handler);

    /**
     * Adds an action with a non-standard presentation. For a decision, use an overload that also accepts its tone.
     * @param type    the presentation type (required)
     * @param label   the label
     * @param icon    the icon
     * @param handler the handler (required)
     * @return this
     * @throws IllegalArgumentException if {@code type} is {@link ActionType#DECISION}
     */
    C action(ActionType type, String label, LucideIcon icon, Consumer<T> handler);

    /**
     * Like {@link #action(ActionType, String, LucideIcon, Consumer)}, offered only for entities where
     * {@code visibleFor} is true.
     * @param type       the presentation type (required)
     * @param label      the label
     * @param icon       the icon
     * @param visibleFor the entities whose action is shown
     * @param handler    the handler (required)
     * @return this
     * @throws IllegalArgumentException if {@code type} is {@link ActionType#DECISION}
     */
    C action(ActionType type, String label, LucideIcon icon, Predicate<T> visibleFor, Consumer<T> handler);

    /**
     * Adds a decision button such as Accept or Reject. On a phone it is a coloured button in the action row at the
     * end of the scrollable content; on desktop it is a coloured button in the header. Declare at most two.
     * <pre>{@code .action(ActionType.DECISION, "Reject", LucideIcon.X, AccentColor.ERROR,
     *         order -> service.reject(order))}</pre>
     * @param type    must be {@link ActionType#DECISION}
     * @param label   the label
     * @param icon    the icon
     * @param tone    the colour: SUCCESS, ERROR, WARNING or INFO; null is the accent colour
     * @param handler the handler (required)
     * @return this
     * @throws IllegalArgumentException if {@code type} is not {@link ActionType#DECISION}
     */
    C action(ActionType type, String label, LucideIcon icon, AccentColor tone, Consumer<T> handler);

    /**
     * Like {@link #action(ActionType, String, LucideIcon, AccentColor, Consumer)}, offered only for entities where
     * {@code visibleFor} is true.
     * @param type       must be {@link ActionType#DECISION}
     * @param label      the label
     * @param icon       the icon
     * @param tone       the colour
     * @param visibleFor the entities whose decision is shown
     * @param handler    the handler (required)
     * @return this
     * @throws IllegalArgumentException if {@code type} is not {@link ActionType#DECISION}
     */
    C action(ActionType type, String label, LucideIcon icon, AccentColor tone, Predicate<T> visibleFor,
            Consumer<T> handler);

    /**
     * Applies the options of one device's presentation.
     * @param presentation the presentation
     * @return this
     */
    default C on(DetailPresentation<T> presentation) {
        presentation.applyTo((EntityDetailPresentationTarget<T>) this);
        return (C) this;
    }

}
