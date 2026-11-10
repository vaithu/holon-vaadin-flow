package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.ItemListing;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.iyensoft.vaadin.flow.components.builders.GridToolbarBuilder;
import com.holonplatform.vaadin.flow.components.builders.HasSizeConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasStyleConfigurator;
import com.iyensoft.vaadin.flow.components.Empty;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.utils.responsive.WindowSizeTracker;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.grid.ColumnTextAlign;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.ItemClickEvent;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.data.provider.Query;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.function.SerializablePredicate;
import com.vaadin.flow.function.SerializableSupplier;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Build-time configuration contract for a listing bundle — shared by
 * {@link ListingBundleBuilder} (standalone builder) and
 * {@link com.iyensoft.vaadin.flow.components.builders.MasterConfigurator.ListingBundleNode}
 * (embedded listing inside a master panel).
 *
 * <p>All methods return {@code C} so the concrete self-type is preserved throughout
 * the fluent chain. The terminal operation ({@code build()} or {@code add()}) is
 * defined by the subtype, not here.</p>
 *
 * @param <T> bean item type
 * @param <C> concrete configurator self-type
 * @since 10.0.1
 */
public interface ListingBundleConfigurer<T, C extends ListingBundleConfigurer<T, C>>
        extends ComponentConfigurator<C>, HasSizeConfigurator<C>, HasStyleConfigurator<C> {

    // ── Row action ───────────────────────────────────────────────────────────

    /**
     * Describes a single action rendered inside the per-row actions column.
     *
     * @param <T>     bean item type
     * @param icon    optional icon shown to the left of the label ({@code null} = text-only)
     * @param label   display text of the menu item
     * @param handler    callback invoked with the row item when this action is selected
     * @param destructive when {@code true} the button is styled with the {@code error} theme
     *                    (red colour) — use for irreversible actions such as Delete
     */
    record RowAction<T>(VaadinIcon icon, String label, Consumer<T> handler, boolean destructive) {
        /** Convenience factory — no icon, non-destructive. */
        public static <T> RowAction<T> of(String label, Consumer<T> handler) {
            return new RowAction<>(null, label, handler, false);
        }
        /** Convenience factory — with icon, non-destructive. */
        public static <T> RowAction<T> of(VaadinIcon icon, String label, Consumer<T> handler) {
            return new RowAction<>(icon, label, handler, false);
        }
        /** Convenience factory — with icon and explicit destructive flag. */
        public static <T> RowAction<T> of(VaadinIcon icon, String label, Consumer<T> handler, boolean destructive) {
            return new RowAction<>(icon, label, handler, destructive);
        }
    }

    // ── Fetch callbacks ──────────────────────────────────────────────────────

    @FunctionalInterface
    interface FetchCallback<T> extends Serializable {
        Stream<T> fetch(Query<T, Void> query, String searchText, QuerySort sort);
    }

    @FunctionalInterface
    interface FilteredFetchCallback<T> extends Serializable {
        Stream<T> fetch(Query<T, Void> query, String searchText, QueryFilter filter, QuerySort sort);
    }

    @FunctionalInterface
    interface ColumnAwareFilteredFetchCallback<T> extends Serializable {
        Stream<T> fetch(Query<T, Void> query, String searchText, QueryFilter filter, QuerySort sort, List<String> columns);
    }

    /**
     * Sets a plain title heading shown above the listing.
     */
    C gridHeader(String header);

    /**
     * Wires the given components into the {@code ListingBundle} toolbar as context actions,
     * independently of any title configured through {@link #gridHeader(String)}.
     */
    C gridHeader(Component... contextActions);

    // ── Column header labels ──────────────────────────────────────────────────

    C columnHeader(String column, String label);

    C columnHeader(String column, Localizable localizable);

    C columnHeader(String column, String defaultLabel, String messageCode);

    // ── Columns ───────────────────────────────────────────────────────────────

    C columns(String... cols);

    C hidden(String... cols);

    // ── Data fetch ────────────────────────────────────────────────────────────

    C fetch(FetchCallback<T> callback);

    C fetch(FilteredFetchCallback<T> callback);

    C fetch(ColumnAwareFilteredFetchCallback<T> callback);

    // ── Pagination ────────────────────────────────────────────────────────────

    C pageSizes(Integer... sizes);

    C defaultPageSize(int size);

    C paginated();

    C virtualScroll();

    C paginated(boolean paginated);

    // ── Search field ──────────────────────────────────────────────────────────

    C search(String placeholder);

    C search(Localizable localizable);

    C search(String defaultPlaceholder, String messageCode);

    // ── Filter panel ──────────────────────────────────────────────────────────

    C withFilterPanel();

    C withFilterPanel(boolean advancedMode);

    C advancedSearchLabel(String label);

    C retainFilterValues(boolean retain);

    // ── Misc ──────────────────────────────────────────────────────────────────

    C multiSelect();

    C autoCreateColumns(boolean autoCreate);

    // ── Item click ────────────────────────────────────────────────────────────

    /** Register a global item-click listener (wired during build). */
    C onItemClick(ComponentEventListener<ItemClickEvent<T>> listener);

    // ── Mobile / responsive ───────────────────────────────────────────────────

    C onItemClickListener(ViewMode viewMode, ComponentEventListener<ItemClickEvent<T>> listener);

    C viewModeSupplier(Supplier<ViewMode> supplier);

    /**
     * Render each row as a single mobile card. Unless {@link #autoCreateColumns(boolean)} is set explicitly, the card
     * replaces the auto-generated data columns ({@code columns(...)} then only drives search and sorting).
     */
    C mobileViewColumn(Renderer<T> renderer);

    C mobileViewHeader(String text);

    C mobileViewHeader(Component component);
    C mobileViewHeader(String column1, String column2);


    // ── In-memory source, quick-filter chips and range summary ───────────────

    /**
     * Binds the listing to an in-memory collection. The framework performs free-text search
     * (case-insensitive {@code contains} on {@code searchText}), the active {@link #chip(String,
     * SerializablePredicate) chip} filter, column sorting and paging — no fetch callback needed.
     *
     * <pre>{@code
     * Components.listing(Customer.class)
     *     .items(Customers::all, c -> c.getName() + " " + c.getVat())
     *     .chip("All", c -> true)
     *     .chip("Overdue", c -> "Overdue".equals(c.getStatus()))
     *     .build();
     * }</pre>
     *
     * @param items      supplier of the current items (re-read on every refresh)
     * @param searchText text the search field is matched against, per item
     */
    default C items(SerializableSupplier<? extends Collection<T>> items, SerializableFunction<T, String> searchText) {
        throw new UnsupportedOperationException("items() is supported by bean listings only");
    }

    /**
     * Adds a quick-filter chip evaluated in memory — use together with {@link #items}. The first
     * chip registered is active initially; each chip shows the number of items it matches.
     * The chip row is available through {@link ListingBundle#chips()}.
     */
    default C chip(String label, SerializablePredicate<T> filter) {
        throw new UnsupportedOperationException("chip(label, predicate) is supported by bean listings only");
    }

    /** Adds several in-memory chips at once, in map iteration order (use a {@link java.util.LinkedHashMap}). */
    default C chips(java.util.Map<String, SerializablePredicate<T>> chips) {
        C self = null;
        for (var entry : chips.entrySet()) {
            self = chip(entry.getKey(), entry.getValue());
        }
        return self != null ? self : withListingPostProcessor(listing -> { });
    }

    /**
     * Adds a quick-filter chip backed by a {@link QueryFilter} — use with the filtered
     * {@code fetch(...)} callbacks: the active chip's filter is AND-ed into the filter passed to
     * the callback. Use {@code null} for an unfiltered "All" chip. Counts come from
     * {@link #chipCounter}.
     */
    default C chip(String label, QueryFilter filter) {
        throw new UnsupportedOperationException("chip(label, filter) is supported by bean listings only");
    }

    /** Counts the items matching a {@link QueryFilter} chip (receives {@code null} for "All"). */
    default C chipCounter(SerializableFunction<QueryFilter, Long> counter) {
        throw new UnsupportedOperationException("chipCounter() is supported by bean listings only");
    }

    /**
     * Shows "Showing <b>1–10</b> of <b>42</b> {noun}" above the grid and "1–10 of 42" in the
     * footer, kept in sync with search, chips and paging. The total is known with {@link #items};
     * with {@code fetch(...)} it comes from {@link #chipCounter}.
     */
    default C rangeSummary(String noun) {
        throw new UnsupportedOperationException("rangeSummary() is supported by bean listings only");
    }

    // ── Column presentation (applied after the grid is built) ─────────────────

    /** Renders the column's cells with a component per row. */
    default C columnRenderer(String column, SerializableFunction<T, ? extends Component> renderer) {
        return withColumn(column, col -> col.setRenderer(new ComponentRenderer<>(renderer::apply)));
    }

    /** Fixed column width — the column does not grow. */
    default C columnWidth(String column, String width) {
        return withColumn(column, col -> col.setAutoWidth(false).setFlexGrow(0).setWidth(width));
    }

    /** The column takes the remaining space, never narrower than {@code minWidth}. */
    default C columnGrow(String column, String minWidth) {
        return withColumn(column, col -> col.setAutoWidth(false).setFlexGrow(1).setWidth(minWidth));
    }

    /** Cell text alignment. */
    default C columnAlign(String column, ColumnTextAlign align) {
        return withColumn(column, col -> col.setTextAlign(align));
    }

    /** CSS part name(s) per cell, e.g. tone classes for amounts; {@code null} = none. */
    default C columnPartName(String column, SerializableFunction<T, String> partName) {
        return withColumn(column, col -> col.setPartNameGenerator(partName::apply));
    }

    /**
     * Hides the given columns while the window is narrower than {@code mode} (and on phones),
     * re-evaluated on every resize — drop the least important columns instead of truncating all.
     */
    default C hiddenBelow(ViewMode mode, String... columns) {
        return withListingPostProcessor(listing -> {
            Grid<T> grid = listing.getGrid();
            WindowSizeTracker.enable(grid, current -> {
                boolean visible = current.ordinal() >= mode.ordinal() && (mode.isMobile() || !current.isMobile());
                for (String column : columns) {
                    Grid.Column<T> col = grid.getColumnByKey(column);
                    if (col != null) {
                        col.setVisible(visible);
                    }
                }
            });
        });
    }

    /** Applies {@code action} to the column with the given key, if present, after the grid is built. */
    default C withColumn(String column, Consumer<Grid.Column<T>> action) {
        return withListingPostProcessor(listing -> {
            Grid.Column<T> col = listing.getGrid().getColumnByKey(column);
            if (col != null) {
                action.accept(col);
            }
        });
    }

    // ── Post-processor ────────────────────────────────────────────────────────

    /**
     * Registers a callback that is invoked on the fully-built {@link ItemListing}
     * <em>after</em> all standard columns and the actions column have been added,
     * but <em>before</em> the {@link ListingBundle} wrapper is assembled.
     *
     * <p>Use this as an escape hatch for low-level {@code Grid} / {@code ItemListing}
     * customisation not covered by the fluent API — e.g. custom column renderers,
     * conditional cell styles, frozen columns, or programmatic sort defaults.
     * May be called repeatedly: post-processors run in registration order.</p>
     *
     * <pre>{@code
     * Components.listing(Product.class)
     *     .columns("id", "name", "price")
     *     .withListingPostProcessor(listing -> {
     *         listing.getAllColumns().stream()
     *             .filter(c -> "price".equals(c.getKey()))
     *             .findFirst()
     *             .ifPresent(c -> c.setRenderer(new NumberRenderer<>(
     *                 Product::getPrice, "%(,.2f", Locale.US)));
     *     })
     *     .build();
     * }</pre>
     */
    C withListingPostProcessor(Consumer<ItemListing<T, ?>> postProcessor);

    /**
     * Registers a callback that is invoked on the {@link GridToolbarBuilder} used internally
     * to assemble the bundle's toolbar, <em>before</em> it is built.
     *
     * <p>The bundle wires the search field, filter panel and selection listing into the
     * toolbar builder itself (so auto-search, filter-panel and pagination integration keep
     * working); this hook runs after that wiring but before {@code build()} is called on it,
     * so it is the place to add toolbar-level customisations not covered by the fluent API —
     * e.g. {@code primaryAction(...)}, {@code bulkAction(...)}, {@code optionsMenuAction(...)}.</p>
     *
     * <pre>{@code
     * Components.listing(Product.class)
     *     .columns("id", "name", "price")
     *     .withToolbarCustomizer(toolbar -> toolbar
     *         .primaryAction(new Button("New product", e -> openCreateDialog()))
     *         .bulkAction("Export selected", this::exportSelected))
     *     .build();
     * }</pre>
     */
    C withToolbarCustomizer(Consumer<GridToolbarBuilder> customizer);

    // ── Per-row actions column ────────────────────────────────────────────────

    /**
     * Registers an <em>Edit</em> action in the per-row actions column.
     * The column is rendered as a frozen-to-end column with a vertical ellipsis (⋮)
     * trigger that opens a small panel listing all registered actions, rendered entirely
     * client-side (O(1) server cost, no per-row server-side component).
     * The column is added automatically when at least one action is registered.
     *
     * <pre>{@code
     * Components.listing(Product.class)
     *     .withEditAction(product -> navigator.navigateTo(EditView.class, product.getId()))
     *     .withDeleteAction(product -> service.delete(product.getId()))
     *     .build();
     * }</pre>
     */
    C withEditAction(Consumer<T> onEdit);

    /**
     * Registers a <em>Delete</em> action in the per-row actions column.
     *
     * @see #withEditAction(Consumer)
     */
    C withDeleteAction(Consumer<T> onDelete);

    /**
     * Adds a custom action with an icon to the per-row actions column.
     *
     * @param icon    icon shown to the left of the label
     * @param label   display text
     * @param handler called with the row item when the action is selected
     */
    C withRowAction(VaadinIcon icon, String label, Consumer<T> handler);

    /**
     * Adds a text-only custom action to the per-row actions column.
     *
     * @param label   display text
     * @param handler called with the row item when the action is selected
     */
    C withRowAction(String label, Consumer<T> handler);

    // ── High-performance mode ─────────────────────────────────────────────────

    /**
     * Switches the per-row actions column from the default ⋮ dropdown (a {@code <details>}
     * disclosure rendered via {@code LitRenderer}) to a variant that renders one icon button
     * per action directly in the row (e.g. [✏][🗑]).
     *
     * <p>Both variants are O(1) server-side — zero server-side components per row regardless
     * of grid size or concurrent session count. This method only changes the <em>visual</em>
     * presentation, not the performance characteristics.</p>
     *
     * <pre>{@code
     * Components.listing(Product.class)
     *     .withEditAction(p -> navigator.navigateTo(EditView.class, p.getId()))
     *     .withDeleteAction(p -> service.delete(p.getId()))
     *     .withHighPerformanceActions()  // render icon buttons instead of a ⋮ dropdown
     *     .build();
     * }</pre>
     */
    C withHighPerformanceActions();

    // ── Empty state ───────────────────────────────────────────────────────────

    /**
     * Sets a custom {@link Empty} component to display when the grid has no items at all
     * (i.e. the dataset is genuinely empty — no search text or filter is active).
     *
     * <p>Only effective in managed-fetch mode (when {@link #fetch(FetchCallback)} or
     * its overloads are called on the builder).</p>
     *
     * @param emptyState the empty state component to show (not null)
     * @return this configurator
     */
    C emptyState(Empty emptyState);

    /**
     * Adds a default empty state shown when the grid has no items at all.
     * The default uses a {@code VaadinIcon.INBOX} icon, "No items" title, and a short description.
     *
     * @return this configurator
     */
    C emptyState();

    /**
     * Sets a custom {@link Empty} component to display when a search or filter is active
     * but no records match the current criteria.
     *
     * <p>Only effective in managed-fetch mode.</p>
     *
     * @param noResultsState the no-results state component to show (not null)
     * @return this configurator
     */
    C noResultsState(Empty noResultsState);

    /**
     * Adds a default no-results state shown when search/filter is active but yields no records.
     * The default uses a {@code VaadinIcon.SEARCH} icon, "No results found" title, and a hint.
     *
     * @return this configurator
     */
    C noResultsState();
}
