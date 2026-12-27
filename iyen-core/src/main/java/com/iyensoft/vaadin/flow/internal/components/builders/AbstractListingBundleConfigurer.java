package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.iyensoft.vaadin.flow.components.ItemListingPageSizeSelector;

import com.iyensoft.vaadin.flow.components.ItemListingPaginationBar;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.iyensoft.vaadin.flow.components.ListingQueryContext;
import com.iyensoft.vaadin.flow.components.ListingBundleConfigurer;

import com.holonplatform.core.beans.BeanPropertySet;
import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.core.internal.utils.TypeUtils;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.property.Property;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.vaadin.flow.components.*;
import com.holonplatform.vaadin.flow.components.builders.LitRendererBuilder;
import com.iyensoft.vaadin.flow.components.builders.GridToolbarBuilder;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.components.DynamicFilterPanel;
import com.iyensoft.vaadin.flow.components.Empty;
import com.iyensoft.vaadin.flow.components.GridToolbar;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.internal.components.EntityFormLayoutSupport;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.grid.ItemClickEvent;
import com.vaadin.flow.component.icon.Icon;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.provider.CallbackDataProvider;
import com.vaadin.flow.data.provider.QuerySortOrder;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.dom.DomEventListener;
import com.vaadin.flow.dom.Element;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.function.SerializableSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Shared state and implementation for all listing bundle configurers.
 *
 * <p>Subclasses decide the terminal operation — {@code build()} for standalone builders,
 * {@code add()} for embedded nodes — but both share all configuration methods here.</p>
 *
 * @param <T> bean item type
 * @param <C> concrete self-type (returned from every fluent method)
 */
public abstract class AbstractListingBundleConfigurer<T, C extends ListingBundleConfigurer<T, C>>
        implements ListingBundleConfigurer<T, C> {

    private static final Logger log = LoggerFactory.getLogger(AbstractListingBundleConfigurer.class);

    // ── Configuration state ────────────────────────────────────────────────────

    protected final Class<T> beanType;

    private final Map<ViewMode, ComponentEventListener<ItemClickEvent<T>>> itemClickListeners = new LinkedHashMap<>();
    private ComponentEventListener<ItemClickEvent<T>> globalItemClickListener;
    private final List<String> styleNames = new ArrayList<>();
    private Supplier<ViewMode> viewModeSupplier;
    private Component mobileViewHeaderComponent;
    private boolean filterPanelAdvancedMode;
    private java.util.function.Supplier<QueryFilter> quickFilter;
    private List<String> columns = List.of();
    private List<String> hiddenColumns = List.of();
    private final Map<String, Localizable> headers = new LinkedHashMap<>();
    private List<Integer> pageSizes = List.of(10, 25, 50, 100);
    private int defaultPageSize = 10;
    private Localizable searchLocalizable;
    private boolean includeFilterPanel;
    private ListingBundleConfigurer.FetchCallback<T> fetchCallback;
    private ListingBundleConfigurer.FilteredFetchCallback<T> filteredFetchCallback;
    private ListingBundleConfigurer.ColumnAwareFilteredFetchCallback<T> columnAwareFilteredFetchCallback;
    private String advancedSearchLabel = LocalizationProvider.localize(
            "Advanced Search", "listing_bundle.advanced_search");
    private boolean retainFilterValues = true;
    private boolean multiSelect;
    private int matrixPageSize;
    private SerializableFunction<T, String> matrixHeading;
    private final Map<String, SerializableFunction<T, String>> matrixValues = new LinkedHashMap<>();
    private boolean autoCreateColumns = true;
    private boolean paginatedMode;
    private Renderer<T> mobileColumnRenderer;
    private boolean mobileViewColumn;
    private String mobileViewHeaderText;
    private Consumer<ItemListing<T, ?>> postProcessor;
    private Consumer<GridToolbarBuilder> toolbarCustomizer;
    private final List<ListingBundleConfigurer.RowAction<T>> rowActions = new ArrayList<>();
    private boolean highPerformanceActions;
    /** The trigger of the actions dropdown; null keeps the renderer's default (vertical dots). */
    private LucideIcon rowActionsIcon;
    private Empty emptyState;
    private Empty noResultsState;
    private String gridHeaderTitle;
    private Component[] gridHeaderContextComponents;
    private SerializableFunction<T, ListingBundle.RowVariant> rowVariants;
    private SerializableSupplier<Map<String, String>> summaryFooter;
    private final Map<ListingBundle.RowVariant, AccentColor> rowAccents =
            new java.util.EnumMap<>(ListingBundle.RowVariant.class);
    private AccentColor summaryFooterAccent;

    protected AbstractListingBundleConfigurer(Class<T> beanType) {
        this.beanType = Objects.requireNonNull(beanType, "beanType must not be null");
    }

    /** Returns {@code this} cast to the concrete self-type. */
    protected abstract C getConfigurator();

    @Override
    public C rowAccent(ListingBundle.RowVariant variant,
            AccentColor accent) {
        Objects.requireNonNull(variant, "row variant must not be null");
        if (variant == ListingBundle.RowVariant.STANDARD) {
            throw new IllegalArgumentException("Row accents require SECTION, SUBTOTAL or TOTAL");
        }
        rowAccents.put(variant, accent);
        return getConfigurator();
    }

    @Override
    public C summaryFooterAccent(AccentColor accent) {
        summaryFooterAccent = accent;
        return getConfigurator();
    }

    @Override
    public C rowVariants(SerializableFunction<T, ListingBundle.RowVariant> generator) {
        rowVariants = Objects.requireNonNull(generator, "row variant generator must not be null");
        return getConfigurator();
    }

    @Override
    public C summaryFooter(SerializableSupplier<Map<String, String>> supplier) {
        summaryFooter = Objects.requireNonNull(supplier, "summary footer supplier must not be null");
        return getConfigurator();
    }

    // ── ListingBundleConfigurer implementation ────────────────────────────────

    @Override
    public C columnHeader(String column, String label) {
        headers.put(column, Localizable.builder().message(label).build());
        return getConfigurator();
    }

    @Override
    public C columnHeader(String column, Localizable localizable) {
        headers.put(column, Objects.requireNonNull(localizable));
        return getConfigurator();
    }

    @Override
    public C columnHeader(String column, String defaultLabel, String messageCode) {
        headers.put(column, Localizable.builder().message(defaultLabel).messageCode(messageCode).build());
        return getConfigurator();
    }

    @Override
    public C gridHeader(String header) {
        this.gridHeaderTitle = Objects.requireNonNull(header, "header must not be null");
        return getConfigurator();
    }

    @Override
    public C gridHeader(Component... contextActions) {
        this.gridHeaderContextComponents = contextActions != null
                ? Arrays.copyOf(contextActions, contextActions.length)
                : null;
        return getConfigurator();
    }

    @Override
    public C columns(String... cols) {
        this.columns = Arrays.asList(cols);
        return getConfigurator();
    }

    @Override
    public C hidden(String... cols) {
        this.hiddenColumns = Arrays.asList(cols);
        return getConfigurator();
    }

    @Override
    public C fetch(ListingBundleConfigurer.FetchCallback<T> callback) {
        this.fetchCallback = Objects.requireNonNull(callback);
        return getConfigurator();
    }

    @Override
    public C fetch(ListingBundleConfigurer.FilteredFetchCallback<T> callback) {
        this.filteredFetchCallback = Objects.requireNonNull(callback);
        return getConfigurator();
    }

    @Override
    public C fetch(ListingBundleConfigurer.ColumnAwareFilteredFetchCallback<T> callback) {
        this.columnAwareFilteredFetchCallback = Objects.requireNonNull(callback);
        return getConfigurator();
    }

    @Override
    public C pageSizes(Integer... sizes) {
        this.pageSizes = Arrays.asList(sizes);
        return getConfigurator();
    }

    @Override
    public C defaultPageSize(int size) {
        if (size <= 0) throw new IllegalArgumentException("defaultPageSize must be > 0");
        this.defaultPageSize = size;
        return getConfigurator();
    }

    @Override
    public C paginated() {
        this.paginatedMode = true;
        return getConfigurator();
    }

    @Override
    public C virtualScroll() {
        this.paginatedMode = false;
        return getConfigurator();
    }

    @Override
    public C paginated(boolean paginated) {
        this.paginatedMode = paginated;
        return getConfigurator();
    }

    @Override
    public C search(String placeholder) {
        this.searchLocalizable = Localizable.builder().message(placeholder).build();
        return getConfigurator();
    }

    @Override
    public C search(Localizable localizable) {
        this.searchLocalizable = Objects.requireNonNull(localizable);
        return getConfigurator();
    }

    @Override
    public C search(String defaultPlaceholder, String messageCode) {
        this.searchLocalizable = Localizable.builder().message(defaultPlaceholder).messageCode(messageCode).build();
        return getConfigurator();
    }

    @Override
    public C withQuickFilter(java.util.function.Supplier<QueryFilter> filter) {
        this.quickFilter = Objects.requireNonNull(filter);
        return getConfigurator();
    }

    @Override
    public C withFilterPanel() {
        return withFilterPanel(false);
    }

    @Override
    public C withFilterPanel(boolean advancedMode) {
        this.includeFilterPanel = true;
        this.filterPanelAdvancedMode = advancedMode;
        return getConfigurator();
    }

    @Override
    public C advancedSearchLabel(String label) {
        this.advancedSearchLabel = Objects.requireNonNull(label);
        return getConfigurator();
    }

    @Override
    public C retainFilterValues(boolean retain) {
        this.retainFilterValues = retain;
        return getConfigurator();
    }

    @Override
    public C multiSelect() {
        this.multiSelect = true;
        return getConfigurator();
    }

    @Override
    public C matrixView(int pageSize) {
        this.matrixPageSize = pageSize;
        return getConfigurator();
    }

    public C matrixHeading(SerializableFunction<T, String> heading) {
        this.matrixHeading = Objects.requireNonNull(heading, "matrix heading must not be null");
        return getConfigurator();
    }

    public C matrixValue(String property, SerializableFunction<T, String> presenter) {
        matrixValues.put(Objects.requireNonNull(property, "property must not be null"),
                Objects.requireNonNull(presenter, "matrix value presenter must not be null"));
        return getConfigurator();
    }

    @Override
    public C autoCreateColumns(boolean autoCreate) {
        this.autoCreateColumns = autoCreate;
        return getConfigurator();
    }

    @Override
    public C onItemClickListener(ViewMode viewMode, ComponentEventListener<ItemClickEvent<T>> listener) {
        itemClickListeners.put(Objects.requireNonNull(viewMode), Objects.requireNonNull(listener));
        return getConfigurator();
    }

    @Override
    public C viewModeSupplier(Supplier<ViewMode> supplier) {
        this.viewModeSupplier = Objects.requireNonNull(supplier);
        return getConfigurator();
    }

    @Override
    public C mobileViewColumn(Renderer<T> renderer) {
        this.mobileColumnRenderer = Objects.requireNonNull(renderer);
        this.mobileViewColumn = true;
        return getConfigurator();
    }

    @Override
    public C mobileViewHeader(String text) {
        this.mobileViewHeaderText = Objects.requireNonNull(text);
        return getConfigurator();
    }

    @Override
    public C mobileViewHeader(Component component) {
        this.mobileViewHeaderComponent = Objects.requireNonNull(component);
        return getConfigurator();
    }

    @Override
    public C mobileViewHeader(String column1, String column2) {
        return mobileViewHeader(UIUtils.mobileViewHeader(column1,column2));
    }

    @Override
    public C withListingPostProcessor(Consumer<ItemListing<T, ?>> postProcessor) {
        this.postProcessor = Objects.requireNonNull(postProcessor);
        return getConfigurator();
    }

    @Override
    public C withToolbarCustomizer(Consumer<GridToolbarBuilder> customizer) {
        this.toolbarCustomizer = Objects.requireNonNull(customizer);
        return getConfigurator();
    }

    @Override
    public C withEditAction(Consumer<T> onEdit) {
        rowActions.add(ListingBundleConfigurer.RowAction.of(LucideIcon.EDIT, "Edit", Objects.requireNonNull(onEdit)));
        return getConfigurator();
    }

    @Override
    public C withDeleteAction(Consumer<T> onDelete) {
        rowActions.add(ListingBundleConfigurer.RowAction.of(
                LucideIcon.TRASH, "Delete", Objects.requireNonNull(onDelete), true));
        return getConfigurator();
    }

    @Override
    public C withRowAction(LucideIcon icon, String label, Consumer<T> handler) {
        rowActions.add(ListingBundleConfigurer.RowAction.of(
                icon,
                Objects.requireNonNull(label),
                Objects.requireNonNull(handler)));
        return getConfigurator();
    }

    @Override
    public C withRowAction(String label, Consumer<T> handler) {
        rowActions.add(ListingBundleConfigurer.RowAction.of(
                Objects.requireNonNull(label),
                Objects.requireNonNull(handler)));
        return getConfigurator();
    }

    @Override
    public C withRowAction(LucideIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler) {
        rowActions.add(ListingBundleConfigurer.RowAction.of(icon, Objects.requireNonNull(label),
                Objects.requireNonNull(visibleFor), Objects.requireNonNull(handler), false));
        return getConfigurator();
    }

    @Override
    public C withDestructiveRowAction(LucideIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler) {
        rowActions.add(ListingBundleConfigurer.RowAction.of(icon, Objects.requireNonNull(label),
                Objects.requireNonNull(visibleFor), Objects.requireNonNull(handler), true));
        return getConfigurator();
    }

    /**
     * The template binding that hides the entry of an action on the rows where it does not apply, or {@code null}
     * when the action is offered on every row. The matching property is registered by
     * {@link #registerRowActionVisibility}.
     */
    private static String hiddenBinding(ListingBundleConfigurer.RowAction<?> action, int index) {
        return action.visibleFor() == null ? null : "${!item.rowAction" + index + "}";
    }

    /**
     * Registers, for every action that has a condition, the property that tells a row whether the action applies, and
     * {@code rowActionsAny}: whether any action applies, so a row with no action shows no actions column content.
     */
    private void registerRowActionVisibility(LitRendererBuilder<T> builder,
            List<ListingBundleConfigurer.RowAction<T>> actions) {
        for (int i = 0; i < actions.size(); i++) {
            Predicate<T> visibleFor = actions.get(i).visibleFor();
            if (visibleFor != null) {
                builder.withProperty("rowAction" + i, visibleFor::test);
            }
        }
        builder.withProperty("rowActionsAny", item -> actions.stream()
                .anyMatch(action -> action.visibleFor() == null || action.visibleFor().test(item)));
    }

    @Override
    public C withHighPerformanceActions() {
        this.highPerformanceActions = true;
        return getConfigurator();
    }

    @Override
    public C withRowActionsIcon(LucideIcon icon) {
        this.rowActionsIcon = Objects.requireNonNull(icon, "icon must not be null");
        return getConfigurator();
    }

    @Override
    public C emptyState(Empty emptyState) {
        this.emptyState = Objects.requireNonNull(emptyState, "emptyState must not be null");
        return getConfigurator();
    }

    @Override
    public C emptyState() {
        return emptyState(Empty.builder()
                .icon(LucideIcon.INBOX.create())
                .title(LocalizationProvider.localize("No items", "listing.empty_title"))
                .description(LocalizationProvider.localize("There are no items to display.", "listing.empty_description"))
                .build());
    }

    @Override
    public C noResultsState(Empty noResultsState) {
        this.noResultsState = Objects.requireNonNull(noResultsState, "noResultsState must not be null");
        return getConfigurator();
    }

    @Override
    public C noResultsState() {
        return noResultsState(Empty.builder()
                .icon(LucideIcon.SEARCH.create())
                .title(LocalizationProvider.localize("No results found", "listing.no_results_title"))
                .description(LocalizationProvider.localize("No records match the current search or filter criteria. Try adjusting your search.", "listing.no_results_description"))
                .build());
    }

    // ── Shared build logic ────────────────────────────────────────────────────

    /**
     * Assembles and returns a fully wired {@link ListingBundle} from the current
     * configuration state. Safe to call from both {@code build()} and {@code add()}.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    protected ListingBundle<T> buildBundle() {
        // When autoCreateColumns is explicitly false, columns() is for querying only —
        // no grid columns are auto-generated; only manually-added columns are rendered.
        var lb = BeanListing.builder(beanType, autoCreateColumns);
        if (autoCreateColumns && !columns.isEmpty()) lb.visibleColumns(columns);
        if (!hiddenColumns.isEmpty()) lb.hiddenColumns(hiddenColumns);
        headers.forEach(lb::header);
        boolean matrix = matrixPageSize > 0
                && (viewModeSupplier == null || !viewModeSupplier.get().isMobile());
        if (matrix) {
            lb.matrixView(matrixPageSize);
            if (matrixHeading != null) lb.matrixHeading(matrixHeading);
            matrixValues.forEach(lb::matrixValue);
        }
        BeanListing<T> listing = lb.build();

        if (multiSelect) listing.setSelectionMode(Selectable.SelectionMode.MULTI);

        var grid = listing.getGrid();
        grid.setMultiSort(true);

        if (!itemClickListeners.isEmpty() && viewModeSupplier != null) {
            final var modeSupplier = viewModeSupplier;
            final var listeners = Map.copyOf(itemClickListeners);
            listing.addItemClickListener(event -> {
                var handler = listeners.get(modeSupplier.get());
                if (handler != null) handler.onComponentEvent(event);
            });
        }
        if (globalItemClickListener != null) listing.addItemClickListener(globalItemClickListener);

        if (autoCreateColumns && !columns.isEmpty()) {
            for (String colKey : columns) {
                if (isNumericBeanProperty(beanType, colKey)) {
                    listing.getAllColumns().stream()
                            .filter(col -> colKey.equals(col.getKey()))
                            .findFirst()
                            .ifPresent(col -> {
                                col.setPartNameGenerator(item -> "col-numeric");
                                col.setHeaderPartName("col-numeric");
                            });
                }
            }
        }

        // ── Actions column ──────────────────────────────────────────────��─────
        if (!rowActions.isEmpty()) {
            if (highPerformanceActions) {
                addHighPerformanceActionColumn(grid, List.copyOf(rowActions));
            } else {
                addActionColumn(grid, List.copyOf(rowActions));
            }
        }

        applyPropertyColumnWidths(grid);

        if (mobileViewColumn) {
            listing.setMobileColumn(mobileColumnRenderer);
            if (mobileViewHeaderText != null) listing.setMobileHeader(mobileViewHeaderText);
            else if (mobileViewHeaderComponent != null) listing.setMobileHeader(mobileViewHeaderComponent);
        }

        DynamicFilterPanel<T> panel = null;
        if (includeFilterPanel) {
            panel = createFilterPanel();
            panel.setAdvancedMode(filterPanelAdvancedMode);
        }

        // Build the visible GridToolbar up front so its own search field and filter dialog can be
        // wired directly into the fetch closure and page-size selector below — no headless duplicate
        // search TextField needed.
        var toolbarBuilder = Components.gridToolbar(gridHeaderContextComponents).selectionListing(listing);
        if (searchLocalizable != null) {
            toolbarBuilder.searchPlaceholder(searchLocalizable);
        }
        if (panel != null) {
            toolbarBuilder.filterPanel(panel);
        }
        // Escape hatch: let callers add toolbar-level customisations (primaryAction, bulkAction,
        // optionsMenuAction, etc.) before the toolbar is built, without disturbing the auto
        // search/filter/pagination wiring above and below.
        if (toolbarCustomizer != null) {
            toolbarCustomizer.accept(toolbarBuilder);
        }
        GridToolbar toolbar = toolbarBuilder.build();
        if (matrix) toolbar.setMatrixListing(listing);

        // GridToolbar retains filter values across open/close by default; reset on every open when disabled.
        if (panel != null && !retainFilterValues) {
            final DynamicFilterPanel<T> resetPanel = panel;
            toolbar.getFilterDialog().addOpenedChangeListener(e -> {
                if (e.isOpened()) {
                    resetPanel.resetAll();
                }
            });
        }

        final boolean fSearchEnabled = searchLocalizable != null;
        final TextField fSearch = toolbar.getSearchField();
        final DynamicFilterPanel<T> fPanel = panel;

        var sb = (ItemListingPageSizeSelector.Builder) ItemListingPageSizeSelector.of(listing);
        sb.withOptions(new ArrayList<>(pageSizes));
        sb.withDefaultSize(defaultPageSize);
        var bar = new ItemListingPaginationBar<>(listing);
        sb.withPaginationBar(bar);
        ListingQueryContextTracker queryContextTracker = new ListingQueryContextTracker();

        if (fetchCallback != null || filteredFetchCallback != null || columnAwareFilteredFetchCallback != null) {
            if (includeFilterPanel && filteredFetchCallback == null && columnAwareFilteredFetchCallback == null) {
                log.warn("ListingBundleConfigurer: withFilterPanel() is active but the fetch callback does not accept a QueryFilter. " +
                        "Use .fetch((q, text, filter, sort) -> ...) so the filter is applied to your query.");
            }
            final List<String> fColumns = List.copyOf(columns);
            final ListingBundleConfigurer.FetchCallback<T> fCallback = this.fetchCallback;
            final ListingBundleConfigurer.FilteredFetchCallback<T> fFiltered = this.filteredFetchCallback;
            final ListingBundleConfigurer.ColumnAwareFilteredFetchCallback<T> fColAware = this.columnAwareFilteredFetchCallback;
            final Class<T> fBeanType = this.beanType;
            final java.util.function.Supplier<QueryFilter> fQuick = this.quickFilter;
            CallbackDataProvider.FetchCallback<T, Void> wrappedFetch = q -> {
                String text = fSearchEnabled ? fSearch.getValue() : "";
                QueryFilter qf = fPanel != null ? fPanel.getQueryFilter().orElse(null) : null;
                QueryFilter quick = fQuick != null ? fQuick.get() : null;
                if (quick != null) {
                    qf = qf == null ? quick : qf.and(quick);
                }
                QuerySort sort = toQuerySort(q.getSortOrders(), fBeanType);
                queryContextTracker.update(new ListingQueryContext(text, qf, sort));
                if (fColAware != null)
                    return fColAware.fetch(q, text, qf, sort, fColumns);
                if (fFiltered != null)
                    return fFiltered.fetch(q, text, qf, sort);
                return fCallback.fetch(q, text, sort);
            };
            sb.withLazyFetch(wrappedFetch, null);
        }

        if (fSearchEnabled) sb.withSearchField(fSearch);
        if (panel != null) sb.withFilterResetSignal(panel);

        ItemListingPageSizeSelector<T, ?> selector = sb.build();

        ListingBundle<T> bundle = new ListingBundle<>(listing, bar, selector, toolbar, panel,
                gridHeaderTitle, paginatedMode,
                emptyState, noResultsState, queryContextTracker);


        // Wire item-count listener so the bundle can update empty-state visibility after each fetch.
        if (emptyState != null || noResultsState != null) {
            selector.setItemCountListener(bundle::onDataFetched);
        }

        // ── Post-processor ────────────────────────────────────────────────────
        if (postProcessor != null) {
            postProcessor.accept(listing);
        }

        if (rowVariants != null) bundle.rowVariants(rowVariants);
        rowAccents.forEach(bundle::rowAccent);
        bundle.summaryFooterAccent(summaryFooterAccent);
        if (summaryFooter != null) bundle.summaryFooter(summaryFooter);

        if (!styleNames.isEmpty()) {
            bundle.addClassNames(styleNames.toArray(String[]::new));
        }

        return bundle;
    }

    /**
     * Adds a frozen-to-end actions column to the grid.
     *
     * <p>Both variants are O(1) server-side — zero server-side components per row, entirely
     * rendered client-side via {@link LitRendererBuilder}. The two only differ visually:</p>
     * <ul>
     *   <li><b>Default (⋮ dropdown):</b> a single {@code <details>} disclosure trigger per row,
     *       opening a small panel listing all registered actions — visually equivalent to the
     *       former {@code MenuBar}-based rendering, but without any per-row server component.</li>
     *   <li><b>{@code withHighPerformanceActions()}:</b> renders one icon button per action
     *       directly in the row (e.g. [✏][🗑]) instead of a dropdown.</li>
     * </ul>
     */
    @SuppressWarnings("unchecked")
    private void addActionColumn(com.vaadin.flow.component.grid.Grid<T> grid,
                                 List<ListingBundleConfigurer.RowAction<T>> actions) {
        if (highPerformanceActions) {
            addHighPerformanceActionColumn(grid, actions);
        } else {
            addDropdownActionColumn(grid, actions);
        }
    }

    /**
     * Default ⋮ dropdown variant — O(1) server-side. Renders a native
     * {@code <details>}/{@code <summary>} disclosure per row via
     * {@link LitRendererBuilder#actionMenu(Consumer)}; no per-row {@code MenuBar}
     * or {@code ComponentRenderer} instance is created.
     */
    @SuppressWarnings("unchecked")
    private void addDropdownActionColumn(com.vaadin.flow.component.grid.Grid<T> grid,
                                         List<ListingBundleConfigurer.RowAction<T>> actions) {
        LitRendererBuilder<T> builder = LitRendererBuilder.<T>create()
                .actionMenu(menu -> {
                    // A row where no action applies shows no menu at all.
                    menu.attribute("?hidden", "${!item.rowActionsAny}");
                    menu.triggerAriaLabel(LocalizationProvider.localize("More actions", "listing_bundle.more_actions_aria"));
                    if (rowActionsIcon != null) {
                        menu.triggerIcon(rowActionsIcon.path());
                    }
                    for (int i = 0; i < actions.size(); i++) {
                        ListingBundleConfigurer.RowAction<T> action = actions.get(i);
                        String iconName = action.icon() == null ? null
                                : action.icon().path();
                        menu.withItem(iconName, action.label(), action.destructive() ? "error" : null, "action" + i,
                                hiddenBinding(action, i));
                    }
                });
        registerRowActionVisibility(builder, actions);
        for (int i = 0; i < actions.size(); i++) {
            final ListingBundleConfigurer.RowAction<T> action = actions.get(i);
            builder.withFunction("action" + i, (item, key) -> action.handler().accept(item));
        }

        LitRenderer<T> litRenderer = builder.build();
        var col = grid.addColumn(litRenderer);
        col.setKey("__actions");
        col.setHeader("");
        col.setAutoWidth(true);
        col.setFlexGrow(0);
        col.setFrozenToEnd(true);
        col.addClassName(CssClasses.CLASS_ACTION_COLUMN);
    }

    /**
     * High-performance variant of the actions column.
     *
     * <p><b>Cost:</b> O(1) server-side — <em>zero</em> server-side components per row.
     * The entire cell is rendered client-side by a {@code LitRenderer}, built here via the
     * type-safe {@link LitRendererBuilder} DSL instead of a hand-rolled HTML template
     * string: one {@code <vaadin-button>} per registered action, each wired to its own
     * {@code withFunction} handler.</p>
     *
     * <p><b>Visual:</b> renders individual icon buttons per row (e.g. [✏][🗑]) rather
     * than a ⋮ dropdown. For the ⋮ dropdown style omit {@code withHighPerformanceActions()}
     * and use the default {@code actionMenu()}-based path — both are O(1).</p>
     */
    @SuppressWarnings("unchecked")
    private void addHighPerformanceActionColumn(com.vaadin.flow.component.grid.Grid<T> grid,
                                                List<ListingBundleConfigurer.RowAction<T>> actions) {
        // Function names "action0", "action1", ... avoid any browser-global name collision.
        LitRendererBuilder<T> builder = LitRendererBuilder.<T>create()
                .horizontalLayout(row -> {
                    row.className(CssClasses.CLASS_ACTION_COLUMN_WRAP);
                    for (int i = 0; i < actions.size(); i++) {
                        ListingBundleConfigurer.RowAction<T> action = actions.get(i);
                        String functionName = "action" + i;
                        final String hidden = hiddenBinding(action, i);
                        row.vaadinButton(b -> {
                            if (hidden != null) {
                                b.attribute("?hidden", hidden);
                            }
                            if (action.icon() != null) {
                                String iconName = action.icon().path();
                                b.theme(action.destructive() ? "icon tertiary error" : "icon tertiary")
                                        .onClick(functionName)
                                        .attribute("title", action.label())
                                        .icon(ic -> ic.icon(iconName));
                            } else {
                                b.theme(action.destructive() ? "tertiary error" : "tertiary")
                                        .onClick(functionName)
                                        .text(action.label());
                            }
                        });
                    }
                });

        registerRowActionVisibility(builder, actions);
        // Register one withFunction per action — each handler receives the row item directly.
        for (int i = 0; i < actions.size(); i++) {
            final ListingBundleConfigurer.RowAction<T> action = actions.get(i);
            builder.withFunction("action" + i, (item, key) -> action.handler().accept(item));
        }

        LitRenderer<T> litRenderer = builder.build();

        var col = grid.addColumn(litRenderer);
        col.setKey("__actions");
        col.setHeader(LocalizationProvider.localize("Actions", "listing_bundle.actions"));
        col.setAutoWidth(true);
        col.setFlexGrow(0);
        col.setFrozenToEnd(true);
        col.addClassName(CssClasses.CLASS_ACTION_COLUMN);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private DynamicFilterPanel<T> createFilterPanel() {
        List<Property<?>> filterProperties = resolveFilterPanelProperties();
        if (filterProperties.isEmpty()) {
            return DynamicFilterPanel.of(beanType);
        }

        Property<?>[] properties = filterProperties.toArray(new Property<?>[0]);
        return (DynamicFilterPanel) DynamicFilterPanel.ofProperties(properties);
    }

    private List<Property<?>> resolveFilterPanelProperties() {
        BeanPropertySet<T> beanPropertySet = BeanPropertySet.create(beanType);
        Set<String> hidden = hiddenColumns.isEmpty() ? Set.of() : new LinkedHashSet<>(hiddenColumns);

        if (!autoCreateColumns) {
            return allVisibleBeanProperties(beanPropertySet, hidden);
        }

        if (!columns.isEmpty()) {
            List<Property<?>> configured = configuredVisibleBeanProperties(beanPropertySet, columns, hidden);
            if (!configured.isEmpty()) {
                return configured;
            }
        }

        return allVisibleBeanProperties(beanPropertySet, hidden);
    }

    private static List<Property<?>> allVisibleBeanProperties(BeanPropertySet<?> beanPropertySet, Set<String> hidden) {
        List<Property<?>> properties = new ArrayList<>();
        for (PathProperty<?> property : beanPropertySet) {
            if (!hidden.contains(property.relativeName())) {
                properties.add(property);
            }
        }
        return properties;
    }

    private static List<Property<?>> configuredVisibleBeanProperties(BeanPropertySet<?> beanPropertySet,
                                                                    Iterable<String> propertyNames,
                                                                    Set<String> hidden) {
        List<Property<?>> properties = new ArrayList<>();
        for (String propertyName : propertyNames) {
            if (propertyName == null || propertyName.isBlank() || hidden.contains(propertyName)) {
                continue;
            }
            beanPropertySet.getProperty(propertyName).ifPresent(properties::add);
        }
        return properties;
    }

    // ── ComponentConfigurator / HasSizeConfigurator / HasStyleConfigurator no-ops ─
    // ListingBundle sizing and styling are managed at the container level, not here.

    @Override public C id(String id) { return getConfigurator(); }
    @Override public C visible(boolean visible) { return getConfigurator(); }
    @Override public C elementConfiguration(Consumer<Element> element) { return getConfigurator(); }
    @Override public C withThemeName(String themeName) { return getConfigurator(); }
    @Override public C withEventListener(String eventType, DomEventListener listener) { return getConfigurator(); }
    @Override public C withEventListener(String eventType, DomEventListener listener, String filter) { return getConfigurator(); }
    @Override public C withAttachListener(ComponentEventListener<AttachEvent> listener) { return getConfigurator(); }
    @Override public C withDetachListener(ComponentEventListener<DetachEvent> listener) { return getConfigurator(); }
    @Override public C width(String width) { return getConfigurator(); }
    @Override public C height(String height) { return getConfigurator(); }
    @Override public C minWidth(String minWidth) { return getConfigurator(); }
    @Override public C maxWidth(String maxWidth) { return getConfigurator(); }
    @Override public C minHeight(String minHeight) { return getConfigurator(); }
    @Override public C maxHeight(String maxHeight) { return getConfigurator(); }
    @Override
    public C styleNames(String... styleNames) {
        Objects.requireNonNull(styleNames, "styleNames must not be null");
        for (String styleName : styleNames) {
            this.styleNames.add(Objects.requireNonNull(styleName, "styleName must not be null"));
        }
        return getConfigurator();
    }

    @Override
    public C styleName(String styleName) {
        if (styleName != null) {
            if (styleName.indexOf(' ') > 0) {
                this.styleNames.addAll(Arrays.asList(styleName.split("\\s+")));
            } else {
                this.styleNames.add(styleName);
            }
        }
        return getConfigurator();
    }
    @SuppressWarnings("unused")
    public C enabled(boolean enabled) { return getConfigurator(); }

    // ── Private helpers ────────────────────────────────────────────────────────

    @Override
    public C onItemClick(ComponentEventListener<ItemClickEvent<T>> listener) {
        this.globalItemClickListener = Objects.requireNonNull(listener);
        return getConfigurator();
    }

    private static boolean isNumericBeanProperty(Class<?> beanType, String propertyName) {
        try {
            var field = beanType.getDeclaredField(propertyName);
            if (!TypeUtils.isNumber(field.getType())) return false;
            if ("id".equalsIgnoreCase(propertyName)) return false;
            for (var annotation : field.getAnnotations()) {
                String name = annotation.annotationType().getSimpleName();
                if ("Id".equals(name) || "Identifier".equals(name)) return false;
            }
            return true;
        } catch (NoSuchFieldException e) {
            return false;
        }
    }

    private void applyPropertyColumnWidths(com.vaadin.flow.component.grid.Grid<T> grid) {
        for (var column : grid.getColumns()) {
            String propertyName = column.getKey();
            if (propertyName == null || propertyName.startsWith("__")) {
                continue;
            }

            int columnLength = EntityFormLayoutSupport.resolveColumnLength(beanType, propertyName);
            if (columnLength <= 0) {
                column.setAutoWidth(true);
                continue;
            }

            // Use the declared character limit as the preferred width, bounded to keep
            // short fields usable and long text fields from dominating the grid.
            column.setAutoWidth(false);
            column.setWidth("clamp(6rem, calc(" + columnLength + "ch + 2rem), 30rem)");
            column.setFlexGrow(0);
        }
    }

    private static QuerySort toQuerySort(List<QuerySortOrder> sortOrders, Class<?> beanType) {
        if (sortOrders == null || sortOrders.isEmpty()) return null;
        List<QuerySort> sorts = new ArrayList<>(sortOrders.size());
        for (QuerySortOrder order : sortOrders) {
            String prop = order.getSorted();
            if (prop == null || prop.isBlank()) continue;
            var direction = order.getDirection() == com.vaadin.flow.data.provider.SortDirection.DESCENDING
                    ? QuerySort.SortDirection.DESCENDING : QuerySort.SortDirection.ASCENDING;
            Class<?> type = isNumericBeanProperty(beanType, prop) ? Number.class : Object.class;
            sorts.add(QuerySort.of(PathProperty.create(prop, type), direction));
        }
        if (sorts.isEmpty()) return null;
        return sorts.size() == 1 ? sorts.getFirst() : QuerySort.of(sorts);
    }
}
