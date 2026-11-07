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
package com.iyensoft.vaadin.flow.internal.components.entity;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Stream;

import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.Chip;
import com.iyensoft.vaadin.flow.components.ChipGroup;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.iyensoft.vaadin.flow.components.ListingBundleBuilder;
import com.iyensoft.vaadin.flow.components.Responsive;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.data.renderer.Renderer;

/**
 * Reusable base for entity list screens: a header, a KPI strip, filter chips with counts and a paged
 * listing, plus a floating add button on touch layouts.
 *
 * <p>The base owns the wiring between the chips and the listing: choosing a chip re-queries the listing with
 * that chip's {@link QueryFilter} combined with the search text and the filter panel filter. Subclasses
 * describe the entity ({@link #title()}, {@link #stats()}, {@link #filters()}, {@link #fetch}) and call
 * {@link #configureList(Consumer)} from their constructor, once their dependencies are assigned.</p>
 *
 * <p>The layout is decided once from {@link ViewModeContext#getCurrent()}: desktop shows the KPI strip and a
 * header action; mobile shows the compact header, the chips and a floating add button.</p>
 *
 * @param <T> entity type
 * @since 12.0.1
 */
public abstract class EntityListView<T> extends Div {

    /**
     * A KPI card shown above the listing on desktop layouts.
     *
     * @param label  card heading
     * @param value  main value
     * @param detail supporting text, may be {@code null}
     * @param icon   card icon
     * @param accent accent colour, may be {@code null}
     */
    public record Stat(String label, String value, String detail, VaadinIcon icon, Highlight.AccentColor accent) {
    }

    /**
     * A filter chip. A {@code null} filter selects every row.
     *
     * @param label  chip text
     * @param count  number of rows the chip selects
     * @param filter filter applied to the listing query, or {@code null}
     */
    public record Filter(String label, long count, QueryFilter filter) {
    }

    private final Class<T> entityType;
    private transient ListingBundle<T> bundle;
    private ChipGroup chips;
    private QueryFilter chipFilter;
    private transient Consumer<ListingBundleBuilder<T>> listingConfig;
    private boolean builtMobile;

    protected EntityListView(Class<T> entityType) {
        this.entityType = Objects.requireNonNull(entityType, "Entity type must not be null");
        setSizeFull();
    }

    /**
     * Builds and installs the page.
     *
     * @param listing configures the listing columns, headers and mobile renderer; the fetch callback is
     *                installed by this base
     */
    protected final void configureList(Consumer<ListingBundleBuilder<T>> listing) {
        Objects.requireNonNull(listing, "Listing configuration must not be null");
        if (bundle != null) {
            throw new IllegalStateException("List is already configured");
        }
        this.listingConfig = listing;
        build(ViewModeContext.getCurrent());
        // the viewport size reaches the server after the constructor ran: rebuild if the first guess was wrong
        ViewModeContext.bind(this, current -> {
            if (current.isMobile() != builtMobile) {
                removeAll();
                build(current);
            }
        });
    }

    private void build(ViewMode mode) {
        builtMobile = mode.isMobile();
        Consumer<ListingBundleBuilder<T>> listing = listingConfig;
        List<Filter> filters = filters();
        chipFilter = filters.isEmpty() ? null : filters.get(0).filter();

        ListingBundleBuilder<T> builder = Components.listing(entityType)
                .viewModeSupplier(ViewModeContext::getCurrent)
                .fetch((query, text, filter, sort) -> fetch(query.getOffset(), query.getLimit(), text,
                        combine(chipFilter, filter), sort));
        listing.accept(builder);
        // Without a mobile column, showMobileColumn() would treat the first real column as one and hide it.
        boolean hasMobileColumn = false;
        if (mode.isMobile()) {
            Renderer<T> row = mobileRow();
            if (row != null) {
                builder.mobileViewColumn(row);
                hasMobileColumn = true;
            }
        }
        bundle = builder.build();
        if (hasMobileColumn) {
            bundle.listing().showMobileColumn(true);
        }

        add(header(mode));
        if (!mode.isMobile()) {
            List<Stat> stats = stats();
            if (!stats.isEmpty()) {
                add(statStrip(stats));
            }
        }
        if (!filters.isEmpty()) {
            add(chips(filters));
        }
        add(bundle);
        if (mode.isMobile()) {
            add(Components.fab(VaadinIcon.PLUS).onClick(e -> onCreate()).build());
        }
    }

    /**
     * Page heading.
     */
    protected abstract String title();

    /**
     * Supporting line under the heading, e.g. a count and totals. {@code null} for none.
     */
    protected String summary() {
        return null;
    }

    /**
     * Text of the create action.
     */
    protected String createLabel() {
        return "New";
    }

    /**
     * KPI cards for the desktop layout.
     */
    protected List<Stat> stats() {
        return List.of();
    }

    /**
     * Filter chips. The first chip is selected initially.
     */
    protected List<Filter> filters() {
        return List.of();
    }

    /**
     * Fetches one page of rows.
     *
     * @param filter chip filter combined with the filter panel filter, may be {@code null}
     */
    protected abstract Stream<T> fetch(int offset, int limit, String text, QueryFilter filter, QuerySort sort);

    /**
     * Row renderer used instead of the grid columns on mobile layouts, {@code null} to keep the columns.
     */
    protected Renderer<T> mobileRow() {
        return null;
    }

    /**
     * Invoked by the create action.
     */
    protected abstract void onCreate();

    /**
     * Returns the built listing.
     */
    protected final ListingBundle<T> getListing() {
        if (bundle == null) {
            throw new IllegalStateException("List has not been configured");
        }
        return bundle;
    }

    private Component header(ViewMode mode) {
        var header = Components.materialHeader().viewMode(mode).headline(title());
        String summary = summary();
        if (summary != null) {
            header.subtitle(new Span(summary));
        }
        if (!mode.isMobile()) {
            header.trailing(Components.button().text(createLabel()).icon(VaadinIcon.PLUS.create())
                    .withThemeVariants(com.vaadin.flow.component.button.ButtonVariant.LUMO_PRIMARY)
                    .onClick(e -> onCreate()).build());
        }
        return header.build();
    }

    private Component statStrip(List<Stat> stats) {
        Component[] tiles = stats.stream().map(this::tile).toArray(Component[]::new);
        return Responsive.statRow(tiles).build();
    }

    private Component tile(Stat stat) {
        var tile = Components.highlight(stat.label(), stat.value())
                .prefix(Components.iconBadge(stat.icon().create()).build());
        if (stat.detail() != null) {
            tile.details(new Span(stat.detail()));
        }
        if (stat.accent() != null) {
            tile.accentColor(stat.accent());
        }
        return tile.build();
    }

    private Component chips(List<Filter> filters) {
        chips = ChipGroup.create().wrap();
        for (int i = 0; i < filters.size(); i++) {
            Filter filter = filters.get(i);
            chips.addChip(Chip.of(filter.label(), filter.count()), i == 0);
        }
        chips.onSelect(event -> {
            int index = chips.getChips().indexOf(event.getChip());
            chipFilter = index < 0 ? null : filters.get(index).filter();
            bundle.listing().refresh();
        });
        return chips;
    }

    private static QueryFilter combine(QueryFilter first, QueryFilter second) {
        if (first == null) {
            return second;
        }
        return second == null ? first : first.and(second);
    }
}
