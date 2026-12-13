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

import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder;
import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.iyensoft.vaadin.flow.components.*;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.MasterDetailConfigurator;
import com.iyensoft.vaadin.flow.components.builders.MobileTabBarBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridSortOrder;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.virtuallist.VirtualList;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.provider.Query;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.server.VaadinSession;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Default {@link EntityListBuilder} implementation.
 *
 * @param <T> the entity type
 * @since 12.0.1
 */
public class DefaultEntityListBuilder<T> implements EntityListBuilder<T> {

    static final String STYLESHEET = "entity-list.css";

    /**
     * TEMP-MEASURE: skips a region when the request carries shellSkip=part[,part].
     */
    private static boolean skip(String part) {
        var request = com.vaadin.flow.server.VaadinService.getCurrentRequest();
        String v = request == null ? null : request.getParameter("shellSkip");
        return v != null && java.util.Arrays.asList(v.split(",")).contains(part);
    }

    private static final int MASTER_LIMIT = 100;

    private final Class<T> beanType;
    private final DataSource<T> source;
    private final Map<String, QueryFilter> filters = new LinkedHashMap<>();
    private final Map<String, String> headers = new LinkedHashMap<>();
    private String title = "";
    private Function<Long, MaterialHeader> header;
    private Supplier<Component> stats;
    private Supplier<Component> phoneStats;
    private Supplier<Component> top;
    private List<LayoutItem> layoutItems;

    /**
     * One block of a composed layout: a framework part, or a component of the caller.
     */
    private record LayoutItem(String part, Supplier<Component> custom) {
    }

    private Function<T, Component> phoneComponent;
    private Function<T, MediaRow> mediaRow;
    private MediaPresentation mediaPresentation;
    private String resultLabel;
    private final Map<String, com.holonplatform.core.query.QuerySort> sortOptions = new LinkedHashMap<>();
    private String[] columns = new String[0];
    private Consumer<List<? extends Grid.Column<T>>> columnStyler;
    private Consumer<ListingBundleBuilder<T>> table;
    private String searchPrompt = UIUtils.translate("Search…", "entity_list.search_prompt");
    private boolean advancedFilters = true;
    private String phoneSearchPrompt;
    private Consumer<Supplier<ListFilter>> filterReceiver;
    private int pageSize = 10;
    private int phoneLimit = 200;
    private Function<T, PhoneRow> phoneRow;
    private Function<T, MasterRow> masterRow;
    private Consumer<MobileTabBarBuilder> tabs;
    private Consumer<T> onOpen;
    private String createLabel;
    private Runnable onCreate;
    private Runnable refreshHook = () -> {
    };
    private Class<? extends Component> listRoute;
    private final List<RowActionSpec<T>> rowActions = new ArrayList<>();

    /**
     * One entry of the actions column: {@code visibleFor} is null when the entry applies to every row.
     */
    private record RowActionSpec<E>(VaadinIcon icon, String label, Predicate<E> visibleFor, boolean destructive,
                                    Consumer<E> handler) {
    }

    private final List<BulkActionSpec<T>> bulkActions = new ArrayList<>();

    /**
     * One button of the toolbar that acts on the ticked rows: {@code appliesTo} is null when it fits every row.
     */
    private record BulkActionSpec<E>(VaadinIcon icon, String label, boolean destructive, Predicate<E> appliesTo,
                                     Consumer<List<E>> handler, String permission) {
    }

    private com.iyensoft.vaadin.flow.components.AccessPolicy policy;
    private String accessPermission;
    private String accessDetail;
    private Function<Throwable, String> errorDetail;

    private static final Function<Object, Object> IDENTITY = Function.identity();
    private Function<T, ?> id = (Function<T, ?>) IDENTITY;

    public DefaultEntityListBuilder(Class<T> beanType, DataSource<T> source) {
        this.beanType = Objects.requireNonNull(beanType, "beanType must not be null");
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    @Override
    public EntityListBuilder<T> title(String title) {
        this.title = Objects.requireNonNull(title);
        return this;
    }

    @Override
    public EntityListBuilder<T> header(Function<Long, MaterialHeader> header) {
        this.header = Objects.requireNonNull(header, "header must not be null");
        return this;
    }

    @Override
    public EntityListBuilder<T> filter(String label, QueryFilter filter) {
        filters.put(Objects.requireNonNull(label), filter);
        return this;
    }

    @Override
    public EntityListBuilder<T> stats(Supplier<Component> stats) {
        this.stats = stats;
        this.phoneStats = null;
        return this;
    }

    @Override
    public EntityListBuilder<T> stats(Supplier<Component> desktopStats, Supplier<Component> phoneStats) {
        this.stats = Objects.requireNonNull(desktopStats);
        this.phoneStats = Objects.requireNonNull(phoneStats);
        return this;
    }

    @Override
    public EntityListBuilder<T> top(Supplier<Component> top) {
        this.top = top;
        return this;
    }

    @Override
    public EntityListBuilder<T> layout(Consumer<Layout> layout) {
        List<LayoutItem> items = new ArrayList<>();
        layout.accept(new Layout() {
            private Layout part(String name) {
                items.add(new LayoutItem(name, null));
                return this;
            }

            @Override
            public Layout title() {
                return part("title");
            }

            @Override
            public Layout search() {
                return part("search");
            }

            @Override
            public Layout filters() {
                return part("filters");
            }

            @Override
            public Layout caption() {
                return part("caption");
            }

            @Override
            public Layout stats() {
                return part("stats");
            }

            @Override
            public Layout rows() {
                return part("rows");
            }

            @Override
            public Layout add(Supplier<Component> component) {
                items.add(new LayoutItem(null, component));
                return this;
            }
        });
        this.layoutItems = items;
        return this;
    }

    @Override
    public EntityListBuilder<T> phoneComponent(Function<T, Component> row) {
        this.mediaRow = null;
        this.mediaPresentation = null;
        this.phoneComponent = row;
        return this;
    }

    @Override
    public EntityListBuilder<T> resultLabel(String label) {
        this.resultLabel = Objects.requireNonNull(label);
        return this;
    }

    @Override
    public EntityListBuilder<T> sortOption(String label, com.holonplatform.core.query.QuerySort sort) {
        sortOptions.put(Objects.requireNonNull(label), sort);
        return this;
    }

    @Override
    public EntityListBuilder<T> columns(String... propertyNames) {
        this.columns = propertyNames;
        return this;
    }

    @Override
    public EntityListBuilder<T> columns(List<? extends PathProperty<?>> properties) {
        this.columns = Objects.requireNonNull(properties, "properties must not be null").stream()
                .map(PathProperty::relativeName).toArray(String[]::new);
        return this;
    }

    @Override
    public EntityListBuilder<T> columnHeader(String propertyName, String header) {
        headers.put(propertyName, header);
        return this;
    }

    @Override
    public EntityListBuilder<T> columnStyler(Consumer<List<? extends Grid.Column<T>>> styler) {
        this.columnStyler = styler;
        return this;
    }

    @Override
    public EntityListBuilder<T> listing(Consumer<ListingBundleBuilder<T>> customizer) {
        this.table = customizer;
        return this;
    }

    @Override
    public EntityListBuilder<T> searchPrompt(String prompt) {
        this.searchPrompt = prompt;
        return this;
    }

    @Override
    public EntityListBuilder<T> advancedFilters(boolean enabled) {
        this.advancedFilters = enabled;
        return this;
    }

    @Override
    public EntityListBuilder<T> pageSize(int size) {
        this.pageSize = size;
        return this;
    }

    @Override
    public EntityListBuilder<T> phoneRow(Function<T, PhoneRow> row) {
        this.phoneRow = row;
        return this;
    }

    @Override
    public EntityListBuilder<T> mediaRows(Function<T, MediaRow> row, MediaPresentation presentation) {
        this.mediaRow = Objects.requireNonNull(row);
        this.mediaPresentation = Objects.requireNonNull(presentation);
        this.phoneComponent = this::mediaCard;
        return this;
    }

    private Component mediaCard(T item) {
        MediaRow row = Objects.requireNonNull(mediaRow.apply(item));
        Component media;
        if (row.initials() != null) {
            media = Components.avatar(row.title()).abbreviation(row.initials()).build();
        } else {
            var image = new com.vaadin.flow.component.html.Image(row.image(), row.title());
            image.getElement().setAttribute("loading", "lazy");
            image.getElement().setAttribute("decoding", "async");
            media = image;
        }
        var card = Components.card().width("100%")
                .title(Components.span().text(row.title()));
        if (onOpen != null) {
            var chevron = VaadinIcon.ANGLE_RIGHT.create();
            chevron.addClassName("entity-media-card__open");
            chevron.getElement().setAttribute("aria-hidden", "true");
            card.headerSuffix(chevron);
        }
        Span subtitle = new Span(row.subtitle() == null ? "" : row.subtitle());
        Div metadata = new Div(subtitle);
        metadata.addClassName("entity-media-card__metadata");
        if (mediaPresentation == MediaPresentation.COVER) {
            card.subtitle(subtitle).media(media)
                    .withThemeVariants(com.vaadin.flow.component.card.CardVariant.COVER_MEDIA);
        } else {
            card.headerPrefix(media);
        }
        if (row.status() != null && !row.status().isBlank()) {
            var status = Components.statusBadge(row.status(), switch (row.statusTone() == null ? "" : row.statusTone().name()) {
                case "SUCCESS" -> com.iyensoft.vaadin.flow.components.StatusBadge.Variant.SUCCESS;
                case "WARNING" -> com.iyensoft.vaadin.flow.components.StatusBadge.Variant.WARNING;
                case "ERROR" -> com.iyensoft.vaadin.flow.components.StatusBadge.Variant.DANGER;
                case "INFO" -> com.iyensoft.vaadin.flow.components.StatusBadge.Variant.INFO;
                default -> com.iyensoft.vaadin.flow.components.StatusBadge.Variant.DEFAULT;
            });
            if (mediaPresentation == MediaPresentation.COVER) {
                card.add(status);
            } else {
                metadata.add(status);
            }
        }
        Div metrics = new Div();
        metrics.addClassName("entity-media-card__metrics");
        for (MediaMetric metric : row.metrics()) {
            Span label = new Span(metric.label());
            label.addClassName("entity-media-card__label");
            Span value = new Span(metric.value());
            value.addClassName("entity-media-card__value");
            if (metric.tone() != null) {
                value.addClassName("entity-media-card__value--" + metric.tone().name().toLowerCase(java.util.Locale.ROOT));
            }
            Div fact = new Div(label, value);
            fact.addClassName("entity-media-card__metric");
            metrics.add(fact);
        }
        metrics.getStyle().set("--entity-media-columns", String.valueOf(Math.min(3, row.metrics().size())));
        if (mediaPresentation == MediaPresentation.THUMBNAIL) {
            Div summary = new Div(metadata);
            summary.addClassName("entity-media-card__summary");
            if (!row.metrics().isEmpty()) {
                summary.add(metrics);
            }
            card.subtitle(summary);
        } else if (!row.metrics().isEmpty()) {
            card.withFooter(metrics);
        }
        Component component = card.build();
        component.addClassNames("entity-media-card", "entity-media-card--" + mediaPresentation.name().toLowerCase(java.util.Locale.ROOT));
        return component;
    }

    @Override
    public EntityListBuilder<T> masterRow(Function<T, MasterRow> row) {
        this.masterRow = row;
        return this;
    }

    @Override
    public EntityListBuilder<T> phoneSearchPrompt(String prompt) {
        this.phoneSearchPrompt = prompt;
        return this;
    }

    @Override
    public EntityListBuilder<T> currentFilter(Consumer<Supplier<ListFilter>> receiver) {
        this.filterReceiver = receiver;
        return this;
    }

    @Override
    public EntityListBuilder<T> phoneLimit(int max) {
        this.phoneLimit = max;
        return this;
    }

    @Override
    public EntityListBuilder<T> tabBar(Consumer<MobileTabBarBuilder> tabs) {
        this.tabs = tabs;
        return this;
    }

    @Override
    public EntityListBuilder<T> onOpen(Consumer<T> onOpen) {
        this.onOpen = onOpen;
        return this;
    }

    @Override
    public EntityListBuilder<T> onCreate(String label, Runnable onCreate) {
        this.createLabel = label;
        this.onCreate = onCreate;
        return this;
    }

    @Override
    public EntityListBuilder<T> route(Class<? extends Component> listView) {
        this.listRoute = Objects.requireNonNull(listView);
        return this;
    }

    @Override
    public EntityListBuilder<T> detail(Class<? extends Component> detailView) {
        Objects.requireNonNull(detailView);
        // the identity is read when a row is opened, after the bean has been inspected for its key
        this.onOpen = item -> UI.getCurrent().navigate(RouteConfiguration.forSessionScope().getUrl(detailView),
                                                       QueryParameters.simple(Map.of("id", String.valueOf(id.apply(item)))));
        return this;
    }

    @Override
    public EntityListBuilder<T> create(String label, Class<? extends Component> formView) {
        Objects.requireNonNull(formView);
        return onCreate(label, () -> UI.getCurrent().navigate(formView));
    }

    @Override
    public EntityListBuilder<T> create(String label, com.iyensoft.vaadin.flow.components.EntityFormDefinition<?> definition) {
        return create(label, definition, com.iyensoft.vaadin.flow.components.EntityFormMode.AUTO);
    }

    @Override
    public EntityListBuilder<T> create(String label, com.iyensoft.vaadin.flow.components.EntityFormDefinition<?> definition,
                                       com.iyensoft.vaadin.flow.components.EntityFormMode mode) {
        Objects.requireNonNull(definition, "definition must not be null");
        Objects.requireNonNull(mode, "mode must not be null");
        if (!definition.mayCreate()) {
            return this;
        }
        return onCreate(label, () -> {
            if (!definition.mayCreate()) {
                return;
            }
            if (definition.resolve(mode) == com.iyensoft.vaadin.flow.components.EntityFormMode.SHEET) {
                com.iyensoft.vaadin.flow.components.EntityFormSheet.create(definition)
                        .onSaved(() -> refreshHook.run()).open();
            } else {
                com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView.navigateToCreate(definition);
            }
        });
    }

    @Override
    public EntityListBuilder<T> rowAction(VaadinIcon icon, String label, Consumer<T> handler) {
        return addRowAction(icon, label, null, false, handler);
    }

    @Override
    public EntityListBuilder<T> rowAction(VaadinIcon icon, String label, Predicate<T> visibleFor,
                                          Consumer<T> handler) {
        return addRowAction(icon, label, Objects.requireNonNull(visibleFor, "visibleFor must not be null"), false,
                            handler);
    }

    @Override
    public EntityListBuilder<T> destructiveRowAction(VaadinIcon icon, String label, Consumer<T> handler) {
        return addRowAction(icon, label, null, true, handler);
    }

    @Override
    public EntityListBuilder<T> destructiveRowAction(VaadinIcon icon, String label, Predicate<T> visibleFor,
                                                     Consumer<T> handler) {
        return addRowAction(icon, label, Objects.requireNonNull(visibleFor, "visibleFor must not be null"), true,
                            handler);
    }

    @Override
    public EntityListBuilder<T> bulkAction(VaadinIcon icon, String label, Consumer<List<T>> handler) {
        return addBulkAction(icon, label, false, null, handler);
    }

    @Override
    public EntityListBuilder<T> destructiveBulkAction(VaadinIcon icon, String label, Consumer<List<T>> handler) {
        return addBulkAction(icon, label, true, null, handler);
    }

    @Override
    public EntityListBuilder<T> bulkAction(VaadinIcon icon, String label, Predicate<T> appliesTo,
                                           Consumer<List<T>> handler) {
        return addBulkAction(icon, label, false, Objects.requireNonNull(appliesTo, "appliesTo must not be null"),
                             handler);
    }

    @Override
    public EntityListBuilder<T> destructiveBulkAction(VaadinIcon icon, String label, Predicate<T> appliesTo,
                                                      Consumer<List<T>> handler) {
        return addBulkAction(icon, label, true, Objects.requireNonNull(appliesTo, "appliesTo must not be null"),
                             handler);
    }

    private EntityListBuilder<T> addBulkAction(VaadinIcon icon, String label, boolean destructive,
                                               Predicate<T> appliesTo, Consumer<List<T>> handler) {
        bulkActions.add(new BulkActionSpec<>(icon, Objects.requireNonNull(label, "label must not be null"),
                                             destructive, appliesTo, Objects.requireNonNull(handler, "An action needs a handler: " + label), null));
        return this;
    }

    @Override
    public EntityListBuilder<T> permissions(Predicate<String> permitted) {
        this.policy = com.iyensoft.vaadin.flow.components.AccessPolicy.of(permitted);
        return this;
    }

    private com.iyensoft.vaadin.flow.components.AccessPolicy policy() {
        return policy != null ? policy : com.iyensoft.vaadin.flow.components.AccessPolicy.current();
    }

    @Override
    public EntityListBuilder<T> requires(String permission) {
        Objects.requireNonNull(permission, "permission must not be null");
        if (bulkActions.isEmpty()) {
            throw new IllegalStateException("requires(...) follows a bulkAction(...)");
        }
        int last = bulkActions.size() - 1;
        BulkActionSpec<T> a = bulkActions.get(last);
        bulkActions.set(last, new BulkActionSpec<>(a.icon(), a.label(), a.destructive(), a.appliesTo(), a.handler(),
                                                   permission));
        return this;
    }

    @Override
    public boolean screenPermitted() {
        return accessPermission == null || policy().permits(accessPermission);
    }

    @Override
    public String screenAccessDetail() {
        return accessDetail;
    }

    @Override
    public EntityListBuilder<T> accessRequires(String permission, String detail) {
        this.accessPermission = Objects.requireNonNull(permission, "permission must not be null");
        this.accessDetail = detail;
        return this;
    }

    @Override
    public EntityListBuilder<T> errorDetail(Function<Throwable, String> detail) {
        this.errorDetail = Objects.requireNonNull(detail, "detail must not be null");
        return this;
    }

    private EntityListBuilder<T> addRowAction(VaadinIcon icon, String label, Predicate<T> visibleFor,
                                              boolean destructive, Consumer<T> handler) {
        rowActions.add(new RowActionSpec<>(icon, Objects.requireNonNull(label, "label must not be null"), visibleFor,
                                           destructive, Objects.requireNonNull(handler, "An action needs a handler: " + label)));
        return this;
    }

    @Override
    public String screenTitle() {
        return title;
    }

    @Override
    public Class<? extends Component> listRoute() {
        return listRoute;
    }

    @Override
    public EntityListBuilder<T> idOf(Function<T, ?> id) {
        this.id = Objects.requireNonNull(id);
        return this;
    }

    @Override
    public Consumer<MobileTabBarBuilder> tabBarConfigurer() {
        return tabs;
    }

    @Override
    public Class<T> beanType() {
        return beanType;
    }

    @Override
    public Function<T, ?> identity() {
        return id;
    }

    @Override
    public void master(MasterDetailConfigurator.MasterOptions<T> master) {
        ensureFilters();
        master.materialHeader(header -> header.variant(MaterialHeader.Variant.SMALL).headline(title));
        if (filters.size() > 1) {
            master.chips(chips -> {
                filters.forEach((label, filter) -> {
                    if (filter == null) {
                        chips.all(label);
                    } else {
                        chips.chip(label, filter);
                    }
                });
            });
        }
        master.listing(listing -> {
            listing.autoCreateColumns(columns.length == 0 && !hasPhoneRows()).search(searchPrompt);
            if (advancedFilters && !skip("filter")) { // TEMP-MEASURE
                listing.withFilterPanel();
            }
            if (columns.length > 0) {
                listing.columns(columns);
            }
            if (hasPhoneRows()) {
                listing.mobileViewColumn(masterRenderer());
            }
            listing.fetch((query, text, filter, sort) -> source.fetch(query.getOffset(), query.getLimit(), text,
                                                                      filter, sort));
        });
        master.selectionKey(item -> id.apply(item));
    }

    private boolean hasPhoneRows() {
        return phoneRow != null || phoneComponent != null;
    }

    @Override
    public long totalCount() {
        return source.count(null);
    }

    @Override
    public Integer indexOf(T item, com.iyensoft.vaadin.flow.components.ListingQueryContext context) {
        if (item == null) {
            return null;
        }
        String text = context != null ? context.searchText() : null;
        var filter = context != null ? context.queryFilter() : null;
        var sort = context != null ? context.querySort() : null;
        try {
            return source.positionOf(item, text, filter, sort);
        } catch (RuntimeException e) {
            // scrolling is cosmetic: a failed lookup must never break the detail screen
            return null;
        }
    }

    /**
     * What the table shows when there is no data at all: the screen's own words and, when the list declares a create
     * action, a button for it. A new component each time, because a phone and a desktop render never share one.
     */
    private Empty noItems() {
        String what = title.isBlank() ? UIUtils.translate("items", "entity_list.items") : title.toLowerCase(java.util.Locale.ROOT);
        Empty empty = EmptyStates.noItems(UIUtils.translate("No {0} yet", "entity_list.empty_title", what),
                                          onCreate != null ? UIUtils.translate("Add the first one to get started.", "entity_list.empty_create")
                                                           : UIUtils.translate("There is nothing to show yet.", "entity_list.empty_none"));
        if (onCreate != null) {
            empty.setAction(Components.button().text(createLabel).icon(VaadinIcon.PLUS).primary()
                                    .withClickListener(e -> onCreate.run()).build());
        }
        return empty;
    }

    /**
     * The phone row: the caller's component when given, otherwise the standard row built from {@link PhoneRow}.
     */
    private Renderer<T> mobileRenderer() {
        if (phoneComponent == null) {
            return rowRenderer();
        }
        return new ComponentRenderer<Component, T>(item -> {
            Div row = new Div(phoneComponent.apply(item));
            row.addClassName("entity-list__row");
            return row;
        });
    }

    /**
     * The master pane row beside a desktop detail: the caller's {@link MasterRow}, else the phone row without avatar.
     */
    private Renderer<T> masterRenderer() {
        if (masterRow != null) {
            return LitRendererBuilder.<T>mobileListItem()
                    .withVendor(item -> masterRow.apply(item).title())
                    .withMetaRef(item -> masterRow.apply(item).meta())
                    .withAmount(item -> masterRow.apply(item).amount())
                    .withStatus(item -> masterRow.apply(item).status(),
                                item -> statusVariant(MobileDetail.toneOf(masterRow.apply(item).statusTone())))
                    .withRootVariant(item -> rowVariant(MobileDetail.toneOf(masterRow.apply(item).amountTone()))).build();
        }
        if (phoneRow != null) {
            return LitRendererBuilder.<T>mobileListItem()
                    .withVendor(item -> phoneRow.apply(item).title())
                    .withMetaRef(item -> phoneRow.apply(item).subtitle())
                    .withAmount(item -> phoneRow.apply(item).value())
                    .withRootVariant(item -> rowVariant(MobileDetail.toneOf(phoneRow.apply(item).tone()))).build();
        }
        return mobileRenderer();
    }

    private static LitRendererBuilder.MobileListItemBuilder.StatusVariant statusVariant(MobileDetail.Tone tone) {
        return switch (tone) {
            case SUCCESS -> LitRendererBuilder.MobileListItemBuilder.StatusVariant.PAID;
            case DANGER -> LitRendererBuilder.MobileListItemBuilder.StatusVariant.OVERDUE;
            case WARNING -> LitRendererBuilder.MobileListItemBuilder.StatusVariant.AWAITING;
            case INFO -> LitRendererBuilder.MobileListItemBuilder.StatusVariant.DUE;
            default -> LitRendererBuilder.MobileListItemBuilder.StatusVariant.DRAFT;
        };
    }

    private LitRenderer<T> rowRenderer() {
        return LitRendererBuilder.<T>mobileListItem().withAvatar(item -> phoneRow.apply(item).initials())
                .withVendor(item -> phoneRow.apply(item).title())
                .withMetaRef(item -> phoneRow.apply(item).subtitle())
                .withAmount(item -> phoneRow.apply(item).value())
                .withStatus(item -> phoneRow.apply(item).status() == null ? "" : phoneRow.apply(item).status(),
                            item -> statusVariant(MobileDetail.toneOf(phoneRow.apply(item).statusTone())))
                .withRootVariant(item -> rowVariant(MobileDetail.toneOf(phoneRow.apply(item).tone()))).build();
    }

    private static LitRendererBuilder.MobileListItemBuilder.RowVariant rowVariant(MobileDetail.Tone tone) {
        return switch (tone) {
            case DANGER -> LitRendererBuilder.MobileListItemBuilder.RowVariant.EXCEPTION;
            case SUCCESS -> LitRendererBuilder.MobileListItemBuilder.RowVariant.PAID;
            default -> LitRendererBuilder.MobileListItemBuilder.RowVariant.NONE;
        };
    }

    @Override
    public Component build() {
        ensureFilters();
        Div host = new Div();
        new EntityList(host);
        return host;
    }

    private void ensureFilters() {
        if (filters.isEmpty()) {
            filters.put(UIUtils.translate("All", "entity_list.filter_all"), null);
        }
        deriveFromBean();
    }

    /**
     * Fills in what the declaration omitted, using the bean's own fields and annotations.
     */
    private void deriveFromBean() {
        java.lang.reflect.Field key = BeanFields.key(beanType);
        List<java.lang.reflect.Field> fields = BeanFields.editable(beanType);
        if (columns.length == 0) {
            columns = fields.stream().map(java.lang.reflect.Field::getName).toArray(String[]::new);
            fields.forEach(f -> headers.putIfAbsent(f.getName(), BeanFields.humanize(f.getName())));
        }
        if (id == IDENTITY && key != null) {
            String name = key.getName();
            id = item -> read(item, name);
        }
        if (phoneRow == null) {
            List<java.lang.reflect.Field> texts = fields.stream().filter(f -> f.getType() == String.class).toList();
            java.lang.reflect.Field title = texts.stream().filter(f -> "name".equals(f.getName())).findFirst()
                    .orElse(texts.isEmpty() ? null : texts.get(0));
            java.lang.reflect.Field sub = texts.stream().filter(f -> f != title).findFirst().orElse(null);
            java.lang.reflect.Field value = fields.stream().filter(f -> Number.class.isAssignableFrom(f.getType()))
                    .findFirst().orElse(null);
            if (title != null) {
                phoneRow = item -> {
                    String t = String.valueOf(read(item, title.getName()));
                    return new PhoneRow(UIUtils.initials(t), t, sub == null ? "" : String.valueOf(read(item, sub.getName())),
                                        value == null ? "" : BeanFields.format(read(item, value.getName())), null);
                };
            }
        }
    }

    /**
     * Friendly default rendering for booleans, money and dates; numbers align right.
     */
    private void formatColumns(List<? extends Grid.Column<T>> cols) {
        for (Grid.Column<T> col : cols) {
            String key = col.getKey();
            if (key == null) {
                continue;
            }
            java.lang.reflect.Field f = BeanFields.declared(beanType).stream().filter(x -> x.getName().equals(key))
                    .findFirst().orElse(null);
            if (f == null) {
                continue;
            }
            Class<?> t = f.getType();
            boolean numeric = Number.class.isAssignableFrom(t) || t.isPrimitive() && t != boolean.class;
            if (t == Boolean.class || t == boolean.class || t == java.math.BigDecimal.class
                || t == java.time.Instant.class) {
                col.setRenderer(new com.vaadin.flow.data.renderer.TextRenderer<T>(
                        item -> BeanFields.format(read(item, key))));
            }
            if (numeric) {
                col.setTextAlign(com.vaadin.flow.component.grid.ColumnTextAlign.END);
            }
        }
    }

    private Object read(T item, String property) {
        try {
            return new java.beans.PropertyDescriptor(property, beanType).getReadMethod().invoke(item);
        } catch (java.beans.IntrospectionException | ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read " + property + " of " + beanType.getName(), e);
        }
    }

    private record ListState(String filter, String search, int pageSize, int page, List<String[]> sort,
                             String phoneSort,
                             Object openedId) implements java.io.Serializable {
    }

    private final class EntityList {

        private final Div host;

        private final List<String> labels = new ArrayList<>(filters.keySet());
        private String filter = labels.get(0);
        private String text = "";
        private boolean mobile;
        private transient ListingBundle<T> bundle;
        private Div phonePage;
        private Span caption;
        private String phoneSort = sortOptions.isEmpty() ? null : sortOptions.keySet().iterator().next();

        EntityList(Div host) {
            this.host = host;
            host.addClassName("app-view");
            StyleSheetSupport.require(host, STYLESHEET);
            mobile = ViewModeContext.getCurrent().isMobile();
            refreshHook = this::render;
            if (filterReceiver != null) {
                filterReceiver.accept(this::activeFilter);
            }
            ListState kept = savedState();
            if (kept != null && labels.contains(kept.filter())) {
                filter = kept.filter();
            }
            if (kept != null && sortOptions.containsKey(kept.phoneSort())) {
                phoneSort = kept.phoneSort();
            }
            render();
            ViewModeContext.bind(host, mode -> {
                if (mode.isMobile() != mobile) {
                    mobile = mode.isMobile();
                    render();
                }
            });
        }

        private void render() {
            failing = false;
            host.removeAll();
            if (accessPermission != null && !policy().permits(accessPermission)) {
                // nothing is built or read for a user who may not see the screen
                host.add(EmptyStates.noAccess(UIUtils.translate("You don't have access", "entity_list.denied_title"),
                        UIUtils.translate("Your role doesn't include this screen. Ask an administrator if you need it.",
                                "entity_list.denied_description"), accessDetail));
                return;
            }
            try {
                Component page = layoutItems != null ? laidOut() : mobile ? phone() : desktop();
                host.add(mobile && hasPhoneRows() ? scrollingFeed((Div) page) : page);
            } catch (RuntimeException e) {
                showError(e);
            }
        }

        private boolean failing;

        /**
         * Replaces the screen with the load-error state; "Try again" builds the screen again.
         */
        private void showError(Throwable error) {
            org.slf4j.LoggerFactory.getLogger(DefaultEntityListBuilder.class).error("Entity list failed to load", error);
            failing = true;
            bundle = null;
            caption = null;
            host.removeAll();
            String what = title.isBlank() ? UIUtils.translate("items", "entity_list.items") : title.toLowerCase(java.util.Locale.ROOT);
            host.add(EmptyStates.loadError(UIUtils.translate("Couldn''t load {0}", "entity_list.error_title", what),
                    UIUtils.translate("Nothing was changed. This is usually a temporary problem, so try again.",
                            "entity_list.error_description"),
                    errorDetail == null ? null : errorDetail.apply(error), this::render));
        }

        /**
         * A failed fetch happens while the grid is asking for rows, so the screen is replaced just before the
         * response is sent instead of in the middle of the request.
         */
        private void fetchFailed(RuntimeException error) {
            if (failing) {
                return;
            }
            failing = true;
            host.getUI().ifPresentOrElse(ui -> ui.beforeClientResponse(host, context -> showError(error)),
                    () -> showError(error));
        }

        private record FeedEntry<E>(String key, E item, int index) implements java.io.Serializable {}

        /**
         * Controls are the first virtual item, not a second scroller above the records. The bundle continues to own
         * search, filters, sorting and empty states; only its detached grid is replaced by this bounded phone viewport.
         */
        private <F> Component scrollingFeed(Div controls, DataProvider<T, F> records) {
            Grid<T> grid = bundle.grid();
            bundle.remove(grid);
            grid.getChildren().filter(c -> "empty-state".equals(c.getElement().getAttribute("slot")))
                    .toList().forEach(c -> {
                        c.getElement().removeAttribute("slot");
                        bundle.add(c);
                    });
            Div tail = new Div();
            tail.addClassName("entity-list__feed-tail");
            List<Component> blocks = controls.getChildren().toList();
            int rows = blocks.indexOf(bundle);
            if (rows >= 0) {
                blocks.subList(rows + 1, blocks.size()).stream()
                        .filter(c -> !c.hasClassName("fab")).forEach(tail::add);
            }
            controls.removeClassName("entity-list");
            controls.addClassName("entity-list__feed-controls");
            VirtualList<FeedEntry<T>> feed = new VirtualList<>();
            feed.addClassName("entity-list__feed");
            FeedEntry<T> first = new FeedEntry<>("controls", null, -1);
            FeedEntry<T> last = new FeedEntry<>("tail", null, -2);
            Integer[] end = {null};
            feed.setRenderer(new ComponentRenderer<Component, FeedEntry<T>>(entry -> {
                if (entry == first) {
                    return controls;
                }
                if (entry == last) {
                    return tail;
                }
                Component content = phoneComponent != null ? phoneComponent.apply(entry.item()) : phoneRowComponent(entry.item());
                Div row = new Div(content);
                row.addClassName("entity-list__row");
                row.setClassName("entity-list__row--first", entry.index() == 0);
                row.setClassName("entity-list__row--last", end[0] != null && entry.index() == end[0] - 1);
                row.getElement().setAttribute("data-record-index", String.valueOf(entry.index()));
                ListState saved = savedState();
                row.setClassName("entity-last-opened", saved != null && Objects.equals(id.apply(entry.item()), saved.openedId()));
                if (phoneComponent == null) {
                    row.addClassName("listing-bundle");
                }
                if (onOpen != null) {
                    row.getElement().setAttribute("role", "link").setAttribute("tabindex", "0");
                    row.getElement().addEventListener("click", event -> open(entry.item()))
                            .setFilter("!event.composedPath().some(node => node !== element && node.matches && "
                                    + "node.matches('a, button, input, select, textarea, [role=\"button\"], [role=\"link\"]'))");
                    row.getElement().addEventListener("keydown", event -> open(entry.item()))
                            .setFilter("event.target === element && (event.key === 'Enter' || event.key === ' ')")
                            .addEventData("event.preventDefault()");
                }
                return row;
            }));
            feed.setDataProvider(DataProvider.fromCallbacks(query -> {
                List<FeedEntry<T>> entries = new ArrayList<>();
                int offset = query.getOffset();
                int limit = query.getLimit();
                if (offset == 0) {
                    entries.add(first);
                }
                int start = Math.max(0, offset - 1);
                int requested = limit - entries.size();
                if (requested > 0 && (end[0] == null || start < end[0])) {
                    try (var stream = records.fetch(new Query<>(start, requested,
                            grid.getDataCommunicator().getBackEndSorting(), null, null))) {
                        List<T> fetched = stream.limit(requested).toList();
                        for (int i = 0; i < fetched.size(); i++) {
                            T item = fetched.get(i);
                            entries.add(new FeedEntry<>("record:" + id.apply(item), item, start + i));
                        }
                        if (fetched.size() < requested) {
                            end[0] = start + fetched.size();
                        }
                    }
                }
                if (tail.getChildren().findAny().isPresent() && end[0] != null
                        && offset <= end[0] + 1 && offset + limit > end[0] + 1) {
                    entries.add(last);
                }
                return entries.stream();
            }, query -> {
                throw new IllegalStateException("Phone feeds use unknown-size lazy loading");
            }));
            feed.getDataCommunicator().setItemCountEstimate(1000);
            feed.getDataCommunicator().setItemCountEstimateIncrease(500);
            var registration = new java.util.concurrent.atomic.AtomicReference<com.vaadin.flow.shared.Registration>();
            feed.addAttachListener(event ->
                registration.set(records.addDataProviderListener(change -> {
                    end[0] = null;
                    feed.getDataCommunicator().setItemCountEstimate(1000);
                    feed.getDataProvider().refreshAll();
                    feed.scrollToStart();
                })));
            feed.addDetachListener(event -> {
                var previous = registration.getAndSet(null);
                if (previous != null) {
                    previous.remove();
                }
            });
            Div shell = new Div(feed);
            shell.addClassNames("entity-list", "entity-list__feed-shell");
            controls.getChildren().filter(Fab.class::isInstance).toList().forEach(shell::add);
            phonePage = shell;
            if (mediaRow != null) {
                shell.addClassName("entity-list--media");
            }
            return shell;
        }

        private Component scrollingFeed(Div controls) {
            return scrollingFeed(controls, bundle.grid().getDataProvider());
        }

        private Component phoneRowComponent(T item) {
            PhoneRow data = phoneRow.apply(item);
            Div avatar = new Div(new Span(Objects.toString(data.initials(), "")));
            avatar.addClassName("mli-av");
            Div name = new Div(new Span(Objects.toString(data.title(), "")));
            name.addClassName("mli-vendor");
            Div meta = new Div(new Span(Objects.toString(data.subtitle(), "")));
            meta.addClassName("mli-meta");
            Div amount = new Div(new Span(Objects.toString(data.value(), "")));
            amount.addClassName("mli-amt");
            Div bottom = new Div(amount);
            bottom.addClassName("mli-bot");
            if (data.status() != null && !data.status().isBlank()) {
                Span status = new Span(data.status());
                status.setClassName(statusVariant(MobileDetail.toneOf(data.statusTone())).toStatusClass());
                bottom.add(status);
            }
            Div row = new Div(avatar, name, meta, bottom);
            row.setClassName(rowVariant(MobileDetail.toneOf(data.tone())).toRootClass() + " mli-has-av");
            return row;
        }

        private QueryFilter chipFilter() {
            return filters.get(filter);
        }

        /**
         * Filter panel first (advanced search, then simple filter), then the chip with the search text.
         */
        private ListFilter activeFilter() {
            if (bundle == null) {
                return ListFilter.none();
            }
            var panel = bundle.getFilterPanelOptional().filter(DynamicFilterPanel::isAnyActive);
            if (panel.isPresent()) {
                String name = panel.get().isAdvancedMode() ? "Advanced search" : "Filter";
                return new ListFilter(name, "", panel.get().getQueryFilter().orElse(null));
            }
            String search = bundle.getSearchOptional().map(TextField::getValue).orElse("").trim();
            QueryFilter chip = chipFilter();
            if (chip == null && search.isEmpty()) {
                return ListFilter.none();
            }
            List<String> parts = new ArrayList<>();
            if (chip != null) {
                parts.add(filter);
            }
            if (!search.isEmpty()) {
                parts.add("\"" + search + "\"");
            }
            return new ListFilter(String.join(" · ", parts), search, chip);
        }

        private void open(T item) {
            remember(item);
            if (onOpen != null) {
                onOpen.accept(item);
            }
        }

        // ---------------------------------------------------------------- state kept while a row is open

        private String stateKey() {
            return "entity-list-state:" + (listRoute != null ? listRoute.getName() : beanType.getName());
        }

        private ListState savedState() {
            VaadinSession session = VaadinSession.getCurrent();
            return session == null ? null : (ListState) session.getAttribute(stateKey());
        }

        /**
         * Keeps what the user sees in the list, so coming back from the row shows the same page, order and filter.
         */
        private void remember(T item) {
            VaadinSession session = VaadinSession.getCurrent();
            if (session == null || bundle == null) {
                return;
            }
            int page = !mobile && bundle.bar() != null ? bundle.bar().getCurrentPage() : 1;
            int size = !mobile && bundle.bar() != null ? bundle.bar().getPageSize() : pageSize;
            List<String[]> sort = new ArrayList<>();
            for (var order : bundle.grid().getSortOrder()) {
                String key = order.getSorted() instanceof Grid.Column<?> c ? c.getKey() : null;
                if (key != null) {
                    sort.add(new String[]{key, order.getDirection().name()});
                }
            }
            String search = bundle.getSearchOptional().map(TextField::getValue).orElse("");
            session.setAttribute(stateKey(), new ListState(filter, search, size, page, sort, phoneSort, id.apply(item)));
        }

        /**
         * Applies the kept search, order and page to the table just built; the page is not counted again.
         */
        private void restore(ListState state) {
            bundle.getSearchOptional().ifPresent(f -> {
                if (!state.search().isEmpty()) {
                    f.setValue(state.search());
                }
            });
            List<GridSortOrder<T>> orders = new ArrayList<>();
            for (String[] s : state.sort()) {
                Grid.Column<T> column = bundle.grid().getColumnByKey(s[0]);
                if (column != null) {
                    orders.add(new GridSortOrder<>(column, SortDirection.valueOf(s[1])));
                }
            }
            if (!orders.isEmpty()) {
                bundle.grid().sort(orders);
            }
            if (!mobile && state.page() > 1 && bundle.bar() != null) {
                bundle.bar().restorePage(state.page());
            }
        }

        // ---------------------------------------------------------------- phone

        /**
         * The screen in the order the caller composed. On a phone the grid's own parts are ordered by CSS, so each
         * block gets its position as an inline {@code order}; on desktop the blocks simply follow one another.
         */
        private Component laidOut() {
            Div page = new Div();
            page.addClassName("entity-list");
            if (mediaRow != null) {
                page.addClassName("entity-list--media");
            }
            if (mobile) {
                phonePage = page;
            }
            page.addClassName("entity-list--composed");
            caption = null;
            boolean withSearch = layoutItems.stream().anyMatch(i -> "search".equals(i.part()));
            int order = 0;
            for (LayoutItem item : layoutItems) {
                order += 10;
                Component block = null;
                if (item.custom() != null) {
                    block = new Div(item.custom().get());
                    block.addClassNames("entity-list__block");
                } else {
                    switch (item.part()) {
                        case "title" -> block = header();
                        case "filters" -> block = filters.size() > 1 ? toolbar() : null;
                        case "caption" -> {
                            if (mobile) {
                                block = results();
                            }
                        }
                        case "stats" -> block = statistics();
                        case "search" -> {
                            page.getStyle().set("--entity-list-search-order", String.valueOf(order));
                        }
                        case "rows" -> {
                            block = table(withSearch);
                            page.getStyle().set("--entity-list-rows-order", String.valueOf(order));
                        }
                        default -> {
                        }
                    }
                }
                if (block != null) {
                    if (mobile) {
                        block.getElement().getStyle().set("order", String.valueOf(order));
                    }
                    page.add(block);
                }
            }
            if (mobile) {
                if (onCreate != null && !ios()) {
                    page.add(Components.fab(VaadinIcon.PLUS).extended(createLabel).onClick(e -> onCreate.run()).build());
                }
            }
            return page;
        }

        private Component phone() {
            Div page = new Div();
            phonePage = page;
            page.addClassName("entity-list");
            if (mediaRow != null) {
                page.addClassName("entity-list--media");
            }
            if (!skip("header")) {
                page.add(header());
            } // TEMP-MEASURE
            if (top != null) {
                page.add(topComponent());
            }
            if (phoneStats != null) {
                page.add(statistics());
            }
            if (filters.size() > 1 && !skip("chips")) { // TEMP-MEASURE
                page.add(toolbar());
            }
            page.add(results(), table(true));
            if (onCreate != null && !ios()) {
                page.add(Components.fab(VaadinIcon.PLUS).extended(createLabel).onClick(e -> onCreate.run()).build());
            }
            return page;
        }

        private Component statistics() {
            Supplier<Component> supplier = mobile ? phoneStats : stats;
            if (supplier == null) {
                return null;
            }
            Component content = supplier.get();
            if (!mobile) {
                return content;
            }
            Div block = new Div(content);
            block.addClassName("entity-list__block");
            return block;
        }

        /**
         * The caller's component under the header, in a wrapper that carries the platform gutter on a phone.
         */
        private Component topComponent() {
            Div wrapper = new Div(top.get());
            wrapper.addClassName("entity-list__top");
            return wrapper;
        }

        /**
         * The row count of the selected filter, e.g. "7 customers".
         */
        private void refreshCaption() {
            if (caption != null) {
                caption.setText(source.count(chipFilter()) + " " + (resultLabel == null ? title.toLowerCase(java.util.Locale.ROOT) : resultLabel));
            }
        }

        private Component results() {
            caption = new Span();
            caption.addClassName("entity-list__caption");
            refreshCaption();
            if (sortOptions.isEmpty()) {
                return caption;
            }
            var button = Components.button().text(phoneSort).icon(VaadinIcon.SORT)
                    .ariaLabel(UIUtils.translate("Sort records", "entity_list.sort")).tertiary().build();
            var menu = new com.vaadin.flow.component.contextmenu.ContextMenu(button);
            menu.setOpenOnClick(true);
            sortOptions.forEach((label, expression) -> menu.addItem(label, event -> {
                phoneSort = label;
                button.setText(label);
                bundle.selector().resetToPage1();
            }));
            Div result = new Div(caption, button);
            result.addClassName("entity-list__results");
            return result;
        }

        // -------------------------------------------------------------- desktop

        private Component desktop() {
            Div page = new Div();
            page.addClassName("entity-list");
            if (!skip("header")) {
                page.add(header());
            } // TEMP-MEASURE
            if (top != null) {
                page.add(topComponent());
            }
            if (stats != null && !skip("stats")) { // TEMP-MEASURE
                page.add(stats.get());
            }
            if (filters.size() > 1 && !skip("chips")) { // TEMP-MEASURE
                page.add(toolbar());
            }
            if (!skip("table")) {
                page.add(table(true));
            } // TEMP-MEASURE
            return page;
        }

        private Component header() {
            long total = source.count(null);
            MaterialHeader header = DefaultEntityListBuilder.this.header == null
                                    ? Components.materialHeader().headline(title, new Span(total + " total")).build()
                                    : Objects.requireNonNull(DefaultEntityListBuilder.this.header.apply(total),
                                                             "header function must return a MaterialHeader");
            header.setViewMode(ViewModeContext.getCurrent());
            if (mobile && !ios()) {
                // Android's top-left menu icon; iOS navigates with the tab bar and has none
                header.addToLeading(new DrawerToggle());
            }
            List<Component> trailing = new ArrayList<>();
            if (mobile && !ios()) {
                // Android: search opens from this icon; iOS always shows the field and has no icon
                Div searchToggle = new Div(Components.button().icon(VaadinIcon.SEARCH).tertiary().ariaLabel(UIUtils.translate("Search", "grid_toolbar.search_aria"))
                                                   .withClickListener(e -> phonePage.getClassNames().set("entity-list--searching",
                                                                                                         !phonePage.hasClassName("entity-list--searching")))
                                                   .build());
                searchToggle.addClassName("entity-list__search-toggle");
                trailing.add(searchToggle);
            }
            if (onCreate != null && ios()) {
                // iOS shows the create action as a plus in the header, Android as the floating button
                Div add = new Div(Components.button().icon(VaadinIcon.PLUS).tertiary().ariaLabel(createLabel)
                                          .withClickListener(e -> onCreate.run()).build());
                add.addClassName("entity-list__add");
                trailing.add(add);
            }
            if (onCreate != null && !mobile) {
                trailing.add(Components.button().text(createLabel).icon(VaadinIcon.PLUS).primary()
                                     .withClickListener(e -> onCreate.run()).build());
            }
            trailing.forEach(header::addToTrailing);
            return header;
        }

        private Component toolbar() {
            ChipGroup chips = ChipGroup.create().wrap();
            filters.forEach((label, f) -> chips.addChip(Chip.of(label), label.equals(filter)));
            chips.onSelect(event -> {
                filter = labels.get(chips.getChips().indexOf(event.getChip()));
                refreshCaption();
                // the selector restores the full page count, which an empty or short page may have capped
                if (bundle.selector() != null) {
                    bundle.selector().resetToPage1();
                } else {
                    bundle.listing().refresh();
                }
            });
            chips.addClassName("entity-list__toolbar");
            return chips;
        }

        /**
         * The platform's own controls are built, never both: iOS and Android differ in the header and the create button.
         */
        private boolean ios() {
            return mobile && MobileDetail.platform() == MobileDetail.Platform.IOS;
        }

        private Component table(boolean withSearch) {
            ListingBundleBuilder<T> builder = Components.listing(beanType);
            final ListState saved = savedState();
            // the defaults come first, so a table customizer can replace either state
            builder.emptyState(noItems()).noResultsState(EmptyStates.noResults());
            if (table != null) {
                table.accept(builder);
            }
            builder.viewModeSupplier(ViewModeContext::getCurrent);
            boolean mobileRows = mobile && hasPhoneRows();
            if (mobileRows) {
                builder.mobileViewColumn(mobileRenderer());
            } else if (columns.length > 0) {
                builder.columns(columns);
            }
            headers.forEach(builder::columnHeader);
            if (withSearch) {
                builder.search(searchPrompt);
            }
            // chips above the card stay; the grid toolbar adds the advanced filter (funnel button and gear menu)
            if (advancedFilters && !skip("filter")) { // TEMP-MEASURE
                builder.withFilterPanel();
            }
            if (!mobileRows) {
                builder.paginated();
                builder.defaultPageSize(saved != null && saved.pageSize() > 0 ? saved.pageSize() : pageSize);
            }
            // On a phone there is no pager: the grid fetches the next rows in chunks as the user scrolls, so the
            // data is still read page by page and never in full.
            // Bulk actions: a checkbox column, and the table's toolbar offers the actions once rows are ticked. The
            // toolbar already shows the count and the Clear button, and it only shows the actions while rows are ticked.
            // Multi-select appears only when the user may run at least one bulk action; the others are left out of the toolbar.
            var visibleBulkActions = bulkActions.stream()
                    .filter(a -> policy().permits(a.permission()))
                    .toList();
            boolean selectable = !mobileRows && !visibleBulkActions.isEmpty();
            if (selectable) {
                builder.multiSelect();
                builder.withToolbarCustomizer(toolbar -> visibleBulkActions.forEach(a -> {
                    Runnable run = () -> runBulkAction(a);
                    // enabled while every ticked row qualifies; the toolbar asks again whenever the selection changes
                    java.util.function.BooleanSupplier enabled = a.appliesTo() == null ? null
                                                                                       : () -> appliesToTickedRows(a);
                    var label = com.holonplatform.core.i18n.Localizable.builder().message(a.label()).build();
                    if (a.destructive()) {
                        toolbar.destructiveBulkAction(a.icon(), label, enabled, run);
                    } else {
                        toolbar.bulkAction(a.icon(), label, enabled, run);
                    }
                }));
            }
            builder.onItemClick(e -> {
                String key = e.getColumn() == null ? null : e.getColumn().getKey();
                // a click on the actions column opens its menu and one on the checkbox column ticks a row (neither has
                // a key in a table whose columns are declared): neither opens the row
                if ("__actions".equals(key) || selectable && key == null) {
                    return;
                }
                open(e.getItem());
            });
            builder.fetch((query, searchText, f, sort) -> {
                try {
                    return source.fetch(query.getOffset(), query.getLimit(), searchText, combine(f),
                            mobile && !sortOptions.isEmpty() ? sortOptions.get(phoneSort) : sort);
                } catch (RuntimeException e) {
                    fetchFailed(e);
                    return java.util.stream.Stream.empty();
                }
            });
            if (!mobileRows && !skip("actions")) { // TEMP-MEASURE
                addRowActions(builder);
            }
            builder.withListingPostProcessor(listing -> {
                if (selectable) {
                    // the default 45px leaves 17px inside the cell padding, which clips the 16px checkbox
                    listing.getElement().getChildren()
                            .filter(e -> "vaadin-grid-flow-selection-column".equals(e.getTag()))
                            .forEach(e -> e.setProperty("width", "56px"));
                }
                formatColumns(listing.getAllColumns());
                if (columnStyler != null) {
                    // the actions column is the framework's: the caller's styler must not resize it
                    columnStyler.accept(listing.getAllColumns().stream()
                                                .filter(c -> !"__actions".equals(c.getKey())).map(c -> (Grid.Column<T>) c).toList());
                }
            });
            bundle = builder.build();
            // a chip or the phone's own search field filters outside the bundle's toolbar
            bundle.setExternalFilter(() -> chipFilter() != null || !text.isBlank());
            if (mobileRows) {
                bundle.listing().showMobileColumn(true);
            }
            if (saved != null) {
                restore(saved);
                final Object openedId = saved.openedId();
                // the row the user came from keeps a mark; ids are compared, so no row is looked up
                bundle.markRows("entity-last-opened", item -> Objects.equals(id.apply(item), openedId));
            }
            bundle.addClassName("entity-list__card");
            return bundle;
        }

        /**
         * Whether the action applies to every ticked row, and at least one is ticked. It reads the entities the listing
         * already holds, so it runs no query and creates no component.
         */
        private boolean appliesToTickedRows(BulkActionSpec<T> action) {
            if (bundle == null) {
                // asked once while the toolbar is being built, before the bundle exists
                return true;
            }
            var rows = bundle.listing().getSelectedItems();
            return !rows.isEmpty() && rows.stream().allMatch(action.appliesTo());
        }

        /**
         * Runs a bulk action on the ticked rows, then builds the screen again: the rows changed and the ticks are gone.
         */
        private void runBulkAction(BulkActionSpec<T> action) {
            if (!policy().permits(action.permission())) {
                // the permission may have been revoked since the toolbar was built
                Components.notification().error().text(com.iyensoft.vaadin.flow.components.AccessPolicy.DENIED_MESSAGE).open();
                return;
            }
            List<T> rows = List.copyOf(bundle.listing().getSelectedItems());
            if (rows.isEmpty()) {
                return;
            }
            action.handler().accept(rows);
            render();
        }

        /**
         * The actions column: the bundle's own trailing column, rendered on the client by a {@code LitRenderer}, so a
         * row costs no server-side component. Its horizontal-ellipsis button opens the actions that apply to the row.
         * Each handler is followed by a rebuild of the screen, so the row, the chip counts and the summary show the
         * effect.
         */
        private void addRowActions(ListingBundleBuilder<T> builder) {
            if (rowActions.isEmpty()) {
                return;
            }
            builder.withRowActionsIcon(VaadinIcon.ELLIPSIS_H);
            for (RowActionSpec<T> a : rowActions) {
                Consumer<T> run = item -> {
                    a.handler().accept(item);
                    render();
                };
                if (a.destructive()) {
                    builder.withDestructiveRowAction(a.icon(), a.label(),
                                                     a.visibleFor() == null ? item -> true : a.visibleFor(), run);
                } else if (a.visibleFor() == null) {
                    builder.withRowAction(a.icon(), a.label(), run);
                } else {
                    builder.withRowAction(a.icon(), a.label(), a.visibleFor(), run);
                }
            }
        }

        private QueryFilter combine(QueryFilter other) {
            QueryFilter chip = chipFilter();
            return chip == null ? other : other == null ? chip : chip.and(other);
        }
    }

}
