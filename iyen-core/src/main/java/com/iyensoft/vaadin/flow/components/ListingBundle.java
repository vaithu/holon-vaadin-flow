/*
 * Copyright 2016-2017 Axioma srl.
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
package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.BeanListing;
import com.holonplatform.vaadin.flow.components.PropertyListing;
import com.holonplatform.vaadin.flow.components.ItemListing;
import com.holonplatform.vaadin.flow.components.ItemListingMatrix;

import com.holonplatform.core.internal.utils.FormatUtils;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.SingleSelect;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.data.provider.ListDataProvider;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridSortOrder;
import com.vaadin.flow.component.grid.FooterRow;
import com.vaadin.flow.component.html.Div;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.SortDirection;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.function.SerializablePredicate;
import com.vaadin.flow.function.SerializableSupplier;
import com.iyensoft.vaadin.flow.internal.components.builders.ListingQueryContextTracker;
import org.vaadin.lineawesome.LineAwesomeIcon;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Assembled result of {@code ListingBundleBuilder#build()} or
 * {@code PropertyListingBundleBuilder#build()}.
 *
 * <p>Works identically for both {@link BeanListing} and {@link PropertyListing} — the
 * {@link #listing()} accessor returns the underlying {@link ItemListing} in both cases.</p>
 *
 * <p>{@code ListingBundle} extends {@link com.vaadin.flow.component.Composite Composite&lt;Div&gt;} and
 * self-assembles toolbar, grid, and footer in its constructor — just add the bundle directly to your
 * view layout:</p>
 *
 * <pre>{@code
 * // Bean listing — just add the bundle; toolbar + grid + footer are already assembled inside it
 * var bundle = Components.listing(Product.class)
 *     .columns("id", "name", "category", "price")
 *     .search("Search products…")
 *     .fetch((q, text, sort) -> service.fetch(q, text, sort))
 *     .build();
 *
 * add(bundle);  // that's all — no need to call toolbar()/grid()/footer() manually
 *
 * // Property listing
 * var bundle = Components.listing(NAME, CATEGORY, PRICE)
 *     .header(NAME, "Product Name")
 *     .search("Search…")
 *     .fetch((q, text, sort) -> service.fetch(q, text, sort))
 *     .build();
 *
 * add(bundle);
 *
 * // Only call toolbar()/grid()/footer() individually when you need to place the three
 * // pieces in different slots of your layout (e.g. toolbar inside an AppLayout header):
 * add(bundle.toolbar());
 * setContent(bundle.grid());
 * }</pre>
 *
 * @param <T> item type ({@code Product} for BeanListing; {@code PropertyBox} for PropertyListing)
 * @since 10.0.1
 */
@StyleSheet("context://layout.css")
@StyleSheet("context://utilities.css")
@StyleSheet("context://buttons.css")
@StyleSheet("context://toolbar.css")
@StyleSheet("context://menu.css")
@StyleSheet("context://mobile-grid.css")
@StyleSheet("context://master-detail-v2.css")
@StyleSheet("context://document-row-lit-renderer.css")
@StyleSheet("context://mobile-list-lit-renderer.css")
@StyleSheet("context://action-menu-lit-renderer.css")
@StyleSheet("context://listing-bundle.css")
@StyleSheet("context://filter-panel.css")
public final class ListingBundle<T> extends Div {

    /** Semantic presentation for ordinary, section, subtotal and intermediate total body rows. */
    public enum RowVariant {
        STANDARD, SECTION, SUBTOTAL, TOTAL
    }

    private SerializableSupplier<Map<String, String>> summaryFooterSupplier;
    private FooterRow summaryFooterRow;

    // Sort dialog constants
    private static final String SORT_DIR_ASCENDING = "Ascending";
    private static final String SORT_DIR_DESCENDING = "Descending";

    private final ItemListing<T, ?> listing;
    private final ItemListingPaginationBar<T, ?> bar;
    private final ItemListingPageSizeSelector<T, ?> selector;
    /**
     * {@code null} when {@code withFilterPanel()} was not called on the builder.
     */
    private final DynamicFilterPanel<T> filterPanel;
    /**
     * Cached plain title label, created lazily.
     */
    private Component headerTitle;
    /**
     * Whether the grid is currently in paginated mode (true) or default virtual scroll mode (false). Default is virtual scroll.
     */
    private boolean paginatedMode;
    /**
     * Cached toolbar so repeated access returns the same instance.
     */
    private GridToolbar gridToolbar;
    /**
     * Cached footer div so visibility can be toggled.
     */
    private Div footerDiv;
    /**
     * Shown when the dataset is genuinely empty (no search/filter active). {@code null} = feature disabled.
     */
    private final Empty emptyState;
    /**
     * Shown when search/filter is active but yields no results. {@code null} = feature disabled.
     */
    private final Empty noResultsState;
    private Div emptyStateWrapper;
    private final ListingQueryContextTracker queryContextTracker;
    /** Tells whether something outside the toolbar filters the data, e.g. a chip rail. Null when nothing does. */
    private java.util.function.BooleanSupplier externalFilter;

    public ListingBundle(ItemListing<T, ?> listing,
                         ItemListingPaginationBar<T, ?> bar,
                         ItemListingPageSizeSelector<T, ?> selector,
                         GridToolbar toolbar,
                         DynamicFilterPanel<T> filterPanel,
                         String title,
                         boolean paginatedMode,
                         Empty emptyState,
                         Empty noResultsState,
                         ListingQueryContextTracker queryContextTracker) {
        super();
        this.listing = listing;
        this.bar = bar;
        this.selector = selector;
        this.filterPanel = filterPanel;
        this.paginatedMode = paginatedMode;
        this.emptyState = emptyState;
        this.noResultsState = noResultsState;
        this.queryContextTracker = queryContextTracker;

        // When explicitly starting in paginated mode, switch the selector (which defaults to
        // virtual-scroll) so the first data fetch uses page-based offsets and fixed count.
        if (paginatedMode && selector != null) {
            selector.setPaginatedMode(true);
        }
        // Make the grid fill its container by default — avoids every view having
        // to set width/flex manually. The rule lives in pagination.css.
        Grid<T> grid = listing.getGrid();
        grid.addClassName(CssClasses.CLASS_LISTING_BUNDLE_GRID);
        grid.setColumnReorderingAllowed(true);


        if (title != null) {
            headerTitle = Components.h2()
                    .text(title)
                    .styleName(CssClasses.CLASS_LISTING_HEADER_TITLE)
                    .build();
            add(headerTitle);
        }

        if (emptyState != null || noResultsState != null) {
            if (emptyState != null && noResultsState != null) {
                // Both states: the Grid's one empty-state slot is occupied by a wrapper that onDataFetched()
                // fills with the state to show. It stays empty (and neither state is mounted) until the first
                // backend fetch has reported its actual row count.
                emptyStateWrapper = Components.div()
                        .styleName(CssClasses.CLASS_LISTING_EMPTY_STATE_WRAPPER)
                        .build();
                listing.setEmptyStateComponent(emptyStateWrapper);
            } else {
                // Single state: keep it hidden until the first backend fetch reports zero rows.
                Empty state = emptyState != null ? emptyState : noResultsState;
                state.setVisible(false);
                listing.setEmptyStateComponent(state);
            }
        }

        gridToolbar = toolbar;
        if (selector != null) {
            gridToolbar.addComponentAsFirst(selector);
        }

        // Configure options menu - set what features are available
//        var grid = (Grid<T>) listing.getComponent();
        var managedColumns = getManagedColumns(listing);
        boolean hasColumnManagement = managedColumns.size() > 1;

        gridToolbar.enableOptionsMenu();
        gridToolbar.refresh(true);
        gridToolbar.sort(hasColumnManagement);
        gridToolbar.resetColumnWidths(hasColumnManagement);
        gridToolbar.showHideColumns(hasColumnManagement);
        gridToolbar.viewModeToggle(true);

        // Now add the actual implementations in the options menu
        if (gridToolbar.isFilterEnabled()) {
            // The funnel button opens the filter panel in the mode it was configured with; "Advanced Search" opens the
            // same panel with a per-row AND / OR connector and NOT toggle.
            if (filterPanel != null) {
                final boolean configuredMode = filterPanel.isAdvancedMode();
                gridToolbar.getFilterButton().addClickListener(e -> filterPanel.setAdvancedMode(configuredMode));
                gridToolbar.addOptionsMenuAction(LineAwesomeIcon.FILTER_SOLID.create(), "Advanced Search",
                                                 "grid_toolbar.options_advanced_search",
                                                 () -> {
                                                     filterPanel.setAdvancedMode(true);
                                                     gridToolbar.openFilterDialog();
                                                 });
            }
        }

        if (gridToolbar.isRefreshEnabled()) {
            gridToolbar.addOptionsMenuAction(LineAwesomeIcon.SYNC_SOLID.create(), "Refresh",
                                             "grid_toolbar.options_refresh",
                                             () -> {
                                                 if (refreshStarter != null) {
                                                     refreshStarter.accept(this::reloadNow);
                                                     return;
                                                 }
                                                 reloadNow();
                                             });
        }

        if (gridToolbar.isSortEnabled()) {
            gridToolbar.addOptionsMenuAction(LineAwesomeIcon.SORT_SOLID.create(), "Sort…",
                                             "grid_toolbar.options_sort",
                                             () -> openSortDialog(listing, managedColumns));
        }

        if (gridToolbar.isResetColumnWidthsEnabled()) {
            gridToolbar.addOptionsMenuAction(LineAwesomeIcon.COMPRESS_ARROWS_ALT_SOLID.create(),
                                             "Reset column widths", "grid_toolbar.options_reset_widths",
                                             () -> managedColumns.forEach(col -> col.setAutoWidth(true)));
        }

        if (gridToolbar.isShowHideColumnsEnabled()) {
            gridToolbar.addOptionsMenuAction(LineAwesomeIcon.COLUMNS_SOLID.create(), "Show/Hide columns…",
                                             "grid_toolbar.options_show_hide",
                                             () -> openShowHideColumnsDialog(getManagedColumns(listing.getGrid())));
        }

        if (gridToolbar.isViewModeToggleEnabled()) {
            gridToolbar.addOptionsMenuAction(LineAwesomeIcon.TH_LARGE_SOLID.create(), "Toggle view mode",
                                             "grid_toolbar.options_view_mode",
                                             this::toggleViewMode);
        }

        add(gridToolbar, listing.getComponent());
        footer();
        syncFooter();
        if (listing.getComponent() instanceof ItemListingMatrix<?, ?> matrixView) {
            matrixView.getModeSwitch().addValueChangeListener(e -> syncFooter());
        }

        Components.configure(this)
                .styleName(CssClasses.CLASS_LISTING_BUNDLE);

    }

    /**
     * Sets the grid header component, adding it as the first child of the ListingBundle.
     */
    public void setGridHeader(Component header) {
        if (header != null) {
            this.headerTitle = header;
            addComponentAsFirst(header);
        }
    }

    // ── Accessors ──────────────────────────────────────────────────────────

    /**
     * The underlying {@link ItemListing} ({@link BeanListing} or {@link PropertyListing}).
     * Cast to the specific subtype when you need listing-specific methods.
     */
    public ItemListing<T, ?> listing() {return listing;}

    /**
     * The pagination bar.
     */
    public ItemListingPaginationBar<T, ?> bar() {return bar;}

    /**
     * The underlying grid component.
     */
    public Grid<T> grid() {
        return listing.getGrid();
    }

    /**
     * Enables or disables automatic width for the column identified by its key.
     *
     * @param column the column key
     * @param autoWidth whether the grid should size the column automatically
     * @return this bundle
     * @throws IllegalArgumentException if no column has the given key
     */
    public ListingBundle<T> autoWidth(String column, boolean autoWidth) {
        Objects.requireNonNull(column, "column must not be null");
        Grid.Column<T> gridColumn = grid().getColumnByKey(column);
        if (gridColumn == null) {
            throw new IllegalArgumentException("Unknown listing column: " + column);
        }
        gridColumn.setAutoWidth(autoWidth);
        return this;
    }

    /**
     * Enables automatic width for the column identified by its key.
     *
     * @param column the column key
     * @return this bundle
     */
    public ListingBundle<T> autoWidth(String column) {
        return autoWidth(column, true);
    }

    /**
     * Enables automatic width for every grid column.
     *
     * @return this bundle
     */
    public ListingBundle<T> columnsAutoWidth() {
        grid().getColumns().forEach(column -> column.setAutoWidth(true));
        return this;
    }

    /**
     * Styles body rows semantically. Replaces the grid's row part-name generator, not column part generators.
     * Cells remain ordinary Grid cells, including on touch devices.
     */
    public ListingBundle<T> rowVariants(SerializableFunction<T, RowVariant> generator) {
        Objects.requireNonNull(generator, "row variant generator must not be null");
        this.variantPartNames = item -> switch (Objects.requireNonNull(generator.apply(item),
                "row variant must not be null")) {
            case STANDARD -> "";
            case SECTION -> "listing-section";
            case SUBTOTAL -> "listing-subtotal";
            case TOTAL -> "listing-total";
        };
        applyRowPartNames();
        return this;
    }

    /**
     * Adds a part name to the body rows that satisfy {@code marked}, next to any row variant part name. The predicate
     * is read when a row is rendered, so changing what it tests and refreshing the rows is enough to move the mark.
     */
    public ListingBundle<T> markRows(String partName, SerializablePredicate<T> marked) {
        Objects.requireNonNull(partName, "part name must not be null");
        Objects.requireNonNull(marked, "predicate must not be null");
        this.markedPartName = partName;
        this.markedRows = marked;
        applyRowPartNames();
        return this;
    }

    private void applyRowPartNames() {
        final SerializableFunction<T, String> variants = variantPartNames;
        final SerializablePredicate<T> marked = markedRows;
        final String markedPart = markedPartName;
        grid().setPartNameGenerator(item -> {
            String variant = variants == null ? "" : variants.apply(item);
            if (marked != null && marked.test(item)) {
                return variant.isEmpty() ? markedPart : variant + " " + markedPart;
            }
            return variant;
        });
    }

    private SerializableFunction<T, String> variantPartNames;
    private SerializablePredicate<T> markedRows;
    private String markedPartName;

    /** Colors a semantic body row type; null restores its neutral presentation. */
    public ListingBundle<T> rowAccent(RowVariant variant, Highlight.AccentColor accent) {
        Objects.requireNonNull(variant, "row variant must not be null");
        if (variant == RowVariant.STANDARD) {
            throw new IllegalArgumentException("Row accents require SECTION, SUBTOTAL or TOTAL");
        }
        setAccent("--listing-" + variant.name().toLowerCase(java.util.Locale.ROOT) + "-color", accent);
        return this;
    }

    /** Colors the final footer independently of intermediate body totals. */
    public ListingBundle<T> summaryFooterAccent(Highlight.AccentColor accent) {
        setAccent("--listing-summary-color", accent);
        return this;
    }

    private void setAccent(String property, Highlight.AccentColor accent) {
        if (accent == null) {
            grid().getStyle().remove(property);
            return;
        }
        String token = switch (accent) {
            case SUCCESS -> "--ok-dark";
            case WARNING -> "--warn-text";
            case ERROR -> "--err-text";
            case INFO -> "--brand-text";
            default -> throw new IllegalArgumentException("Listing accents require SUCCESS, WARNING, ERROR or INFO");
        };
        grid().getStyle().set(property,
                "color-mix(in srgb, var(" + token + ") 85%, var(--text-primary))");
    }

    /**
     * Installs one report-wide Grid footer, independent of pagination, sorting and search.
     * Reconfiguring replaces its values rather than appending another footer row.
     */
    public ListingBundle<T> summaryFooter(SerializableSupplier<Map<String, String>> supplier) {
        summaryFooterSupplier = Objects.requireNonNull(supplier, "summary footer supplier must not be null");
        refreshSummaryFooter();
        return this;
    }

    /** What the toolbar Refresh does when the caller took it over; null for the default reload. */
    private transient java.util.function.Consumer<Runnable> refreshStarter;

    /**
     * Takes over the toolbar Refresh action. The starter receives the reload to run when its own work is done, so
     * a slow refresh (a new read of a remote system) can run off the screen and fill it in when it ends.
     *
     * @param starter the starter, or null for the default reload
     * @return this bundle
     */
    public ListingBundle<T> onRefresh(java.util.function.Consumer<Runnable> starter) {
        this.refreshStarter = starter;
        return this;
    }

    private void reloadNow() {
        refreshSummaryFooter();
        listing.getDataProvider().refreshAll();
    }

    /** Re-reads the service summary. Also called by the toolbar Refresh action and {@link #refreshOn}. */
    public void refreshSummaryFooter() {
        if (summaryFooterSupplier == null) return;
        Map<String, String> values = Map.copyOf(Objects.requireNonNull(summaryFooterSupplier.get(),
                "summary footer values must not be null"));
        values.keySet().forEach(key -> {
            if (grid().getColumnByKey(key) == null) {
                throw new IllegalArgumentException("Unknown summary footer column: " + key);
            }
        });
        if (summaryFooterRow == null) {
            summaryFooterRow = grid().appendFooterRow();
        }
        for (var column : grid().getColumns()) {
            column.setFooterPartName("listing-summary");
            String key = column.getKey();
            summaryFooterRow.getCell(column).setText(key == null ? "" : values.getOrDefault(key, ""));
        }
    }

    /**
     * Returns the criteria used by the most recent managed fetch.
     */
    public ListingQueryContext queryContext() {
        return queryContextTracker.current();
    }

    /**
     * The toolbar container.
     */
    public Div toolbar() {
        return gridToolbar;
    }

    /**
     * The footer container.
     */
    public Div footer() {
        return createFooter();
    }

    /**
     * Optional access to the search field, backed by the {@link GridToolbar}'s own search input.
     */
    public Optional<TextField> getSearchOptional() {
        return Optional.ofNullable(gridToolbar).map(GridToolbar::getSearchField);
    }

    /**
     * Optional access to the filter panel.
     */
    public Optional<DynamicFilterPanel<T>> getFilterPanelOptional() {
        return Optional.ofNullable(filterPanel);
    }

    /**
     * The page-size selector (also owns the data binding in managed-fetch mode).
     */
    public ItemListingPageSizeSelector<T, ?> selector() {return selector;}

    /**
     * Refreshes managed data from the first page when external criteria change.
     * Resets a previously discovered zero-row count; the effect pauses while detached.
     *
     * @return this bundle
     */
    public ListingBundle<T> refreshOn(com.vaadin.flow.signals.Signal<?>... dependencies) {
        var signals = List.of(dependencies);
        if (signals.isEmpty()) {
            throw new IllegalArgumentException("At least one refresh signal is required");
        }
        com.vaadin.flow.signals.Signal.effect(this, () -> {
            signals.forEach(com.vaadin.flow.signals.Signal::get);
            refreshSummaryFooter();
            selector.resetToPage1();
        });
        return this;
    }

    /**
     * Adds an item click listener to the grid and applies a pointer cursor CSS class
     * so the user gets visual feedback that rows are clickable.
     *
     * @param listener the click listener
     */
    public void addItemClickListener(com.vaadin.flow.component.ComponentEventListener<com.vaadin.flow.component.grid.ItemClickEvent<T>> listener) {
        listing.addItemClickListener(listener);
        listing.hasStyle().ifPresent(style -> style.addClassName(CssClasses.CLASS_LISTING_BUNDLE_CLICKABLE));
    }

    // ── Empty state ────────────────────────────────────────────────────────

    /**
     * Declares a filter that lives outside the bundle (a chip rail, the search field of the host screen), so that
     * an empty result under it shows the no-results state instead of the empty-dataset state.
     *
     * @param externalFilter true while that filter is active
     */
    public void setExternalFilter(java.util.function.BooleanSupplier externalFilter) {
        this.externalFilter = externalFilter;
    }

    /**
     * Called by {@link ItemListingPageSizeSelector} after each managed fetch with the
     * actual item count returned by the backend.
     *
     * <p>Determines which component to show:</p>
     * <ul>
     *   <li>{@code count > 0} — grid visible, both empty states hidden</li>
     *   <li>{@code count == 0} + search or filter active — {@code noResultsState} shown
     *       (falls back to {@code emptyState} if {@code noResultsState} is null)</li>
     *   <li>{@code count == 0} + no active search/filter — {@code emptyState} shown
     *       (falls back to {@code noResultsState} if {@code emptyState} is null)</li>
     * </ul>
     *
     * @param count number of items returned by the last fetch (0 = empty)
     */
    public void onDataFetched(int count) {
        if (emptyState == null && noResultsState == null) return;

        boolean isEmpty = count == 0;

        Empty toShow = null;
        if (isEmpty) {
            boolean filtered = isFiltered();
            if (filtered && noResultsState != null) {
                toShow = noResultsState;
            } else if (!filtered && emptyState != null) {
                toShow = emptyState;
            } else {
                // One state configured: show whichever is available
                toShow = emptyState != null ? emptyState : noResultsState;
            }
        }

        if (emptyStateWrapper != null) {
            if (toShow == null || toShow.getParent().orElse(null) != emptyStateWrapper) {
                emptyStateWrapper.removeAll();
                if (toShow != null) {
                    emptyStateWrapper.add(toShow);
                }
            }
            return;
        }
        if (emptyState != null) emptyState.setVisible(emptyState == toShow);
        if (noResultsState != null) noResultsState.setVisible(noResultsState == toShow);
    }

    /**
     * Returns {@code true} when a search term is entered or at least one filter is active.
     * Used to differentiate "empty dataset" from "search / filter returned no results".
     */
    private boolean isFiltered() {
        boolean searchActive = gridToolbar != null && !gridToolbar.getSearchField().getValue().isBlank();
        boolean filterActive = filterPanel != null && filterPanel.isAnyActive();
        boolean externalActive = externalFilter != null && externalFilter.getAsBoolean();
        return searchActive || filterActive || externalActive;
    }

    // ── Layout helpers ─────────────────────────────────────────────────────

    /**
     * Returns the plain title heading when {@code gridHeader(String)} was configured on the
     * builder, or {@code null} otherwise.
     *
     * <p>Search, filter, sort/column-management, view-mode toggle, and selection feedback
     * (context actions / bulk actions) all live in {@link #toolbar()} regardless of whether
     * a title is configured — this heading is a static label only.</p>
     */
    public Component header() {
        return headerTitle;
    }

    /**
     * Builds and caches the footer {@link Div} with the page-size selector on the left
     * and the pagination bar on the right.
     * Applies the {@code listing-footer} CSS class from core {@code pagination.css}.
     */
    private Div createFooter() {
        if (footerDiv != null) return footerDiv;
        footerDiv = Components.div().styleName(CssClasses.CLASS_LISTING_FOOTER).build();
        // Hidden by default — only shown when the user switches to paginated mode via the menu.
        footerDiv.setVisible(paginatedMode);
        if (selector != null) {
            footerDiv.add(selector);
        }
        footerDiv.add(bar);
        return footerDiv;
    }

    /** Managed columns in their current display order. */
    private List<Grid.Column<T>> getManagedColumns(Grid<T> grid) {
        var columnsByKey = new LinkedHashMap<String, Grid.Column<T>>();
        for (Grid.Column<T> column : grid.getColumns()) {
            String key = column.getKey();
            if (key != null) {
                columnsByKey.putIfAbsent(key, column);
            }
        }
        return new ArrayList<>(columnsByKey.values());
    }

    /** Managed columns in listing declaration order, used to initialize the options menu. */
    private List<Grid.Column<T>> getManagedColumns(ItemListing<T, ?> listing) {
        var columnsByKey = new LinkedHashMap<String, Grid.Column<T>>();
        listing.getAllColumns().forEach(column -> {
            String key = column.getKey();
            if (key != null) {
                columnsByKey.putIfAbsent(key, column);
            }
        });
        return new ArrayList<>(columnsByKey.values());
    }

    private void toggleViewMode() {
        paginatedMode = !paginatedMode;
        syncFooter();
        if (selector != null) {
            selector.setPaginatedMode(paginatedMode);
        }
    }

    /** The page-size footer is mounted only in paginated mode and never together with the matrix pager. */
    private void syncFooter() {
        if (footerDiv == null) {
            return;
        }
        boolean matrixActive = listing.getComponent() instanceof ItemListingMatrix<?, ?> m && m.isActive();
        footerDiv.setVisible(paginatedMode && !matrixActive);
        if (paginatedMode && !matrixActive) {
            if (footerDiv.getParent().isEmpty()) {
                add(footerDiv);
            }
        } else if (footerDiv.getParent().filter(p -> p == this).isPresent()) {
            remove(footerDiv);
        }
    }

    private void openSortDialog(ItemListing<T, ?> listing, List<Grid.Column<T>> availableColumns) {
        var sortRows = Components.div().styleName(CssClasses.CLASS_SORT_DIALOG_ROWS).build();

        // Each sort row: column select + direction select + remove button
        record SortRow(SingleSelect<String> columnSelect, SingleSelect<String> directionSelect,
                       ListDataProvider<String> columnItems, Component container) {
        }
        var rows = new ArrayList<SortRow>();
        final boolean[] refreshing = {false};

        // Refresh available columns in all combos to prevent duplicate selections
        Runnable refreshAvailableColumns = () -> {
            if (refreshing[0]) return;
            refreshing[0] = true;
            try {
                var selectedKeys = rows.stream()
                        .map(r -> r.columnSelect().getValue())
                        .filter(v -> v != null && !v.isBlank())
                        .toList();
                for (var r : rows) {
                    String currentValue = r.columnSelect().getValue();
                    var available = availableColumns.stream()
                            .map(Grid.Column::getKey)
                            .filter(key -> key.equals(currentValue) || !selectedKeys.contains(key))
                            .toList();
                    var items = (List<String>) r.columnItems().getItems();
                    items.clear();
                    items.addAll(available);
                    r.columnItems().refreshAll();
                    r.columnSelect().setValue(currentValue);
                }
            } finally {
                refreshing[0] = false;
            }
        };

        // Creates a new sort row, optionally pre-filled with column key + direction
        java.util.function.BiConsumer<String, String> addRowWithValues = (colKey, direction) -> {
            var columnItems = new ListDataProvider<>(new ArrayList<>(
                    availableColumns.stream().map(Grid.Column::getKey).toList()));
            var colCombo = Components.input.singleSelect(String.class)
                    .label("Column", "listing_bundle.sort_dialog.column_label")
                    .dataSource(columnItems)
                    .itemLabelGenerator(FormatUtils::toSentenceCase)
                    .withValueChangeListener(ev -> {
                        // Update available columns when selection changes (skip if refresh in progress)
                        if (!refreshing[0]) refreshAvailableColumns.run();
                    })
                    .build();

            var dirCombo = Components.input.singleSelect(String.class)
                    .label("Direction", "listing_bundle.sort_dialog.direction_label")
                    .dataSource(new ListDataProvider<>(List.of(SORT_DIR_ASCENDING, SORT_DIR_DESCENDING)))
                    .itemLabelGenerator(item -> SORT_DIR_DESCENDING.equals(item)
                                                ? LocalizationProvider.localize("Descending", "listing_bundle.sort_dialog.descending")
                                                : LocalizationProvider.localize("Ascending", "listing_bundle.sort_dialog.ascending"))
                    .build();
            dirCombo.setValue(direction != null ? direction : SORT_DIR_ASCENDING);

            final SortRow[] self = new SortRow[1];
            var removeBtn = Components.button()
                    .icon(LucideIcon.TRASH)
                    .tertiary()
                    .ariaLabel("Remove sort level", "listing_bundle.sort_dialog.remove_aria")
                    .tooltip("Remove sort level", "listing_bundle.sort_dialog.remove_tooltip")
                    .styleName(CssClasses.CLASS_FILTER_PANEL_REMOVE)
                    .styleName(CssClasses.CLASS_SORT_DIALOG_REMOVE)
                    .onClick(ev -> {
                        rows.remove(self[0]);
                        sortRows.remove(self[0].container());
                        refreshAvailableColumns.run();
                    })
                    .build();

            // Layout (column | direction | remove) is a CSS grid, see listing-bundle.css
            var row = Components.div().styleName(CssClasses.CLASS_SORT_DIALOG_ROW)
                    .add(colCombo.getComponent(), dirCombo.getComponent(), removeBtn)
                    .build();

            var sortRow = new SortRow(colCombo, dirCombo, columnItems, row);
            self[0] = sortRow;
            rows.add(sortRow);
            sortRows.add(row);

            // Set value after adding to rows list (refresh guard prevents loops)
            if (colKey != null) {
                refreshing[0] = true;
                try {
                    colCombo.setValue(colKey);
                } finally {
                    refreshing[0] = false;
                }
            }
        };

        Runnable addRow = () -> addRowWithValues.accept(null, null);

        // Pre-populate with current grid sort state
        List<GridSortOrder<T>> currentSort = listing.getGridSortOrders();
        if (currentSort != null && !currentSort.isEmpty()) {
            for (GridSortOrder<T> order : currentSort) {
                String colKey = order.getSorted().getKey();
                String dir = order.getDirection() == SortDirection.DESCENDING ? SORT_DIR_DESCENDING : SORT_DIR_ASCENDING;
                addRowWithValues.accept(colKey, dir);
            }
        } else {
            // Start with one empty row
            addRow.run();
        }

        refreshAvailableColumns.run();

        var addSortBtn = Components.button()
                .text("Add sort level", "listing_bundle.sort_dialog.add_level")
                .icon(LucideIcon.PLUS)
                .tertiary()
                .onClick(e -> addRow.run())
                .build();

        var content = Components.div().styleName(CssClasses.CLASS_SORT_DIALOG)
                .add(sortRows, addSortBtn)
                .build();

        Grid<T> grid = listing.getGrid();

        var clearBtn = Components.button()
                .text("Clear sort", "listing_bundle.sort_dialog.clear")
                .tertiary()
                .styleName(CssClasses.CLASS_SORT_DIALOG_CLEAR)
                .onClick(e -> {
                    // Reset grid sorting to initial state
                    grid.sort(List.of());
                    // Reset all rows to empty state
                    refreshing[0] = true;
                    try {
                        for (var row : rows) {
                            row.columnSelect().clear();
                            row.directionSelect().setValue(SORT_DIR_ASCENDING);
                        }
                    } finally {
                        refreshing[0] = false;
                    }
                })
                .build();

        Components.dialog.create()
                .withTitle(Localizable.builder().message("Sort").messageCode("listing_bundle.sort_dialog.title").build())
                .width("min(500px, 90vw)")
                .withComponent(content)
                .withFooter(clearBtn)
                .withActionButton(b -> b
                        .text("Apply", "listing_bundle.sort_dialog.apply")
                        .primary()
                        .withClickListener(e -> {
                            List<GridSortOrder<T>> sortOrders = new ArrayList<>();
                            for (var row : rows) {
                                String colKey = row.columnSelect().getValue();
                                String dir = row.directionSelect().getValue();
                                if (colKey != null && !colKey.isBlank()) {
                                    Grid.Column<T> col = grid.getColumnByKey(colKey);
                                    if (col != null) {
                                        SortDirection sortDir = SORT_DIR_DESCENDING.equals(dir)
                                                                ? SortDirection.DESCENDING : SortDirection.ASCENDING;
                                        sortOrders.add(new GridSortOrder<>(col, sortDir));
                                    }
                                }
                            }
                            grid.sort(sortOrders);
                        }))
                .build()
                .open();
    }

    private void openShowHideColumnsDialog(List<Grid.Column<T>> managedColumns) {
        var content = Components.div().styleName(CssClasses.CLASS_COLUMNS_DIALOG).build();

        for (int index = 0; index < managedColumns.size(); index++) {
            Grid.Column<T> col = managedColumns.get(index);
            String label = col.getHeaderText();
            if (label == null || label.isBlank()) {
                label = FormatUtils.toSentenceCase(col.getKey());
            }
            var cb = Components.input.boolean_()
                    .label(label)
                    .withValueChangeListener(e -> col.setVisible(Boolean.TRUE.equals(e.getValue())))
                    .build();
            cb.setValue(col.isVisible());
            var row = Components.div().styleName(CssClasses.CLASS_COLUMNS_DIALOG_ROW).build();
            row.add(cb.getComponent(),
                    Components.span().text(String.valueOf(index + 1))
                            .styleName(CssClasses.CLASS_COLUMNS_DIALOG_SEQUENCE).build());
            content.add(row);
        }

        Components.dialog.create()
                .withTitle(Localizable.builder().message("Show/Hide Columns").messageCode("listing_bundle.columns_dialog.title").build())
                .width("min(320px, 90vw)")
                .withComponent(content)
                .build()
                .open();
    }
}
