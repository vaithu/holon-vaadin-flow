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

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder;
import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.iyensoft.vaadin.flow.components.*;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.MasterDetailConfigurator;
import com.iyensoft.vaadin.flow.components.builders.MobileTabBarBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridSortOrder;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.virtuallist.VirtualList;
import com.vaadin.flow.data.provider.DataProvider;
import com.vaadin.flow.data.provider.Query;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.server.VaadinSession;

import java.util.*;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.Kpis;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Default {@link EntityListBuilder} implementation.
 *
 * @param <T> the entity type
 * @since 12.0.1
 */
public class DefaultEntityListBuilder<T> extends AbstractEntityListConfigurator<T, EntityListBuilder<T>>
        implements EntityListBuilder<T>, EntityListPresentationTarget<T> {

    static final String STYLESHEET = "entity-list.css";

    /**
     * TEMP-MEASURE: skips a region when the request carries shellSkip=part[,part].
     */
    static boolean skip(String part) {
        var request = com.vaadin.flow.server.VaadinService.getCurrentRequest();
        String v = request == null ? null : request.getParameter("shellSkip");
        return v != null && java.util.Arrays.asList(v.split(",")).contains(part);
    }

    private static final int MASTER_LIMIT = 100;

    private final Class<T> beanType;
    private final Map<String, String> headers = new LinkedHashMap<>();
    private Supplier<Component> stats;
    private Supplier<Component> phoneStats;
    private final Map<String, Supplier<Component>> desktopSlots = new LinkedHashMap<>();
    private final Map<String, Supplier<Component>> phoneSlots = new LinkedHashMap<>();
    private Function<T, Component> phoneComponent;
    private Function<T, MediaRow> mediaRow;
    private MediaPresentation mediaPresentation;
    private final Map<String, com.holonplatform.core.query.QuerySort> sortOptions = new LinkedHashMap<>();
    private String[] columns = new String[0];
    private Consumer<List<? extends Grid.Column<T>>> columnStyler;
    private Consumer<Supplier<ListFilter>> filterReceiver;
    private int pageSize = 10;
    private Function<T, PhoneRow> phoneRow;
    private Consumer<MobileTabBarBuilder> tabs;

    private boolean built;

    public DefaultEntityListBuilder(Class<T> beanType) {
        super(new Div());
        this.beanType = Objects.requireNonNull(beanType, "beanType must not be null");
    }

    @Override
    public EntityListPresentationTarget<T> desktopStats(Supplier<Component> stats) {
        this.stats = Objects.requireNonNull(stats);
        return this;
    }

    @Override
    public EntityListPresentationTarget<T> phoneStats(Supplier<Component> stats) {
        this.phoneStats = Objects.requireNonNull(stats);
        return this;
    }

    @Override
    public EntityListPresentationTarget<T> desktopStats(Function<Kpis, Component> stats) {
        Objects.requireNonNull(stats);
        return desktopStats(() -> stats.apply(new Kpis(kpiQueries)));
    }

    @Override
    public EntityListPresentationTarget<T> phoneStats(Function<Kpis, Component> stats) {
        Objects.requireNonNull(stats);
        return phoneStats(() -> stats.apply(new Kpis(kpiQueries)));
    }

    @Override
    public EntityListPresentationTarget<T> desktopSlot(String name, Supplier<Component> component) {
        registerSlot(desktopSlots, name, component);
        return this;
    }

    @Override
    public EntityListPresentationTarget<T> phoneSlot(String name, Supplier<Component> component) {
        registerSlot(phoneSlots, name, component);
        return this;
    }

    private static void registerSlot(Map<String, Supplier<Component>> slots, String name,
            Supplier<Component> component) {
        Objects.requireNonNull(name, "slot name must not be null");
        if (name.isBlank()) {
            throw new IllegalArgumentException("slot name must not be blank");
        }
        Objects.requireNonNull(component, "slot component supplier must not be null");
        if (slots.putIfAbsent(name, component) != null) {
            throw new IllegalArgumentException("A slot named '" + name + "' is already registered for this device");
        }
    }

    @Override
    public EntityListPresentationTarget<T> phoneComponent(Function<T, Component> row) {
        this.mediaRow = null;
        this.mediaPresentation = null;
        this.phoneComponent = row;
        return this;
    }

    @Override
    public EntityListPresentationTarget<T> sortOption(String label, com.holonplatform.core.query.QuerySort sort) {
        sortOptions.put(Objects.requireNonNull(label), sort);
        return this;
    }

    @Override
    public EntityListPresentationTarget<T> columns(String... propertyNames) {
        this.columns = propertyNames;
        return this;
    }

    @Override
    public EntityListPresentationTarget<T> columns(List<? extends PathProperty<?>> properties) {
        this.columns = Objects.requireNonNull(properties, "properties must not be null").stream()
                .map(PathProperty::relativeName).toArray(String[]::new);
        return this;
    }

    @Override
    public EntityListPresentationTarget<T> columnHeader(String propertyName, String header) {
        headers.put(propertyName, header);
        return this;
    }

    @Override
    public EntityListPresentationTarget<T> columnStyler(Consumer<List<? extends Grid.Column<T>>> styler) {
        this.columnStyler = styler;
        return this;
    }

    @Override
    public EntityListPresentationTarget<T> pageSize(int size) {
        this.pageSize = size;
        return this;
    }

    @Override
    public EntityListPresentationTarget<T> phoneRow(Function<T, PhoneRow> row) {
        this.phoneRow = row;
        return this;
    }

    @Override
    public EntityListPresentationTarget<T> mediaRows(Function<T, MediaRow> row, MediaPresentation presentation) {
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
            var chevron = LucideIcon.CHEVRON_RIGHT.create();
            chevron.addClassName(CssClasses.CLASS_ENTITY_MEDIA_CARD_OPEN);
            chevron.getElement().setAttribute("aria-hidden", "true");
            card.headerSuffix(chevron);
        }
        Span subtitle = new Span(row.subtitle() == null ? "" : row.subtitle());
        Div metadata = new Div(subtitle);
        metadata.addClassName(CssClasses.CLASS_ENTITY_MEDIA_CARD_METADATA);
        if (mediaPresentation == MediaPresentation.COVER) {
            card.subtitle(subtitle).media(media)
                    .withThemeVariants(com.vaadin.flow.component.card.CardVariant.COVER_MEDIA);
        } else {
            card.headerPrefix(media);
        }
        if (row.status() != null && !row.status().isBlank()) {
            var status = Components.statusBadge(row.status(), switch (row.statusTone() == null ? "" : row.statusTone().name()) {
                case "SUCCESS" -> StatusBadge.Variant.SUCCESS;
                case "WARNING" -> StatusBadge.Variant.WARNING;
                case "ERROR" -> StatusBadge.Variant.DANGER;
                case "INFO" -> StatusBadge.Variant.INFO;
                default -> StatusBadge.Variant.DEFAULT;
            });
            if (mediaPresentation == MediaPresentation.COVER) {
                card.add(status);
            } else {
                metadata.add(status);
            }
        }
        Div metrics = new Div();
        metrics.addClassName(CssClasses.CLASS_ENTITY_MEDIA_CARD_METRICS);
        for (MediaMetric metric : row.metrics()) {
            Span label = new Span(metric.label());
            label.addClassName(CssClasses.CLASS_ENTITY_MEDIA_CARD_LABEL);
            Span value = new Span(metric.value());
            value.addClassName(CssClasses.CLASS_ENTITY_MEDIA_CARD_VALUE);
            if (metric.tone() != null) {
                value.addClassName(CssClasses.CLASS_ENTITY_MEDIA_CARD_VALUE_2 + metric.tone().name().toLowerCase(java.util.Locale.ROOT));
            }
            Div fact = new Div(label, value);
            fact.addClassName(CssClasses.CLASS_ENTITY_MEDIA_CARD_METRIC);
            metrics.add(fact);
        }
        metrics.getStyle().set("--entity-media-columns", String.valueOf(Math.min(3, row.metrics().size())));
        if (mediaPresentation == MediaPresentation.THUMBNAIL) {
            Div summary = new Div(metadata);
            summary.addClassName(CssClasses.CLASS_ENTITY_MEDIA_CARD_SUMMARY);
            if (!row.metrics().isEmpty()) {
                summary.add(metrics);
            }
            card.subtitle(summary);
        } else if (!row.metrics().isEmpty()) {
            card.withFooter(metrics);
        }
        return card.styleNames(CssClasses.CLASS_ENTITY_MEDIA_CARD,
                CssClasses.CLASS_ENTITY_MEDIA_CARD_VARIANT_PREFIX
                        + mediaPresentation.name().toLowerCase(java.util.Locale.ROOT)).build();
    }

    @Override
    public EntityListBuilder<T> currentFilter(Consumer<Supplier<ListFilter>> receiver) {
        this.filterReceiver = receiver;
        return this;
    }



    @Override
    public EntityListPresentationTarget<T> tabBar(Consumer<MobileTabBarBuilder> tabs) {
        this.tabs = tabs;
        return this;
    }

    @Override
    public boolean isPermitted() {
        return accessPermission == null || policy().permits(accessPermission);
    }

    @Override
    public String accessDenialDetail() {
        return accessDetail;
    }

    @Override
    public String title() {
        return title;
    }

    @Override
    public Class<? extends Component> listViewRoute() {
        return listRoute;
    }

    @Override
    public Class<? extends Component> detailViewRoute() {
        return detailRoute;
    }

    @Override
    public Function<T, AccentColor> statusToneOf() {
        return statusTone;
    }

    @Override
    public Function<T, MasterRow> masterRowFactory() {
        return masterRow;
    }

    @Override
    public String masterPaneTitle() {
        return masterTitle;
    }

    @Override
    public Consumer<MobileTabBarBuilder> tabBarConfiguration() {
        return tabs;
    }

    @Override
    public Class<T> entityType() {
        return beanType;
    }

    @Override
    public Function<T, ?> identityExtractor() {
        java.lang.reflect.Field key = id == IDENTITY ? BeanFields.key(beanType) : null;
        if (key != null) {
            String name = key.getName();
            return item -> read(item, name);
        }
        return id;
    }

    @Override
    public void configureMasterPane(MasterDetailConfigurator.MasterOptions<T> master) {
        configureMasterPane(master, null, title);
    }

    @Override
    public void configureMasterPane(MasterDetailConfigurator.MasterOptions<T> master,
            Function<T, MasterRow> masterRow) {
        configureMasterPane(master, masterRow, title);
    }

    @Override
    public void configureMasterPane(MasterDetailConfigurator.MasterOptions<T> master,
            Function<T, MasterRow> masterRow, String masterTitle) {
        configureMasterPane(master, masterRow, masterTitle, null);
    }

    @Override
    public void configureMasterPane(MasterDetailConfigurator.MasterOptions<T> master,
            Function<T, MasterRow> masterRow, String masterTitle,
            java.util.function.Supplier<Component> extraTrailing) {
        ensureFilters();
        master.materialHeader(header -> {
            header.variant(MaterialHeader.Variant.SMALL).headline(masterTitle == null ? "" : masterTitle);
            if (masterAction != null && extraTrailing != null) {
                var trailing = new Div(masterAction.get(), extraTrailing.get());
                trailing.addClassName(CssClasses.CLASS_ENTITY_LIST_TRAILING);
                header.trailing(trailing);
            } else if (masterAction != null) {
                header.trailing(masterAction.get());
            } else if (extraTrailing != null) {
                header.trailing(extraTrailing.get());
            }
        });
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
            listing.autoCreateColumns(columns.length == 0 && !hasPhoneRows() && masterRow == null).search(searchPrompt);
            if (advancedFilters && !skip("filter")) { // TEMP-MEASURE
                listing.withFilterPanel();
            }
            if (columns.length > 0) {
                listing.columns(columns);
            }
            if (hasPhoneRows() || masterRow != null) {
                listing.mobileViewColumn(masterRenderer(masterRow));
            }
            listing.fetch((query, text, filter, sort) -> rows.fetch(query.getOffset(), query.getLimit(), text,
                                                                     filter, orDefault(sort)));
        });
        master.selectionKey(item -> id.apply(item));
    }

    private boolean hasPhoneRows() {
        return phoneRow != null || phoneComponent != null;
    }

    @Override
    public long totalCount() {
        return counter.applyAsLong(null);
    }

    @Override
    public Integer indexOf(T item, ListingQueryContext context) {
        if (item == null) {
            return null;
        }
        String text = context != null ? context.searchText() : null;
        var filter = context != null ? context.queryFilter() : null;
        var sort = context != null ? context.querySort() : null;
        try {
            return locator.positionOf(item, text, filter, orDefault(sort));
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
        String what = itemNoun();
        Empty empty = EmptyStates.noItems(UIUtils.translate("No {0} yet", "entity_list.empty_title", what),
                                          onCreate != null ? UIUtils.translate("Add the first one to get started.", "entity_list.empty_create")
                                                           : UIUtils.translate("There is nothing to show yet.", "entity_list.empty_none"));
        if (onCreate != null) {
            empty.setAction(Components.button().text(createLabel).icon(LucideIcon.PLUS).primary()
                                    .withClickListener(e -> onCreate.run()).build());
        }
        return empty;
    }

    private String itemNoun() {
        if (resultLabel != null && !resultLabel.isBlank()) {
            return resultLabel;
        }
        return title.isBlank() ? UIUtils.translate("items", "entity_list.items")
                : title.toLowerCase(java.util.Locale.ROOT);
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
            row.addClassName(CssClasses.CLASS_ENTITY_LIST_ROW);
            return row;
        });
    }

    /**
     * The master pane row beside a desktop detail: the caller's {@link MasterRow}, else the phone row without avatar.
     */
    private Renderer<T> masterRenderer(Function<T, MasterRow> masterRow) {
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
        return rowBuilder().build();
    }

    private LitRendererBuilder.MobileListItemBuilder<T> rowBuilder() {
        return LitRendererBuilder.<T>mobileListItem().withAvatar(item -> phoneRow.apply(item).initials())
                .withVendor(item -> phoneRow.apply(item).title())
                .withMetaRef(item -> phoneRow.apply(item).subtitle())
                .withAmount(item -> phoneRow.apply(item).value())
                .withStatus(item -> phoneRow.apply(item).status() == null ? "" : phoneRow.apply(item).status(),
                            item -> statusVariant(MobileDetail.toneOf(phoneRow.apply(item).statusTone())))
                .withRootVariant(item -> rowVariant(MobileDetail.toneOf(phoneRow.apply(item).tone())));
    }

    /**
     * The client-side markup of a phone record, or null when the caller supplied its own component for the row.
     */
    private LitRendererBuilder.MobileListItemBuilder.Markup<T> phoneMarkup() {
        if (mediaRow != null) {
            return mediaMarkup();
        }
        return phoneComponent == null && phoneRow != null ? rowBuilder().markup() : null;
    }

    private static String statusBadgeClass(AccentColor tone) {
        return switch (tone == null ? "" : tone.name()) {
            case "SUCCESS" -> CssClasses.CLASS_ST_BADGE + " " + CssClasses.CLASS_ST_BADGE_SUCCESS;
            case "WARNING" -> CssClasses.CLASS_ST_BADGE + " " + CssClasses.CLASS_ST_BADGE_WARNING;
            case "ERROR" -> CssClasses.CLASS_ST_BADGE + " " + CssClasses.CLASS_ST_BADGE_DANGER;
            case "INFO" -> CssClasses.CLASS_ST_BADGE + " " + CssClasses.CLASS_ST_BADGE_INFO;
            default -> CssClasses.CLASS_ST_BADGE;
        };
    }

    /**
     * The media card as a Lit template: the same slots and classes the {@code vaadin-card} component carried, drawn
     * on the client from one property holding the row's data.
     */
    private LitRendererBuilder.MobileListItemBuilder.Markup<T> mediaMarkup() {
        boolean cover = mediaPresentation == MediaPresentation.COVER;
        String mediaSlot = cover ? "media" : "header-prefix";
        String presentation = mediaPresentation.name().toLowerCase(java.util.Locale.ROOT);
        String badge = "${item.d.status ? html`<span class=\"${item.d.sc}\">${item.d.status}</span>` : ''}";
        String metrics = "<div" + (cover ? " slot=\"footer\"" : "") + " class=\""
                + CssClasses.CLASS_ENTITY_MEDIA_CARD_METRICS + "\" "
                + "style=\"--entity-media-columns:${item.d.cols}\">${item.d.metrics.map(m => html`"
                + "<div class=\"" + CssClasses.CLASS_ENTITY_MEDIA_CARD_METRIC + "\"><span class=\""
                + CssClasses.CLASS_ENTITY_MEDIA_CARD_LABEL + "\">${m.l}</span>"
                + "<span class=\"" + CssClasses.CLASS_ENTITY_MEDIA_CARD_VALUE + " ${m.c}\">${m.v}</span></div>`)}</div>";
        StringBuilder t = new StringBuilder();
        t.append("<vaadin-card ").append(cover ? "theme=\"cover-media\" " : "")
                .append("class=\"").append(CssClasses.CLASS_ENTITY_MEDIA_CARD).append(' ')
                .append(CssClasses.CLASS_ENTITY_MEDIA_CARD_VARIANT_PREFIX).append(presentation)
                .append("\">")
                .append("${item.d.initials ? html`<vaadin-avatar slot=\"").append(mediaSlot)
                .append("\" name=\"${item.d.title}\" abbr=\"${item.d.initials}\"></vaadin-avatar>` : html`<img slot=\"")
                .append(mediaSlot).append("\" src=\"${item.d.image}\" alt=\"${item.d.title}\" loading=\"lazy\" ")
                .append("decoding=\"async\">`}")
                .append("<span slot=\"title\">${item.d.title}</span>");
        if (onOpen != null) {
            t.append("<vaadin-icon slot=\"header-suffix\" src=\"").append(LucideIcon.CHEVRON_RIGHT.path())
                    .append("\" aria-hidden=\"true\" ")
                    .append("class=\"").append(CssClasses.CLASS_ENTITY_MEDIA_CARD_OPEN).append("\"></vaadin-icon>");
        }
        if (cover) {
            t.append("<span slot=\"subtitle\">${item.d.sub}</span>").append(badge)
                    .append("${item.d.cols ? html`").append(metrics).append("` : ''}");
        } else {
            t.append("<div slot=\"subtitle\" class=\"").append(CssClasses.CLASS_ENTITY_MEDIA_CARD_SUMMARY).append("\">")
                    .append("<div class=\"").append(CssClasses.CLASS_ENTITY_MEDIA_CARD_METADATA)
                    .append("\"><span>${item.d.sub}</span>").append(badge)
                    .append("</div>${item.d.cols ? html`").append(metrics).append("` : ''}</div>");
        }
        t.append("</vaadin-card>");
        com.vaadin.flow.function.ValueProvider<T, Object> data = item -> {
            MediaRow row = Objects.requireNonNull(mediaRow.apply(item));
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("title", row.title());
            d.put("initials", row.initials());
            d.put("image", row.image());
            d.put("sub", row.subtitle() == null ? "" : row.subtitle());
            boolean hasStatus = row.status() != null && !row.status().isBlank();
            d.put("status", hasStatus ? row.status() : "");
            d.put("sc", statusBadgeClass(row.statusTone()));
            d.put("cols", row.metrics().isEmpty() ? 0 : Math.min(3, row.metrics().size()));
            d.put("metrics", row.metrics().stream().map(m -> Map.of("l", m.label(), "v", m.value(), "c",
                    m.tone() == null ? "" : CssClasses.CLASS_ENTITY_MEDIA_CARD_VALUE_2
                            + m.tone().name().toLowerCase(java.util.Locale.ROOT)))
                    .toList());
            return com.vaadin.flow.internal.JacksonUtils.mapToJson(d);
        };
        Map<String, com.vaadin.flow.function.ValueProvider<T, ?>> properties = Map.of("d", data);
        return new LitRendererBuilder.MobileListItemBuilder.Markup<>(t.toString(), properties);
    }

    private static LitRendererBuilder.MobileListItemBuilder.RowVariant rowVariant(MobileDetail.Tone tone) {
        return switch (tone) {
            case DANGER -> LitRendererBuilder.MobileListItemBuilder.RowVariant.EXCEPTION;
            case SUCCESS -> LitRendererBuilder.MobileListItemBuilder.RowVariant.PAID;
            default -> LitRendererBuilder.MobileListItemBuilder.RowVariant.NONE;
        };
    }

    @Override
    protected EntityListBuilder<T> getConfigurator() {
        return this;
    }

    @Override
    public Div build() {
        if (rows == null) {
            throw new IllegalStateException("rows(...) is required: declare where the list reads its rows");
        }
        if (locator == null) {
            throw new IllegalStateException(
                    "positionOf(...) is required: the detail screen uses it to scroll the list to the selected row");
        }
        Div host = getComponent();
        ensureFilters();
        if (!built) {
            built = true;
            applyPostProcessors();
        }
        // the same host every time; a repeated build renders again for the current view mode
        host.removeAll();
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
                             Object openedId, int openedIndex) implements java.io.Serializable {
    }

    /**
     * Records the entity a detail screen shows as the one the list of {@code listRoute} marks as last opened, so a
     * row opened from a form redirect or a master selection is the marked one when the user returns to the list.
     */
    public static void markOpened(Class<?> listRoute, Object openedId) {
        markOpened(listRoute, openedId, null);
    }

    /**
     * As {@link #markOpened(Class, Object)}, also keeping the row's position in the unsearched list so the list can
     * open on the page that holds it. A {@code null} position keeps the one known for the same entity.
     */
    public static void markOpened(Class<?> listRoute, Object openedId, Integer position) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null || listRoute == null) {
            return;
        }
        String key = "entity-list-state:" + listRoute.getName();
        ListState kept = (ListState) session.getAttribute(key);
        int index = position != null ? position
                : kept != null && Objects.equals(kept.openedId(), openedId) ? kept.openedIndex() : -1;
        session.setAttribute(key, kept == null
                ? new ListState(null, "", 0, 1, new ArrayList<>(), null, openedId, index)
                : new ListState(kept.filter(), kept.search(), kept.pageSize(), kept.page(), kept.sort(),
                        kept.phoneSort(), openedId, index));
    }

    private final class EntityList implements ListRenderer.ListScreen {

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
            host.addClassName(CssClasses.CLASS_APP_VIEW);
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
                Component page = layoutItems != null ? laidOut()
                                                     : (mobile ? ListRenderer.PHONE : ListRenderer.DESKTOP).render(this);
                Component screen = mobile && hasPhoneRows() ? scrollingFeed((Div) page) : page;
                if (mobile) {
                    screen.getElement().getClassList().add(CssClasses.CLASS_ENTITY_LIST_PHONE);
                }
                host.add(screen);
            } catch (RuntimeException e) {
                showError(e);
            }
        }

        private void refresh() {
            render();
            if (!failing) {
                UIUtils.successNotification(UIUtils.translate("List refreshed", "entity_list.refreshed"));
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
            String what = itemNoun();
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
            tail.addClassName(CssClasses.CLASS_ENTITY_LIST_FEED_TAIL);
            List<Component> blocks = controls.getChildren().toList();
            int rows = blocks.indexOf(bundle);
            if (rows >= 0) {
                blocks.subList(rows + 1, blocks.size()).stream()
                        .filter(c -> !c.hasClassName(CssClasses.CLASS_FAB)).forEach(tail::add);
            }
            controls.removeClassName(CssClasses.CLASS_ENTITY_LIST);
            controls.addClassName(CssClasses.CLASS_ENTITY_LIST_FEED_CONTROLS);
            VirtualList<FeedEntry<T>> feed = new VirtualList<>();
            feed.addClassName(CssClasses.CLASS_ENTITY_LIST_FEED);
            FeedEntry<T> first = new FeedEntry<>("controls", null, -1);
            FeedEntry<T> last = new FeedEntry<>("tail", null, -2);
            Integer[] end = {null};
            ListState[] openedState = {savedState()};
            var markup = phoneMarkup();
            if (markup != null) {
                feed.setRenderer(litFeedRenderer(markup, first, last, controls, tail, end, openedState));
            } else {
            feed.setRenderer(new ComponentRenderer<Component, FeedEntry<T>>(entry -> {
                if (entry == first) {
                    return controls;
                }
                if (entry == last) {
                    return tail;
                }
                Component content = phoneComponent.apply(entry.item());
                Div row = new Div(content);
                row.addClassName(CssClasses.CLASS_ENTITY_LIST_ROW);
                row.setClassName(CssClasses.CLASS_ENTITY_LIST_ROW_FIRST, entry.index() == 0);
                row.setClassName(CssClasses.CLASS_ENTITY_LIST_ROW_LAST, end[0] != null && entry.index() == end[0] - 1);
                row.getElement().setAttribute("data-record-index", String.valueOf(entry.index()));
                ListState saved = savedState();
                row.setClassName(CssClasses.CLASS_ENTITY_LAST_OPENED, saved != null && Objects.equals(id.apply(entry.item()), saved.openedId()));
                if (phoneComponent == null) {
                    row.addClassName(CssClasses.CLASS_LISTING_BUNDLE);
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
            }
            // After a refresh a recycled row can keep a Lit part whose content was cleared, so it renders blank
            // (and stays at opacity 0). Whichever renderer is assigned drops such a part before it draws.
            feed.addAttachListener(event -> feed.getElement().executeJs("""
                    if (this.__feedLitGuard) { return; }
                    this.__feedLitGuard = true;
                    let d, o = Object.getPrototypeOf(this);
                    while (o && !(d = Object.getOwnPropertyDescriptor(o, 'renderer'))) { o = Object.getPrototypeOf(o); }
                    if (!d || !d.set) { return; }
                    // Preserve Vaadin's connector marker and renderer id, or its observer wraps forever.
                    const guard = r => typeof r !== 'function' ? r : Object.assign((root, list, model) => {
                        if (model && model.item !== undefined && root._$litPart$) {
                            // A fast scroll can leave a recycled element holding the controls (or a record) that its
                            // new item no longer is, so it paints a second copy.
                            const held = root.firstElementChild;
                            const hasRecord = !!held && held.hasAttribute('data-record-index');
                            if (root.children.length === 0 || (model.item.lit !== undefined
                                    && (model.item.lit ? !hasRecord : hasRecord))) {
                                delete root._$litPart$;
                                root.innerHTML = '';
                            }
                        }
                        return r.call(list, root, list, model);
                    }, r);
                    Object.defineProperty(this, 'renderer', {
                        configurable: true,
                        get() { return d.get.call(this); },
                        set(r) { d.set.call(this, guard(r)); }
                    });
                    const current = d.get.call(this);
                    if (current) { this.renderer = current; }
                    """));
            feed.setDataProvider(DataProvider.fromCallbacks(query -> {
                openedState[0] = savedState();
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
            shell.addClassNames(CssClasses.CLASS_ENTITY_LIST, CssClasses.CLASS_ENTITY_LIST_FEED_SHELL);
            controls.getChildren().filter(Fab.class::isInstance).toList().forEach(shell::add);
            phonePage = shell;
            if (mediaRow != null) {
                shell.addClassName(CssClasses.CLASS_ENTITY_LIST_MEDIA);
            }
            return shell;
        }

        private Component scrollingFeed(Div controls) {
            return scrollingFeed(controls, bundle.grid().getDataProvider());
        }

        /**
         * Phone records drawn on the client: no server component, element or listener exists per row. Only the
         * controls and the tail, which are real components, are hosted.
         */
        private Renderer<FeedEntry<T>> litFeedRenderer(LitRendererBuilder.MobileListItemBuilder.Markup<T> markup,
                FeedEntry<T> first, FeedEntry<T> last, Component controls, Component tail, Integer[] end,
                ListState[] openedState) {
            String rowClass = CssClasses.CLASS_ENTITY_LIST_ROW
                    + (phoneComponent == null && mediaRow == null ? " " + CssClasses.CLASS_LISTING_BUNDLE : "");
            StringBuilder row = new StringBuilder("<div class=\"").append(rowClass)
                    .append(" ${item.rc}\" data-record-index=\"${item.ri}\"");
            if (onOpen != null) {
                row.append(" role=\"link\" tabindex=\"0\"")
                        .append(" @click=\"${e => { const path = e.composedPath(); if (!path.slice(0, path.indexOf(e.currentTarget))")
                        .append(".some(n => n.matches && n.matches('a, button, input, select, textarea, [role=button], [role=link]'))) openRow(); }}\"")
                        .append(" @keydown=\"${e => { if (e.target === e.currentTarget && (e.key === 'Enter' || e.key === ' '))")
                        .append(" { e.preventDefault(); openRow(); } }}\"");
            }
            row.append(">").append(markup.template()).append("</div>");
            var renderer = new FeedRowRenderer<FeedEntry<T>>(
                    entry -> entry == first ? controls : entry == last ? tail : null, row.toString());
            renderer.withProperty(FeedRowRenderer.RECORD, entry -> entry.item() != null);
            renderer.withProperty("ri", entry -> entry.item() == null ? null : String.valueOf(entry.index()));
            renderer.withProperty("rc", entry -> {
                if (entry.item() == null) {
                    return null;
                }
                ListState state = openedState[0];
                return (entry.index() == 0 ? CssClasses.CLASS_ENTITY_LIST_ROW_FIRST + " " : "")
                        + (end[0] != null && entry.index() == end[0] - 1
                                ? CssClasses.CLASS_ENTITY_LIST_ROW_LAST + " " : "")
                        + (state != null && Objects.equals(id.apply(entry.item()), state.openedId())
                                ? CssClasses.CLASS_ENTITY_LAST_OPENED : "");
            });
            markup.properties().forEach((name, provider) -> renderer.withProperty(name,
                    entry -> entry.item() == null ? null : provider.apply(entry.item())));
            if (onOpen != null) {
                renderer.withFunction("openRow", entry -> open(entry.item()));
            }
            return renderer;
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
            session.setAttribute(stateKey(), new ListState(filter, search, size, page, sort, phoneSort, id.apply(item), -1));
        }

        /**
         * Applies the kept search, order and page to the table just built; the page is not counted again.
         */
        private void restore(ListState state) {            bundle.getSearchOptional().ifPresent(f -> {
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
            if (!mobile && bundle.bar() != null && state.openedIndex() >= 0 && state.search().isEmpty()) {
                bundle.bar().restorePage(state.openedIndex() / bundle.bar().getPageSize() + 1);
            } else if (!mobile && state.page() > 1 && bundle.bar() != null) {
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
            page.addClassName(CssClasses.CLASS_ENTITY_LIST);
            if (mediaRow != null) {
                page.addClassName(CssClasses.CLASS_ENTITY_LIST_MEDIA);
            }
            if (mobile) {
                phonePage = page;
            }
            page.addClassName(CssClasses.CLASS_ENTITY_LIST_COMPOSED);
            caption = null;
            boolean withSearch = layoutItems.stream().anyMatch(i -> "search".equals(i.part()));
            int order = 0;
            for (LayoutItem item : layoutItems) {
                order += 10;
                Component block = null;
                if (item.custom() != null) {
                    block = new Div(item.custom().get());
                    block.addClassNames(CssClasses.CLASS_ENTITY_LIST_BLOCK);
                } else if (item.slot() != null) {
                    Supplier<Component> slot = (mobile ? phoneSlots : desktopSlots).get(item.slot());
                    if (slot != null) {
                        block = new Div(Objects.requireNonNull(slot.get(),
                                "The component supplier for slot '" + item.slot() + "' returned null"));
                        block.addClassNames(CssClasses.CLASS_ENTITY_LIST_BLOCK);
                    }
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
                        block.getElement().getStyle().set("--entity-list-block-order", String.valueOf(order));
                    }
                    page.add(block);
                }
            }
            if (mobile) {
                if (onCreate != null && !ios()) {
                    page.add(Components.fab(LucideIcon.PLUS).extended(createLabel).onClick(e -> onCreate.run()).build());
                }
            }
            return page;
        }

        // ------------------------------------------------ parts a ListRenderer places

        @Override
        public Component top() {
            return top == null ? null : topComponent();
        }

        @Override
        public Component chips() {
            return filters.size() > 1 ? toolbar() : null;
        }

        @Override
        public Component caption() {
            return results();
        }

        @Override
        public Component table() {
            return table(true);
        }

        @Override
        public Component createButton() {
            return onCreate != null && !ios()
                   ? Components.fab(LucideIcon.PLUS).extended(createLabel).onClick(e -> onCreate.run()).build() : null;
        }

        @Override
        public boolean media() {
            return mediaRow != null;
        }

        @Override
        public void markPhonePage(Div page) {
            phonePage = page;
        }

        @Override
        public Component statistics() {
            Supplier<Component> supplier = mobile ? phoneStats : stats;
            if (supplier == null) {
                return null;
            }
            Component content = supplier.get();
            if (!mobile) {
                return content;
            }
            Div block = new Div(content);
            block.addClassName(CssClasses.CLASS_ENTITY_LIST_BLOCK);
            return block;
        }

        /**
         * The caller's component under the header, in a wrapper that carries the platform gutter on a phone.
         */
        private Component topComponent() {
            Div wrapper = new Div(top.get());
            wrapper.addClassName(CssClasses.CLASS_ENTITY_LIST_TOP);
            return wrapper;
        }

        /**
         * The row count of the selected filter, e.g. "7 customers".
         */
        private void refreshCaption() {
            if (caption != null) {
                long count = counter.applyAsLong(chipFilter());
                String noun = itemNoun();
                caption.setText(count < 0 ? noun : count + " " + noun);
            }
        }

        private Component results() {
            caption = new Span();
            caption.addClassName(CssClasses.CLASS_ENTITY_LIST_CAPTION);
            refreshCaption();
            if (sortOptions.isEmpty()) {
                return caption;
            }
            var button = Components.button().text(phoneSort).icon(LucideIcon.ARROW_UP_DOWN)
                    .ariaLabel(UIUtils.translate("Sort records", "entity_list.sort")).tertiary().build();
            var menu = new com.vaadin.flow.component.contextmenu.ContextMenu(button);
            menu.setOpenOnClick(true);
            sortOptions.forEach((label, expression) -> menu.addItem(label, event -> {
                phoneSort = label;
                button.setText(label);
                bundle.selector().resetToPage1();
            }));
            Div result = new Div(caption, button);
            result.addClassName(CssClasses.CLASS_ENTITY_LIST_RESULTS);
            return result;
        }

        // -------------------------------------------------------------- desktop

        @Override
        public Component header() {
            long total = counter.applyAsLong(null);
            MaterialHeader header = DefaultEntityListBuilder.this.header == null
                                    ? Components.materialHeader()
                                            .headline(title, total < 0 ? new Span() : new Span(total + " total")).build()
                                    : Objects.requireNonNull(DefaultEntityListBuilder.this.header.apply(total),
                                                             "header function must return a MaterialHeader");
            header.setViewMode(ViewModeContext.getCurrent());
            if (mobile) {
                // The side navigation drawer remains available alongside the bottom tab bar on both platforms.
                header.addToLeading(new DrawerToggle());
            }
            List<Component> trailing = new ArrayList<>();
            if (mobile && !ios()) {
                // Android: search opens from this icon; iOS always shows the field and has no icon
                Div searchToggle = new Div(Components.button().icon(LucideIcon.SEARCH).tertiary().ariaLabel(UIUtils.translate("Search", "grid_toolbar.search_aria"))
                                                   .withClickListener(e -> phonePage.getClassNames().set(
                                                                                                         CssClasses.CLASS_ENTITY_LIST_SEARCHING,
                                                                                                         !phonePage.hasClassName(CssClasses.CLASS_ENTITY_LIST_SEARCHING)))
                                                   .build());
                searchToggle.addClassName(CssClasses.CLASS_ENTITY_LIST_SEARCH_TOGGLE);
                trailing.add(searchToggle);
            }
            if (onCreate != null && ios()) {
                // iOS uses a header action; Android keeps one FAB and adapts it to compact viewports.
                Div add = new Div(Components.button().icon(LucideIcon.PLUS).tertiary().ariaLabel(createLabel)
                                          .withClickListener(e -> onCreate.run()).build());
                add.addClassName(CssClasses.CLASS_ENTITY_LIST_ADD);
                trailing.add(add);
            }
            if (onCreate != null && !mobile) {
                trailing.add(Components.button().text(createLabel).icon(LucideIcon.PLUS).primary()
                                     .withClickListener(e -> onCreate.run()).build());
            }
            // joins the header's own overflow menu instead of adding a second one
            header.addOverflowAction(LucideIcon.REFRESH_CW, UIUtils.translate("Refresh", "entity_list.refresh"),
                    this::refresh);
            menuActions.forEach(a -> header.addOverflowAction(a.icon(), a.label(), a.handler()));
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
            chips.addClassName(CssClasses.CLASS_ENTITY_LIST_TOOLBAR);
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
                    return rows.fetch(query.getOffset(), query.getLimit(), searchText, combine(f),
                            orDefault(mobile && !sortOptions.isEmpty() ? sortOptions.get(phoneSort) : sort));
                } catch (RuntimeException e) {
                    fetchFailed(e);
                    return java.util.stream.Stream.empty();
                }
            });
            if (!mobileRows && !skip("actions")) { // TEMP-MEASURE
                addRowActions(builder);
            }
            builder.withListingPostProcessor(listing -> {
                if (onOpen != null) {
                    // rows open a detail: show the hand pointer (rule in pagination.css)
                    listing.hasStyle().ifPresent(style -> style.addClassName(CssClasses.CLASS_LISTING_BUNDLE_CLICKABLE));
                }
                formatColumns(listing.getAllColumns());
                if (columnStyler != null) {
                    // the actions column is the framework's: the caller's styler must not resize it
                    columnStyler.accept(listing.getAllColumns().stream()
                                                .filter(c -> !"__actions".equals(c.getKey())).map(c -> (Grid.Column<T>) c).toList());
                }
            });
            bundle = builder.build();
            if (onRefresh != null) {
                final ListingBundle<T> built = bundle;
                built.onRefresh(reload -> onRefresh.accept(
                        () -> built.getUI().ifPresent(ui -> ui.access(() -> refreshHook.run()))));
            }
            // a chip or the phone's own search field filters outside the bundle's toolbar
            bundle.setExternalFilter(() -> chipFilter() != null || !text.isBlank());
            if (mobileRows) {
                bundle.listing().showMobileColumn(true);
            }
            if (saved != null) {
                restore(saved);
                final Object openedId = saved.openedId();
                // the row the user came from keeps a mark; ids are compared, so no row is looked up
                bundle.markRows(CssClasses.CLASS_ENTITY_LAST_OPENED, item -> Objects.equals(id.apply(item), openedId));
            }
            bundle.addClassName(CssClasses.CLASS_ENTITY_LIST_CARD);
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
                Components.notification().error().text(AccessPolicy.DENIED_MESSAGE).open();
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
            builder.withRowActionsIcon(LucideIcon.ELLIPSIS);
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
