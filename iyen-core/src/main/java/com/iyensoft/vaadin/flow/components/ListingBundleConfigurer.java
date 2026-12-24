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
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.grid.ItemClickEvent;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.data.provider.Query;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.function.SerializableSupplier;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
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
     * @param visibleFor  optional condition: the action is offered only for the rows where it is true
     *                    ({@code null} = offered on every row)
     */
    record RowAction<T>(LucideIcon icon, String label, Consumer<T> handler, boolean destructive,
            Predicate<T> visibleFor) {
        /** Convenience factory — no icon, non-destructive. */
        public static <T> RowAction<T> of(String label, Consumer<T> handler) {
            return new RowAction<>(null, label, handler, false, null);
        }
        /** Convenience factory — with icon, non-destructive. */
        public static <T> RowAction<T> of(LucideIcon icon, String label, Consumer<T> handler) {
            return new RowAction<>(icon, label, handler, false, null);
        }
        /** Convenience factory — with icon and explicit destructive flag. */
        public static <T> RowAction<T> of(LucideIcon icon, String label, Consumer<T> handler, boolean destructive) {
            return new RowAction<>(icon, label, handler, destructive, null);
        }
        /** Convenience factory — offered only for the rows where {@code visibleFor} is true. */
        public static <T> RowAction<T> of(LucideIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler,
                boolean destructive) {
            return new RowAction<>(icon, label, handler, destructive, visibleFor);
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

    /**
     * Gives body rows a semantic presentation without changing their data or merging cells.
     * The generator must return a non-null variant; use STANDARD for ordinary rows.
     */
    C rowVariants(SerializableFunction<T, ListingBundle.RowVariant> generator);

    /** Colors SECTION, SUBTOTAL or TOTAL text using SUCCESS, WARNING, ERROR or INFO; null restores neutral. */
    C rowAccent(ListingBundle.RowVariant variant, Highlight.AccentColor accent);

    /** Colors final summary text using SUCCESS, WARNING, ERROR or INFO; null restores neutral. */
    C summaryFooterAccent(Highlight.AccentColor accent);

    /**
     * Supplies a report-wide summary, keyed by column key, independently of fetched pages and search.
     * Missing keys render blank. Unknown column keys and null values are rejected.
     * Values are read at build time and by {@link ListingBundle#refreshSummaryFooter()}.
     */
    C summaryFooter(SerializableSupplier<Map<String, String>> supplier);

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

    /**
     * Adds an always-on filter, AND-ed with the filter panel's filter and passed to the fetch callback.
     * The supplier is read on every fetch; call {@code refreshAll()} on the data provider after the
     * returned filter changes. Used by quick-filter chips.
     */
    C withQuickFilter(java.util.function.Supplier<com.holonplatform.core.query.QueryFilter> filter);

    // ── Misc ──────────────────────────────────────────────────────────────────

    C multiSelect();

    /**
     * Adds a record (DBeaver-style) view to the desktop grid: the toolbar gets a button that transposes the
     * current page, fields as rows and records as columns, {@code pageSize} records at a time (1 to 10). Phones
     * keep the plain grid.
     */
    C matrixView(int pageSize);

    C autoCreateColumns(boolean autoCreate);

    // ── Item click ────────────────────────────────────────────────────────────

    /** Register a global item-click listener (wired during build). */
    C onItemClick(ComponentEventListener<ItemClickEvent<T>> listener);

    // ── Mobile / responsive ───────────────────────────────────────────────────

    C onItemClickListener(ViewMode viewMode, ComponentEventListener<ItemClickEvent<T>> listener);

    C viewModeSupplier(Supplier<ViewMode> supplier);

    C mobileViewColumn(Renderer<T> renderer);

    C mobileViewHeader(String text);

    C mobileViewHeader(Component component);
    C mobileViewHeader(String column1, String column2);


    // ── Post-processor ────────────────────────────────────────────────────────

    /**
     * Registers a callback that is invoked on the fully-built {@link ItemListing}
     * <em>after</em> all standard columns and the actions column have been added,
     * but <em>before</em> the {@link ListingBundle} wrapper is assembled.
     *
     * <p>Use this as an escape hatch for low-level {@code Grid} / {@code ItemListing}
     * customisation not covered by the fluent API — e.g. custom column renderers,
     * conditional cell styles, frozen columns, or programmatic sort defaults.</p>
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
    C withRowAction(LucideIcon icon, String label, Consumer<T> handler);

    /**
     * Adds a text-only custom action to the per-row actions column.
     *
     * @param label   display text
     * @param handler called with the row item when the action is selected
     */
    C withRowAction(String label, Consumer<T> handler);

    /**
     * Adds a custom action that is offered only for the rows where {@code visibleFor} is true, so each row shows
     * the actions that apply to it. A row where no action applies shows no actions at all.
     *
     * @param icon       icon shown to the left of the label
     * @param label      display text
     * @param visibleFor the rows that get this action
     * @param handler    called with the row item when the action is selected
     */
    C withRowAction(LucideIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler);

    /**
     * Like {@link #withRowAction(LucideIcon, String, Predicate, Consumer)}, for an action that is hard to undo: it is
     * styled with the {@code error} theme.
     */
    C withDestructiveRowAction(LucideIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler);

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

    /**
     * Sets the icon of the button that opens the per-row actions dropdown. The default is the vertical dots; use
     * {@link LucideIcon#ELLIPSIS_H} for the horizontal ones. Has no effect with {@link #withHighPerformanceActions()},
     * which shows one button per action.
     *
     * @param icon the icon of the trigger
     * @return this
     */
    C withRowActionsIcon(LucideIcon icon);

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
     * The default uses a {@code LucideIcon.INBOX} icon, "No items" title, and a short description.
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
     * The default uses a {@code LucideIcon.SEARCH} icon, "No results found" title, and a hint.
     *
     * @return this configurator
     */
    C noResultsState();
}
