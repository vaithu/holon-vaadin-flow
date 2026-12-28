package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.Layout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToLongFunction;

import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;
import com.iyensoft.vaadin.flow.components.AccessPolicy;
import com.iyensoft.vaadin.flow.components.EntityFormDefinition;
import com.iyensoft.vaadin.flow.components.EntityFormMode;
import com.iyensoft.vaadin.flow.components.EntityFormSheet;
import com.iyensoft.vaadin.flow.components.Highlight.AccentColor;
import com.iyensoft.vaadin.flow.components.ListingBundleBuilder;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.components.builders.EntityListBuilder;
import com.iyensoft.vaadin.flow.components.builders.EntityListConfigurator;
import com.iyensoft.vaadin.flow.components.builders.EntityDetailBuilder.MasterRow;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityDetailView;
import com.iyensoft.vaadin.flow.internal.components.entity.EntityFormView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.shared.HasTooltip;

/**
 * Base {@link EntityListConfigurator} implementation: it records the declaration of the list, which a concrete builder
 * renders into the {@link Div} it configures.
 *
 * @param <T> the entity type
 * @param <C> the concrete configurator type
 */
public abstract class AbstractEntityListConfigurator<T, C extends EntityListConfigurator<T, C>>
        extends AbstractComponentConfigurator<Div, C> implements EntityListConfigurator<T, C> {

    /**
     * One block of a composed layout: a framework part, a named device-specific slot, or a component of the caller.
     */
    protected record LayoutItem(String part, String slot, Supplier<Component> custom) {
    }

    /**
     * One entry of the actions column: {@code visibleFor} is null when the entry applies to every row.
     */
    protected record RowActionSpec<E>(LucideIcon icon, String label, Predicate<E> visibleFor, boolean destructive,
            Consumer<E> handler) {
    }

    /**
     * One button of the toolbar that acts on the ticked rows: {@code appliesTo} is null when it fits every row.
     */
    protected record BulkActionSpec<E>(LucideIcon icon, String label, boolean destructive, Predicate<E> appliesTo,
            Consumer<List<E>> handler, String permission) {
    }

    protected record MenuActionSpec(LucideIcon icon, String label, Runnable handler) {
    }

    protected final List<MenuActionSpec> menuActions = new ArrayList<>();

    protected static final Function<Object, Object> IDENTITY = Function.identity();

    protected EntityListBuilder.Rows<T> rows;
    protected ToLongFunction<QueryFilter> counter = filter -> -1;
    protected EntityListBuilder.Locator<T> locator;
    protected com.holonplatform.core.query.QuerySort defaultSort;

    protected final Map<String, Supplier<?>> kpiQueries = new LinkedHashMap<>();
    protected final Map<String, QueryFilter> filters = new LinkedHashMap<>();
    protected String title = "";
    protected Function<Long, MaterialHeader> header;
    protected Supplier<Component> top;
    protected List<LayoutItem> layoutItems;
    protected String resultLabel;
    protected Consumer<ListingBundleBuilder<T>> table;
    protected String searchPrompt = UIUtils.translate("Search…", "entity_list.search_prompt");
    protected boolean advancedFilters = true;
    protected Consumer<T> onOpen;
    protected String createLabel;
    protected Runnable onCreate;
    protected Consumer<Runnable> onRefresh;
    protected Runnable refreshHook = () -> {
    };
    protected Class<? extends Component> listRoute;
    protected Class<? extends Component> detailRoute;
    protected final List<RowActionSpec<T>> rowActions = new ArrayList<>();
    protected final List<BulkActionSpec<T>> bulkActions = new ArrayList<>();
    protected AccessPolicy policy;
    protected String accessPermission;
    protected String accessDetail;
    protected Function<Throwable, String> errorDetail;
    @SuppressWarnings("unchecked")
    protected Function<T, ?> id = (Function<T, ?>) (Function<?, ?>) IDENTITY;
    protected Function<T, AccentColor> statusTone = item -> null;
    protected Function<T, MasterRow> masterRow;
    protected String masterTitle;
    protected Supplier<Component> masterAction;

    protected AbstractEntityListConfigurator(Div component) {
        super(component);
    }

    @Override
    public C rows(EntityListBuilder.Rows<T> rows) {
        this.rows = Objects.requireNonNull(rows, "rows must not be null");
        return getConfigurator();
    }

    @Override
    public C count(ToLongFunction<QueryFilter> count) {
        this.counter = Objects.requireNonNull(count, "count must not be null");
        return getConfigurator();
    }

    @Override
    public C positionOf(EntityListBuilder.Locator<T> locator) {
        this.locator = Objects.requireNonNull(locator, "locator must not be null");
        return getConfigurator();
    }

    @Override
    public C defaultSort(com.holonplatform.core.Path<?> property, com.holonplatform.core.query.QuerySort.SortDirection direction) {
        this.defaultSort = com.holonplatform.core.query.QuerySort.of(Objects.requireNonNull(property),
                Objects.requireNonNull(direction));
        return getConfigurator();
    }

    @Override
    public C kpi(String name, Supplier<?> query) {
        kpiQueries.put(Objects.requireNonNull(name), Objects.requireNonNull(query));
        return getConfigurator();
    }

    /** The chosen sort, or the declared default when none is chosen. */
    protected com.holonplatform.core.query.QuerySort orDefault(com.holonplatform.core.query.QuerySort sort) {
        return sort != null ? sort : defaultSort;
    }

    @Override
    public C title(String title) {
        this.title = Objects.requireNonNull(title);
        return getConfigurator();
    }

    @Override
    public C resultLabel(String label) {
        this.resultLabel = Objects.requireNonNull(label);
        return getConfigurator();
    }

    @Override
    public C header(Function<Long, MaterialHeader> header) {
        this.header = Objects.requireNonNull(header, "header must not be null");
        return getConfigurator();
    }

    @Override
    public C chips(String label, QueryFilter filter) {
        filters.put(Objects.requireNonNull(label), filter);
        return getConfigurator();
    }

    @Override
    public C banner(Supplier<Component> top) {
        this.top = top;
        return getConfigurator();
    }

    @Override
    public C layout(Consumer<EntityListBuilder.Layout> layout) {
        List<LayoutItem> items = new ArrayList<>();
        layout.accept(new EntityListBuilder.Layout() {
            private EntityListBuilder.Layout part(String name) {
                items.add(new LayoutItem(name, null, null));
                return this;
            }

            @Override
            public EntityListBuilder.Layout title() {
                return part("title");
            }

            @Override
            public EntityListBuilder.Layout search() {
                return part("search");
            }

            @Override
            public EntityListBuilder.Layout filters() {
                return part("filters");
            }

            @Override
            public EntityListBuilder.Layout caption() {
                return part("caption");
            }

            @Override
            public EntityListBuilder.Layout stats() {
                return part("stats");
            }

            @Override
            public EntityListBuilder.Layout slot(String name) {
                Objects.requireNonNull(name, "slot name must not be null");
                if (name.isBlank()) {
                    throw new IllegalArgumentException("slot name must not be blank");
                }
                items.add(new LayoutItem(null, name, null));
                return this;
            }

            @Override
            public EntityListBuilder.Layout rows() {
                return part("rows");
            }

            @Override
            public EntityListBuilder.Layout add(Supplier<Component> component) {
                items.add(new LayoutItem(null, null, Objects.requireNonNull(component)));
                return this;
            }
        });
        this.layoutItems = items;
        return getConfigurator();
    }

    @Override
    public C listing(Consumer<ListingBundleBuilder<T>> customizer) {
        this.table = customizer;
        return getConfigurator();
    }

    @Override
    public C searchPrompt(String prompt) {
        this.searchPrompt = prompt;
        return getConfigurator();
    }

    @Override
    public C advancedFilters(boolean enabled) {
        this.advancedFilters = enabled;
        return getConfigurator();
    }

    @Override
    public C onOpen(Consumer<T> onOpen) {
        this.onOpen = onOpen;
        return getConfigurator();
    }

    @Override
    public C onCreate(String label, Runnable onCreate) {
        this.createLabel = label;
        this.onCreate = onCreate;
        return getConfigurator();
    }

    @Override
    public C onRefresh(Consumer<Runnable> starter) {
        this.onRefresh = starter;
        return getConfigurator();
    }

    @Override
    public C menuAction(LucideIcon icon, String label, Runnable handler) {
        menuActions.add(new MenuActionSpec(Objects.requireNonNull(icon), Objects.requireNonNull(label),
                Objects.requireNonNull(handler)));
        return getConfigurator();
    }

    @Override
    public C route(Class<? extends Component> listView) {
        this.listRoute = Objects.requireNonNull(listView);
        return getConfigurator();
    }

    @Override
    public C detail(Class<? extends Component> detailView) {
        Objects.requireNonNull(detailView);
        this.detailRoute = detailView;
        // the identity is read when a row is opened, after the bean has been inspected for its key
        this.onOpen = item -> EntityDetailView.navigateTo(detailView, id.apply(item));
        return getConfigurator();
    }

    @Override
    public C create(String label, Class<? extends Component> formView) {
        Objects.requireNonNull(formView);
        return onCreate(label, () -> UI.getCurrent().navigate(formView));
    }

    @Override
    public C create(String label, EntityFormDefinition<?> definition) {
        return create(label, definition, EntityFormMode.AUTO);
    }

    @Override
    public C create(String label, EntityFormDefinition<?> definition, EntityFormMode mode) {
        Objects.requireNonNull(definition, "definition must not be null");
        Objects.requireNonNull(mode, "mode must not be null");
        if (!definition.mayCreate()) {
            return getConfigurator();
        }
        return onCreate(label, () -> {
            if (!definition.mayCreate()) {
                return;
            }
            if (definition.resolve(mode) == EntityFormMode.SHEET) {
                EntityFormSheet.create(definition).onSaved(() -> refreshHook.run()).open();
            } else {
                EntityFormView.navigateToCreate(definition);
            }
        });
    }

    @Override
    public C rowAction(LucideIcon icon, String label, Consumer<T> handler) {
        return addRowAction(icon, label, null, false, handler);
    }

    @Override
    public C rowAction(LucideIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler) {
        return addRowAction(icon, label, Objects.requireNonNull(visibleFor, "visibleFor must not be null"), false,
                handler);
    }

    @Override
    public C destructiveRowAction(LucideIcon icon, String label, Consumer<T> handler) {
        return addRowAction(icon, label, null, true, handler);
    }

    @Override
    public C destructiveRowAction(LucideIcon icon, String label, Predicate<T> visibleFor, Consumer<T> handler) {
        return addRowAction(icon, label, Objects.requireNonNull(visibleFor, "visibleFor must not be null"), true,
                handler);
    }

    private C addRowAction(LucideIcon icon, String label, Predicate<T> visibleFor, boolean destructive,
            Consumer<T> handler) {
        rowActions.add(new RowActionSpec<>(icon, Objects.requireNonNull(label, "label must not be null"), visibleFor,
                destructive, Objects.requireNonNull(handler, "An action needs a handler: " + label)));
        return getConfigurator();
    }

    @Override
    public C bulkAction(LucideIcon icon, String label, Consumer<List<T>> handler) {
        return addBulkAction(icon, label, false, null, handler);
    }

    @Override
    public C destructiveBulkAction(LucideIcon icon, String label, Consumer<List<T>> handler) {
        return addBulkAction(icon, label, true, null, handler);
    }

    @Override
    public C bulkAction(LucideIcon icon, String label, Predicate<T> appliesTo, Consumer<List<T>> handler) {
        return addBulkAction(icon, label, false, Objects.requireNonNull(appliesTo, "appliesTo must not be null"),
                handler);
    }

    @Override
    public C destructiveBulkAction(LucideIcon icon, String label, Predicate<T> appliesTo,
            Consumer<List<T>> handler) {
        return addBulkAction(icon, label, true, Objects.requireNonNull(appliesTo, "appliesTo must not be null"),
                handler);
    }

    private C addBulkAction(LucideIcon icon, String label, boolean destructive, Predicate<T> appliesTo,
            Consumer<List<T>> handler) {
        bulkActions.add(new BulkActionSpec<>(icon, Objects.requireNonNull(label, "label must not be null"),
                destructive, appliesTo, Objects.requireNonNull(handler, "An action needs a handler: " + label), null));
        return getConfigurator();
    }

    @Override
    public C permissions(Predicate<String> permitted) {
        this.policy = AccessPolicy.of(permitted);
        return getConfigurator();
    }

    protected AccessPolicy policy() {
        return policy != null ? policy : AccessPolicy.current();
    }

    @Override
    public C requires(String permission) {
        Objects.requireNonNull(permission, "permission must not be null");
        if (bulkActions.isEmpty()) {
            throw new IllegalStateException("requires(...) follows a bulkAction(...)");
        }
        int last = bulkActions.size() - 1;
        BulkActionSpec<T> a = bulkActions.get(last);
        bulkActions.set(last, new BulkActionSpec<>(a.icon(), a.label(), a.destructive(), a.appliesTo(), a.handler(),
                permission));
        return getConfigurator();
    }

    @Override
    public C accessRequires(String permission, String detail) {
        this.accessPermission = Objects.requireNonNull(permission, "permission must not be null");
        this.accessDetail = detail;
        return getConfigurator();
    }

    @Override
    public C errorDetail(Function<Throwable, String> detail) {
        this.errorDetail = Objects.requireNonNull(detail, "detail must not be null");
        return getConfigurator();
    }

    @Override
    public C idOf(Function<T, ?> id) {
        this.id = Objects.requireNonNull(id);
        return getConfigurator();
    }

    @Override
    public C masterRow(Function<T, MasterRow> row) {
        this.masterRow = Objects.requireNonNull(row);
        return getConfigurator();
    }

    @Override
    public C masterTitle(String title) {
        this.masterTitle = Objects.requireNonNull(title);
        return getConfigurator();
    }

    @Override
    public C masterTitle(String title, Supplier<Component> action) {
        this.masterAction = Objects.requireNonNull(action, "action must not be null");
        return masterTitle(title);
    }

    @Override
    public C statusTones(Function<T, String> status, Map<String, AccentColor> tones) {
        Objects.requireNonNull(status, "status must not be null");
        Map<String, AccentColor> copy = Map.copyOf(Objects.requireNonNull(tones, "tones must not be null"));
        this.statusTone = item -> {
            String value = status.apply(item);
            return value == null ? null : copy.get(value);
        };
        return getConfigurator();
    }

    @Override
    protected Optional<HasEnabled> hasEnabled() {
        return Optional.ofNullable(getComponent());
    }

    @Override
    protected Optional<HasSize> hasSize() {
        return Optional.ofNullable(getComponent());
    }

    @Override
    protected Optional<HasStyle> hasStyle() {
        return Optional.ofNullable(getComponent());
    }

    @Override
    protected Optional<HasTooltip> hasTooltip() {
        return Optional.empty();
    }

}
