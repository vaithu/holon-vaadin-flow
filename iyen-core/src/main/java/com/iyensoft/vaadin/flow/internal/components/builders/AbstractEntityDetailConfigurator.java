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
package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.Layout;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;
import com.iyensoft.vaadin.flow.components.EntityFormDefinition;
import com.iyensoft.vaadin.flow.components.EntityFormMode;
import com.iyensoft.vaadin.flow.components.EntityFormSheet;
import com.iyensoft.vaadin.flow.components.HeroStrip;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.components.builders.DetailPanelConfigurator;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailConfigurator;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.MasterDetailConfigurator;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.vaadin.flow.component.html.Div;
import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * Base {@link EntityDetailConfigurator} implementation: it records the declaration of the detail screen, which a
 * concrete builder renders into the {@link Div} it configures.
 *
 * @param <T> the entity type
 * @param <C> the concrete configurator type
 */
public abstract class AbstractEntityDetailConfigurator<T, C extends EntityDetailConfigurator<T, C>>
        extends AbstractComponentConfigurator<Div, C> implements EntityDetailConfigurator<T, C> {

    /** A tab that shows the caller's own component for the current item. */
    protected record ContentTab<E>(String label, Predicate<E> visibleFor, Function<E, Component> content) {
    }

    /** A titled panel with a component created for the item on display. */
    protected record Panel<E>(String title, Function<E, Component> content,
            BiConsumer<E, DetailPanelConfigurator<?>> header) {
    }

    protected record Tile<E>(LucideIcon icon, String label, Predicate<E> visibleFor, Consumer<E> handler) {
    }

    protected record Decision<E>(String label, LucideIcon icon, AccentColor tone, Predicate<E> visibleFor,
            Consumer<E> handler) {
    }

    protected record Action<E>(String label, LucideIcon icon, boolean primary, boolean iconOnly,
            Predicate<E> visibleFor, Consumer<E> handler) {
    }

    /** One entry of the header's ellipsis menu: {@code visibleFor} is null when it applies to every item. */
    protected record MenuAction<E>(LucideIcon icon, String label, Predicate<E> visibleFor, boolean destructive,
            Consumer<E> handler) {
    }

    /** One block of a composed overview: a framework block (by kind and title) or a block of the caller. */
    protected record LayoutItem<E>(String kind, String title, Function<E, Component> custom) {
    }

    protected final EntityListBuilder<T> list;
    protected Function<T, EntityDetailBuilder.MasterRow> masterRow;
    protected String masterTitle;
    protected MasterDetailConfigurator.HierarchicalDataSource<T> treeSource;
    protected Consumer<MasterDetailConfigurator.TreeOptions<T>> treeOptions;
    protected Function<T, MaterialHeader> header;
    protected Function<T, Component> cover;
    protected Function<T, Component> footer;
    protected Function<T, HeroStrip> hero;
    protected final List<Panel<T>> panels = new ArrayList<>();
    protected Function<T, Component> contentFn;
    protected List<LayoutItem<T>> layoutItems;
    protected final List<ContentTab<T>> contentTabs = new ArrayList<>();
    protected String overviewLabel = UIUtils.translate("Overview", "entity_detail.overview");
    protected final List<Tile<T>> tiles = new ArrayList<>();
    protected final List<Action<T>> actions = new ArrayList<>();
    protected EntityFormMode formMode = EntityFormMode.AUTO;
    protected Runnable refreshHook = () -> {
    };
    protected final List<Decision<T>> decisions = new ArrayList<>();
    protected final List<MenuAction<T>> menuActions = new ArrayList<>();
    protected Function<String, Optional<T>> lookup = id -> Optional.empty();
    protected Supplier<Optional<T>> initial = Optional::empty;
    protected List<Crumb> breadcrumb = List.of();
    protected String backLabel;
    protected Class<? extends Component> backTarget;
    protected Runnable backAction;
    protected boolean standalone;
    protected boolean collapsibleMaster;
    protected Function<T, String> title;
    protected Function<T, String> subtitle;

    protected final boolean ownMaster;

    protected AbstractEntityDetailConfigurator(EntityListBuilder<T> list) {
        super(new Div());
        this.list = Objects.requireNonNull(list, "list must not be null");
        this.ownMaster = false;
    }

    protected AbstractEntityDetailConfigurator(Class<T> beanType) {
        super(new Div());
        this.list = EntityListBuilder.create(Objects.requireNonNull(beanType, "beanType must not be null"));
        this.ownMaster = true;
    }

    @Override
    public C masterList(Consumer<EntityListBuilder<T>> master) {
        Objects.requireNonNull(master, "master must not be null").accept(list);
        if (list.masterRowFactory() != null) {
            this.masterRow = list.masterRowFactory();
        }
        if (list.masterPaneTitle() != null) {
            this.masterTitle = list.masterPaneTitle();
        }
        return getConfigurator();
    }

    @Override
    public C detailContent(Consumer<C> detail) {
        Objects.requireNonNull(detail, "detail must not be null").accept(getConfigurator());
        return getConfigurator();
    }

    @Override
    public C detailOnly() {
        standalone = true;
        return getConfigurator();
    }

    @Override
    public C entityLookup(Function<String, Optional<T>> lookup) {
        this.lookup = Objects.requireNonNull(lookup);
        return getConfigurator();
    }

    @Override
    public C masterTree(MasterDetailConfigurator.HierarchicalDataSource<T> source,
            Consumer<MasterDetailConfigurator.TreeOptions<T>> options) {
        this.treeSource = Objects.requireNonNull(source);
        this.treeOptions = Objects.requireNonNull(options);
        return getConfigurator();
    }

    @Override
    public C masterRowContent(Function<T, EntityDetailBuilder.MasterRow> row) {
        this.masterRow = Objects.requireNonNull(row);
        return getConfigurator();
    }

    @Override
    public C masterHeading(String title) {
        this.masterTitle = Objects.requireNonNull(title);
        return getConfigurator();
    }

    @Override
    public C collapsibleMaster() {
        this.collapsibleMaster = true;
        return getConfigurator();
    }

    @Override
    public C initialEntity(Supplier<Optional<T>> initial) {
        this.initial = Objects.requireNonNull(initial);
        return getConfigurator();
    }

    @Override
    public C breadcrumbPrefix(String... labels) {
        this.breadcrumb = Crumb.of(labels);
        return getConfigurator();
    }

    @Override
    public C breadcrumbPrefix(BreadcrumbsItem... items) {
        this.breadcrumb = Crumb.of(items);
        return getConfigurator();
    }

    @Override
    public C backLinkLabel(String label) {
        this.backLabel = label;
        return getConfigurator();
    }

    @Override
    public C backLinkLabel(String label, Class<? extends Component> target) {
        this.backLabel = label;
        this.backTarget = target;
        return getConfigurator();
    }

    @Override
    public C backAction(Runnable action) {
        this.backAction = Objects.requireNonNull(action);
        return getConfigurator();
    }

    @Override
    public C header(Function<T, MaterialHeader> header) {
        this.header = Objects.requireNonNull(header);
        return getConfigurator();
    }

    @Override
    public C coverMedia(Function<T, Component> cover) {
        this.cover = Objects.requireNonNull(cover);
        return getConfigurator();
    }

    @Override
    public C detailFooter(Function<T, Component> footer) {
        this.footer = Objects.requireNonNull(footer);
        return getConfigurator();
    }

    @Override
    public C heroStrip(Function<T, HeroStrip> hero) {
        this.hero = Objects.requireNonNull(hero);
        return getConfigurator();
    }

    @Override
    public C panel(String title, Function<T, Component> content) {
        panels.add(new Panel<>(Objects.requireNonNull(title), Objects.requireNonNull(content), null));
        return getConfigurator();
    }

    @Override
    public C panel(String title, Function<T, Component> content, BiConsumer<T, DetailPanelConfigurator<?>> header) {
        panels.add(new Panel<>(Objects.requireNonNull(title), Objects.requireNonNull(content),
                Objects.requireNonNull(header)));
        return getConfigurator();
    }

    @Override
    public C tab(String label, Function<T, Component> content) {
        return tab(label, item -> true, content);
    }

    @Override
    public C tab(String label, Predicate<T> visibleFor, Function<T, Component> content) {
        contentTabs.add(new ContentTab<>(Objects.requireNonNull(label), Objects.requireNonNull(visibleFor),
                Objects.requireNonNull(content)));
        return getConfigurator();
    }

    @Override
    public C overviewTabLabel(String label) {
        this.overviewLabel = Objects.requireNonNull(label);
        return getConfigurator();
    }

    @Override
    public C detailBody(Function<T, Component> content) {
        this.contentFn = content;
        return getConfigurator();
    }

    @Override
    public C detailLayout(Consumer<EntityDetailBuilder.Layout<T>> layout) {
        List<LayoutItem<T>> items = new ArrayList<>();
        layout.accept(new EntityDetailBuilder.Layout<>() {
            @Override
            public EntityDetailBuilder.Layout<T> hero() {
                items.add(new LayoutItem<>("hero", null, null));
                return this;
            }

            @Override
            public EntityDetailBuilder.Layout<T> panel(String title) {
                items.add(new LayoutItem<>("panel", title, null));
                return this;
            }

            @Override
            public EntityDetailBuilder.Layout<T> panels() {
                items.add(new LayoutItem<>("panels", null, null));
                return this;
            }

            @Override
            public EntityDetailBuilder.Layout<T> content() {
                items.add(new LayoutItem<>("content", null, null));
                return this;
            }

            @Override
            public EntityDetailBuilder.Layout<T> add(Function<T, Component> block) {
                items.add(new LayoutItem<>("custom", null, block));
                return this;
            }
        });
        this.layoutItems = items;
        return getConfigurator();
    }

    @Override
    public C action(String label, LucideIcon icon, Consumer<T> handler) {
        return addHeaderAction(label, icon, false, item -> true, handler);
    }

    @Override
    public C action(String label, LucideIcon icon, Predicate<T> visibleFor, Consumer<T> handler) {
        return addHeaderAction(label, icon, false, visibleFor, handler);
    }

    @Override
    public C action(ActionType type, String label, LucideIcon icon, Consumer<T> handler) {
        if (Objects.requireNonNull(type, "type must not be null") == ActionType.DECISION) {
            throw new IllegalArgumentException("A decision action needs a tone");
        }
        return addDeclaredAction(type, label, icon, null, item -> true, handler);
    }

    @Override
    public C action(ActionType type, String label, LucideIcon icon, Predicate<T> visibleFor, Consumer<T> handler) {
        if (Objects.requireNonNull(type, "type must not be null") == ActionType.DECISION) {
            throw new IllegalArgumentException("A decision action needs a tone");
        }
        return addDeclaredAction(type, label, icon, null, visibleFor, handler);
    }

    @Override
    public C action(ActionType type, String label, LucideIcon icon, AccentColor tone, Consumer<T> handler) {
        requireDecisionType(type);
        return addDeclaredAction(type, label, icon, tone, item -> true, handler);
    }

    @Override
    public C action(ActionType type, String label, LucideIcon icon, AccentColor tone, Predicate<T> visibleFor,
            Consumer<T> handler) {
        requireDecisionType(type);
        return addDeclaredAction(type, label, icon, tone, visibleFor, handler);
    }

    private C addHeaderAction(String label, LucideIcon icon, boolean primary, Predicate<T> visibleFor,
            Consumer<T> handler) {
        actions.add(new Action<>(Objects.requireNonNull(label), Objects.requireNonNull(icon), primary, false,
                Objects.requireNonNull(visibleFor),
                Objects.requireNonNull(handler, "An action needs a handler: " + label)));
        return getConfigurator();
    }

    private C addDeclaredAction(ActionType type, String label, LucideIcon icon, AccentColor tone,
            Predicate<T> visibleFor, Consumer<T> handler) {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(icon, "icon must not be null");
        Objects.requireNonNull(visibleFor, "visibleFor must not be null");
        Objects.requireNonNull(handler, "An action needs a handler: " + label);
        switch (type) {
        case PRIMARY -> addHeaderAction(label, icon, true, visibleFor, handler);
        case DECISION -> decisions.add(new Decision<>(label, icon, tone, visibleFor, handler));
        case MENU -> addMenuAction(icon, label, visibleFor, false, handler);
        case DESTRUCTIVE_MENU -> addMenuAction(icon, label, visibleFor, true, handler);
        }
        return getConfigurator();
    }

    private static void requireDecisionType(ActionType type) {
        if (Objects.requireNonNull(type, "type must not be null") != ActionType.DECISION) {
            throw new IllegalArgumentException("A tone is only supported for decision actions");
        }
    }

    @Override
    public C editFormDefinition(EntityFormDefinition<T> definition) {
        Objects.requireNonNull(definition, "definition must not be null");
        String label = UIUtils.translate("Edit", "entity_detail.edit");
        Consumer<T> handler = item -> openEditForm(definition, item);
        if (!definition.mayEdit()) {
            return getConfigurator();
        }
        action(ActionType.PRIMARY, label, LucideIcon.EDIT, item -> definition.mayEdit(), handler);
        addTile(LucideIcon.EDIT, label, item -> definition.mayEdit(), handler);
        return getConfigurator();
    }

    @Override
    public C editFormMode(EntityFormMode mode) {
        this.formMode = Objects.requireNonNull(mode, "mode must not be null");
        return getConfigurator();
    }

    protected void addTile(LucideIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler) {
        tiles.add(new Tile<>(Objects.requireNonNull(icon), Objects.requireNonNull(label),
                Objects.requireNonNull(visibleFor),
                Objects.requireNonNull(handler, "A tile needs a handler: " + label)));
    }

    protected void addIconAction(LucideIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler) {
        actions.add(new Action<>(Objects.requireNonNull(label), Objects.requireNonNull(icon), false, true,
                Objects.requireNonNull(visibleFor),
                Objects.requireNonNull(handler, "An action needs a handler: " + label)));
    }

    private C addMenuAction(LucideIcon icon, String label, Predicate<T> visibleFor, boolean destructive,
            Consumer<T> handler) {
        menuActions.add(new MenuAction<>(icon, Objects.requireNonNull(label, "label must not be null"), visibleFor,
                destructive, Objects.requireNonNull(handler, "An action needs a handler: " + label)));
        return getConfigurator();
    }

    private void openEditForm(EntityFormDefinition<T> definition, T item) {
        if (definition.resolve(formMode) == EntityFormMode.SHEET) {
            EntityFormSheet.edit(definition, reloadItem(item)).onSaved(() -> refreshHook.run()).open();
        } else {
            EntityFormView.navigateToEdit(definition, String.valueOf(list.identityExtractor().apply(item)));
        }
    }

    private T reloadItem(T item) {
        return lookup.apply(String.valueOf(list.identityExtractor().apply(item))).orElse(item);
    }

}
