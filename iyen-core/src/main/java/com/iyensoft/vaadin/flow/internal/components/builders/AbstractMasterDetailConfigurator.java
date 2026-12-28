package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

import com.vaadin.flow.function.SerializableConsumer;
import com.vaadin.flow.function.SerializableFunction;
import com.vaadin.flow.function.SerializableSupplier;

import com.holonplatform.core.property.PropertyBox;
import com.holonplatform.core.property.PropertySet;
import com.iyensoft.vaadin.flow.components.ListingBundle;
import com.iyensoft.vaadin.flow.components.builders.FooterConfigurator;
import com.iyensoft.vaadin.flow.components.builders.MaterialHeaderBuilder;
import com.iyensoft.vaadin.flow.components.builders.MaterialHeaderConfigurator;
import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;
import com.iyensoft.vaadin.flow.components.Footer;
import com.iyensoft.vaadin.flow.components.Sheet;
import com.iyensoft.vaadin.flow.components.DetailSyncAware;
import com.iyensoft.vaadin.flow.components.MasterDetailLayout;
import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.components.builders.MasterDetailConfigurator;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.core.query.QueryFilter;
import com.iyensoft.vaadin.flow.components.ChipGroup;
import com.iyensoft.vaadin.flow.internal.components.masterdetail.MobileDetailHost;
import com.iyensoft.vaadin.flow.internal.components.masterdetail.PushMobileDetailHost;
import com.iyensoft.vaadin.flow.internal.components.masterdetail.SelectionHighlighter;
import com.iyensoft.vaadin.flow.internal.components.masterdetail.UrlSelectionSync;
import com.iyensoft.vaadin.flow.internal.components.masterdetail.HierarchicalMaster;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.shared.HasTooltip;
import com.vaadin.flow.data.provider.ItemIndexProvider;

/**
 * Abstract base for all {@link MasterDetailConfigurator} implementations.
 *
 * <p>Wraps a {@link MasterDetailLayout} directly. Concrete subclasses return
 * {@link #getComponent()} from {@code build()} (the Panel pattern).</p>
 *
 * @param <T> item type
 * @param <C> self type
 */
public abstract class AbstractMasterDetailConfigurator<T, C extends MasterDetailConfigurator<T, C>>
        extends AbstractComponentConfigurator<MasterDetailLayout<T>, C>
        implements MasterDetailConfigurator<T, C> {

    /** Bean type supplied at construction time; {@code null} for PropertySet builders. */
    private final Class<T> beanType;

    /** PropertySet supplied at construction time; {@code null} for bean-typed builders. */
    private final PropertySet<?> propertySet;

    /** Viewport mode; when mobile the detail panel is not added to the DOM at build time. */
    private ViewMode viewMode;

    /** Optional host of the detail on mobile (Sheet overlay or pushed screen). */
    private MobileDetailHost mobileHost;

    /** Optional override for the CSS part name used by SelectionHighlighter. */
    private String highlightPartName;

    /** Optional per-item accent CSS class provider. */
    private SerializableFunction<T, String> accentColorProvider;

    /** Optional per-item, always-on row status CSS part name provider (see {@link #withRowPartNameGenerator}). */
    private SerializableFunction<T, String> rowPartNameGenerator;
    private MasterDetailConfigurator.ContextualItemIndexProvider<T> contextualItemIndexProvider;

    /** Bean-typed constructor. */
    protected AbstractMasterDetailConfigurator(MasterDetailLayout<T> component, Class<T> beanType) {
        super(component);
        this.beanType = beanType;
        this.propertySet = null;
    }

    /** PropertySet-typed constructor (item type is {@code PropertyBox}). */
    protected AbstractMasterDetailConfigurator(MasterDetailLayout<T> component, PropertySet<?> propertySet) {
        super(component);
        this.beanType = null;
        this.propertySet = propertySet;
    }

    // ── MasterDetailConfigurator API ──────────────────────────────────────────

    @Override
    public C withHighlightPartName(String partName) {
        this.highlightPartName = partName;
        return getConfigurator();
    }

    @Override
    public C withAccentColorProvider(SerializableFunction<T, String> cssClassProvider) {
        this.accentColorProvider = cssClassProvider;
        getComponent().setAccentColorProvider(cssClassProvider);
        return getConfigurator();
    }

    @Override
    public C withRowPartNameGenerator(SerializableFunction<T, String> partNameGenerator) {
        this.rowPartNameGenerator = partNameGenerator;
        return getConfigurator();
    }

    @Override
    public C viewMode(ViewMode viewMode) {
        this.viewMode = viewMode;
        getComponent().setViewMode(viewMode);
        return getConfigurator();
    }

    @Override
    public C withMobileDetail() {
        this.mobileHost = new PushMobileDetailHost();
        return getConfigurator();
    }

    @Override
    public C withDetailSync(SerializableConsumer<T> handler) {
        getComponent().addSyncDispatcher(handler);
        return getConfigurator();
    }

    /** Returns {@code true} when a mobile ViewMode has been set. */
    boolean isMobile() {
        return viewMode != null && viewMode.isMobile();
    }

    @Override
    public C lazyDetail(Consumer<MasterDetailConfigurator.DetailOptions<T>> setup) {
        if (!isMobile() || mobileHost == null) {
            // Non-mobile or no Sheet: execute setup eagerly at build time.
            DefaultDetailOptions<T> opts = new DefaultDetailOptions<>(new Div());
            setup.accept(opts);
            wireDetailDiv(opts.getDiv(), opts.getSyncHandlers(), getComponent());
            return getConfigurator();
        }

        // Mobile + Sheet: truly lazy — nothing allocated until first tap.
        //
        // IMPORTANT: extract all captures into locals so the lambda holds NO implicit
        // reference to this configurator. Without this, the configurator would be pinned
        // in heap for the entire session lifetime — a significant leak at scale.
        // After first tap, setupRef and nodeRef are nulled so the consumer lambda and the
        // DefaultDetailOptions (and any view-level captures) are immediately eligible for GC.
        final MobileDetailHost localHost = mobileHost;
        final MasterDetailLayout<T> layout = getComponent();
        final List<SerializableConsumer<Object>> dispatchers = new ArrayList<>();
        final boolean[] initialized = { false };

        @SuppressWarnings("unchecked")
        final Consumer<MasterDetailConfigurator.DetailOptions<T>>[] setupRef = new Consumer[]{ setup };
        @SuppressWarnings("unchecked")
        final DefaultDetailOptions<T>[] nodeRef = new DefaultDetailOptions[]{ new DefaultDetailOptions<>(new Div()) };

        layout.addSyncDispatcher(item -> {
            if (!initialized[0]) {
                initialized[0] = true;
                // ▶ Only here are the detail components constructed (first tap).
                setupRef[0].accept(nodeRef[0]);
                collectSyncAware(nodeRef[0].getDiv(), dispatchers);
                dispatchers.addAll(nodeRef[0].getSyncHandlers());

                // Distribute to the mobile host slots (same logic as wireMobileDetail).
                MaterialHeader dh = nodeRef[0].getDetailHeader();
                Footer df   = nodeRef[0].getDetailFooter();
                List<Component> body = nodeRef[0].getBodyComponents();
                if (dh != null) {
                    localHost.decorateHeader(dh);
                    localHost.setHeader(dh);
                }
                if (!body.isEmpty()) {
                    localHost.setContent(body.toArray(new Component[0]));
                }
                if (df != null) {
                    localHost.setFooter(df);
                }

                localHost.attach(layout);
                // Release one-shot state so GC can collect early.
                nodeRef[0] = null;
                setupRef[0] = null;
            }
            dispatchers.forEach(h -> h.accept(item));
            localHost.open();
        });
        return getConfigurator();
    }

    /**
     * Collects all {@link DetailSyncAware} dispatchers from {@code div} and merges the
     * explicit {@code syncHandlers} list, then registers them all on {@code layout} and
     * appends {@code div} as a direct child.
     */
    private static <T> void wireDetailDiv(Div div,
                                          List<SerializableConsumer<Object>> syncHandlers,
                                          MasterDetailLayout<T> layout) {
        List<SerializableConsumer<Object>> dispatchers = new ArrayList<>();
        collectSyncAware(div, dispatchers);
        dispatchers.addAll(syncHandlers);
        dispatchers.forEach(h -> layout.addSyncDispatcher(item -> h.accept(item)));
        layout.add(div);
    }

    @Override
    public C withUrlSync(SerializableFunction<T, String> idExtractor,
                         SerializableFunction<String, Optional<T>> itemLoader) {
        return withUrlSync(idExtractor, itemLoader, UrlSelectionSync.DEFAULT_PARAM_NAME);
    }

    @Override
    public C withUrlSync(SerializableFunction<T, String> idExtractor,
                         SerializableFunction<String, Optional<T>> itemLoader,
                         String paramName) {
        getComponent().setUrlSync(UrlSelectionSync.<T>builder()
                .idExtractor(idExtractor)
                .itemLoader(itemLoader)
                .paramName(paramName)
                .build());
        return getConfigurator();
    }

    @Override
    public C withAutoSelect() {
        getComponent().enableAutoSelect();
        return getConfigurator();
    }

    @Override
    public C withCollapsibleMaster(boolean collapsed, boolean toggleButton) {
        getComponent().setMasterToggleVisible(toggleButton).setMasterCollapsed(collapsed);
        return getConfigurator();
    }

    @Override
    public C withInitialItem(SerializableSupplier<Optional<T>> initialItemLoader) {
        getComponent().setInitialItemSupplier(initialItemLoader);
        return getConfigurator();
    }

    @Override
    public C withItemIndexProvider(ItemIndexProvider<T, ?> itemIndexProvider) {
        getComponent().setItemIndexProvider(itemIndexProvider);
        return getConfigurator();
    }

    @Override
    public C withListingItemIndexProvider(
            MasterDetailConfigurator.ContextualItemIndexProvider<T> itemIndexProvider) {
        this.contextualItemIndexProvider = Objects.requireNonNull(itemIndexProvider,
                "itemIndexProvider must not be null");
        return getConfigurator();
    }

    @Override
    public C mobile(Div master) {
        getComponent().add(master);
        return getConfigurator();
    }

    @Override
    public C desktop(Div master, Div detail) {
        getComponent().add(master, detail);
        return getConfigurator();
    }

    @Override
    public C master(Consumer<MasterDetailConfigurator.MasterOptions<T>> configure) {
        DefaultMasterOptions<T> opts = new DefaultMasterOptions<>(new Div(), getComponent(), beanType,
                propertySet, highlightPartName, accentColorProvider, rowPartNameGenerator,
                contextualItemIndexProvider);
        configure.accept(opts);
        opts.wire();
        return getConfigurator();
    }

    @Override
    public C detail(Consumer<MasterDetailConfigurator.DetailOptions<T>> configure) {
        DefaultDetailOptions<T> opts = new DefaultDetailOptions<>(new Div());
        configure.accept(opts);
        if (isMobile()) {
            if (mobileHost != null) {
                wireMobileDetail(opts, mobileHost);
            } else {
                // No Sheet: register explicit handlers only; nothing is attached to DOM.
                opts.getSyncHandlers().forEach(h ->
                        getComponent().addSyncDispatcher(item -> h.accept(item)));
            }
        } else {
            wireDetailDiv(opts.getDiv(), opts.getSyncHandlers(), getComponent());
        }
        return getConfigurator();
    }

    /**
     * Wires a fully-configured detail panel into the mobile detail host (Sheet overlay or
     * pushed screen): detail {@code MaterialHeader} → header, body components → content,
     * detail {@code Footer} → footer. The host adds its own close/back affordance to the header.
     */
    private void wireMobileDetail(DefaultDetailOptions<T> opts, MobileDetailHost host) {
        List<SerializableConsumer<Object>> dispatchers = new ArrayList<>();
        collectSyncAware(opts.getDiv(), dispatchers);
        dispatchers.addAll(opts.getSyncHandlers());

        MaterialHeader detailHeader = opts.getDetailHeader();
        Footer detailFooter = opts.getDetailFooter();
        List<Component> body = opts.getBodyComponents();

        if (detailHeader != null) {
            host.decorateHeader(detailHeader);
            host.setHeader(detailHeader);
        }
        if (!body.isEmpty()) {
            host.setContent(body.toArray(new Component[0]));
        }
        if (detailFooter != null) {
            host.setFooter(detailFooter);
        }

        dispatchers.forEach(h -> getComponent().addSyncDispatcher(item -> h.accept(item)));
        getComponent().addSyncDispatcher(__ -> host.open());
        host.attach(getComponent());
    }

    // ── AbstractComponentConfigurator plumbing ────────────────────────────────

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

    // ── Inner: AbstractPanelOptions ───────────────────────────────────────────

    /**
     * Shared base for {@link DefaultMasterOptions} and {@link DefaultDetailOptions}.
     * <p>Holds the panel {@link Div} and the explicit sync-handler list, and provides
     * the Consumer-based {@code materialHeader/footer/content/styleName} methods so neither
     * subclass duplicates that logic.
     */
    private static abstract class AbstractPanelOptions<C> {

        protected final Div div;
        protected final List<SerializableConsumer<Object>> syncHandlers = new ArrayList<>();

        AbstractPanelOptions(Div div) {
            this.div = div;
        }

        protected abstract C self();


        public C materialHeader(Consumer<MaterialHeaderConfigurator<?>> configure) {
            if (configure != null) {
                MaterialHeaderBuilder builder = MaterialHeaderBuilder.create();
                configure.accept(builder);
                div.addComponentAsFirst(builder.build());
            }
            return self();
        }

        public C footer(Consumer<FooterConfigurator<?>> configure) {
            if (configure != null) {
                Footer f = new Footer();
                configure.accept(FooterConfigurator.configure(f));
                div.add(f);
            }
            return self();
        }

        public C content(Component... components) {
            if (components != null) div.add(components);
            return self();
        }

        public C styleName(String... styleNames) {
            if (styleNames != null) div.addClassNames(styleNames);
            return self();
        }

        Div getDiv() { return div; }
        List<SerializableConsumer<Object>> getSyncHandlers() { return syncHandlers; }
    }

    // ── Inner: DefaultMasterOptions ───────────────────────────────────────────

    /**
     * Consumer-receivable master panel options. Extends {@link AbstractPanelOptions}
     * for shared header/footer/content/styleName logic. Wires the listing + selection
     * machinery after the consumer has fully configured it.
     */
    private static final class DefaultMasterOptions<T>
            extends AbstractPanelOptions<MasterDetailConfigurator.MasterOptions<T>>
            implements MasterDetailConfigurator.MasterOptions<T> {

        private final MasterDetailLayout<T> layout;
        private final Class<T> beanType;
        private final PropertySet<?> propertySet;
        private final String highlightPartName;
        private final SerializableFunction<T, String> accentColorProvider;
        private final SerializableFunction<T, String> rowPartNameGenerator;
        private final MasterDetailConfigurator.ContextualItemIndexProvider<T> contextualItemIndexProvider;
        private SerializableFunction<T, ?> selectionKeyExtractor;
        private ListingBundle<?> builtBundle;
        private boolean treeConfigured;
        private DefaultChipsOptions chipsOptions;
        private QueryFilter activeChipFilter;

        DefaultMasterOptions(Div div, MasterDetailLayout<T> layout,
                             Class<T> beanType, PropertySet<?> propertySet,
                             String highlightPartName, SerializableFunction<T, String> accentColorProvider,
                             SerializableFunction<T, String> rowPartNameGenerator,
                             MasterDetailConfigurator.ContextualItemIndexProvider<T> contextualItemIndexProvider) {
            super(div);
            this.layout = layout;
            this.beanType = beanType;
            this.propertySet = propertySet;
            this.highlightPartName = highlightPartName;
            this.accentColorProvider = accentColorProvider;
            this.rowPartNameGenerator = rowPartNameGenerator;
            this.contextualItemIndexProvider = contextualItemIndexProvider;
            div.addClassNames(CssClasses.CLASS_MASTER_VIEW, CssClasses.CLASS_MASTER_VIEW_CONTENT);
        }

        @Override
        protected MasterDetailConfigurator.MasterOptions<T> self() { return this; }

        @Override
        public MasterDetailConfigurator.MasterOptions<T> listing(
                Consumer<MasterDetailConfigurator.ListingOptions<T>> configure) {
            if (treeConfigured || builtBundle != null) {
                throw new IllegalStateException("Configure only one master listing or tree");
            }
            MasterDetailConfigurator.ListingOptions<T> opts = createListingOptions();
            configure.accept(opts);
            builtBundle = extractBundle(opts);
            div.add(builtBundle);
            return this;
        }

        @Override
        public MasterDetailConfigurator.MasterOptions<T> tree(
                MasterDetailConfigurator.HierarchicalDataSource<T> source,
                Consumer<MasterDetailConfigurator.TreeOptions<T>> configure) {
            if (treeConfigured || builtBundle != null) {
                throw new IllegalStateException("Configure only one master listing or tree");
            }
            var options = new HierarchicalMaster<>(layout, source);
            configure.accept(options);
            div.add(options.build());
            treeConfigured = true;
            return this;
        }

        @Override
        public MasterDetailConfigurator.MasterOptions<T> chips(
                Consumer<MasterDetailConfigurator.ChipsOptions> configure) {
            DefaultChipsOptions chips = new DefaultChipsOptions();
            configure.accept(chips);
            this.chipsOptions = chips;
            return this;
        }

        /** Builds the chip rail and places it right below the header, or first when there is none. */
        private void addChipRail() {
            ChipGroup group = chipsOptions.build(this::onChipSelected);
            int index = div.getChildren().findFirst().filter(c -> c instanceof MaterialHeader).isPresent() ? 1 : 0;
            div.addComponentAtIndex(index, group);
        }

        private void onChipSelected(QueryFilter filter) {
            this.activeChipFilter = filter;
            if (builtBundle != null) {
                builtBundle.selector().resetToPage1();
            }
        }

        @SuppressWarnings("unchecked")
        private MasterDetailConfigurator.ListingOptions<T> createListingOptions() {
            MasterDetailConfigurator.ListingOptions<T> opts = newListingOptions();
            opts.withQuickFilter(() -> activeChipFilter);
            return opts;
        }

        @SuppressWarnings("unchecked")
        private MasterDetailConfigurator.ListingOptions<T> newListingOptions() {
            if (propertySet != null) {
                return (MasterDetailConfigurator.ListingOptions<T>)
                        new DefaultPropertyBoxListingOptions(propertySet);
            }
            if (beanType == null) {
                throw new IllegalStateException(
                        "No bean type or PropertySet configured. " +
                        "Use MasterDetailBuilder.create(BeanClass.class) or " +
                        "MasterDetailBuilder.create(PropertySet) to enable listing().");
            }
            return new DefaultBeanListingOptions<>(beanType);
        }

        @SuppressWarnings("unchecked")
        private ListingBundle<T> extractBundle(MasterDetailConfigurator.ListingOptions<T> opts) {
            if (opts instanceof DefaultBeanListingOptions<?> bean) {
                return ((DefaultBeanListingOptions<T>) bean).build();
            }
            if (opts instanceof DefaultPropertyBoxListingOptions pb) {
                return (ListingBundle<T>) pb.build();
            }
            throw new IllegalStateException("Unknown ListingOptions: " + opts.getClass());
        }

        @Override
        public MasterDetailConfigurator.MasterOptions<T> selectionKey(SerializableFunction<T, ?> keyExtractor) {
            this.selectionKeyExtractor = keyExtractor;
            return this;
        }

        @Override
        public MasterDetailConfigurator.MasterOptions<T> card() {
            div.addClassName(CssClasses.CLASS_CARD_2);
            return this;
        }

        /**
         * Called by {@code master(Consumer)} after the consumer exits.
         * At this point {@code selectionKeyExtractor} is fully set, so the highlighter
         * is wired correctly regardless of call order within the lambda.
         *
         * <p>Key-extractor resolution order (first wins):</p>
         * <ol>
         *   <li>Explicit {@link #selectionKey} configured by the caller.</li>
         *   <li>Auto-detected bean identifier field ({@code @Id}, {@code @Identifier},
         *       or field named {@code id}) — ensures value-based comparison when the
         *       managed fetch callback re-fetches and returns new object instances.</li>
         *   <li>Object identity ({@code Function.identity()}) as last resort.</li>
         * </ol>
         */
        @SuppressWarnings("unchecked")
        void wire() {
            if (treeConfigured && chipsOptions != null) {
                throw new IllegalStateException("Master chips() filters a listing; use a ChipGroup and tree.refreshOn() for a hierarchy");
            }
            if (builtBundle != null) {
                ListingBundle<T> typedBundle = (ListingBundle<T>) builtBundle;
                // Required: CSS rules in master-detail-v2.css target
                // .mdl-master-grid::part(first-column-cell mdl-selected) — without this class on
                // the grid element the SelectionHighlighter's part-name generator has no effect.
                typedBundle.listing().getComponent().addClassName(CssClasses.CLASS_MDL_MASTER_GRID);

                // Resolve effective key extractor.
                SerializableFunction<T, ?> effectiveKey = selectionKeyExtractor;
                if (effectiveKey == null && beanType != null) {
                    effectiveKey = detectIdentifierExtractor(beanType);
                }

                SelectionHighlighter<T> highlighter =
                        new SelectionHighlighter<>(typedBundle.listing(), effectiveKey, highlightPartName,
                                rowPartNameGenerator);
                layout.setMasterBundle(typedBundle);
                layout.setMasterHighlighter(highlighter);
                if (contextualItemIndexProvider != null) {
                    layout.setItemIndexProvider((item, query) ->
                            contextualItemIndexProvider.indexOf(item, typedBundle.queryContext()));
                }

                typedBundle.listing().addItemClickListener(event ->
                        layout.selectItem(event.getItem()));
            }
            if (chipsOptions != null) {
                addChipRail();
            }
            layout.add(div);
        }

        /**
         * Detects the identifier field of {@code beanType} by checking, in order:
         * <ol>
         *   <li>Fields annotated with {@code @Identifier} (Holon Platform).</li>
         *   <li>Fields annotated with {@code @Id} (JPA).</li>
         *   <li>Fields named {@code id} (convention).</li>
         * </ol>
         * Walks the class hierarchy.  Returns {@code null} when nothing is found, so
         * {@link SelectionHighlighter} falls back to {@code Function.identity()}.
         */
        private static <B> SerializableFunction<B, ?> detectIdentifierExtractor(Class<B> beanType) {
            Class<?> cls = beanType;
            while (cls != null && cls != Object.class) {
                for (java.lang.reflect.Field field : cls.getDeclaredFields()) {
                    if (isIdentifierField(field)) {
                        field.setAccessible(true);
                        java.lang.reflect.Field captured = field;
                        return item -> {
                            try { return captured.get(item); }
                            catch (IllegalAccessException e) { return item; }
                        };
                    }
                }
                cls = cls.getSuperclass();
            }
            return null;
        }

        private static boolean isIdentifierField(java.lang.reflect.Field field) {
            for (java.lang.annotation.Annotation a : field.getAnnotations()) {
                String name = a.annotationType().getSimpleName();
                if ("Id".equals(name) || "Identifier".equals(name)) return true;
            }
            return "id".equalsIgnoreCase(field.getName());
        }
    }

    // ── Inner: DefaultChipsOptions ────────────────────────────────────────────

    private static final class DefaultChipsOptions implements MasterDetailConfigurator.ChipsOptions {

        private final List<String> labels = new ArrayList<>();
        private final List<QueryFilter> filters = new ArrayList<>();
        private java.util.function.ToLongFunction<QueryFilter> counter;

        @Override
        public MasterDetailConfigurator.ChipsOptions counter(java.util.function.ToLongFunction<QueryFilter> counter) {
            this.counter = counter;
            return this;
        }

        @Override
        public MasterDetailConfigurator.ChipsOptions all(String label) {
            return chip(label, null);
        }

        @Override
        public MasterDetailConfigurator.ChipsOptions chip(String label, QueryFilter filter) {
            labels.add(Objects.requireNonNull(label));
            filters.add(filter);
            return this;
        }

        ChipGroup build(Consumer<QueryFilter> onSelect) {
            ChipGroup group = ChipGroup.create().wrap();
            for (int i = 0; i < labels.size(); i++) {
                boolean active = i == 0;
                if (counter != null) {
                    group.addChip(labels.get(i), counter.applyAsLong(filters.get(i)), active);
                } else {
                    group.addChip(labels.get(i), active);
                }
            }
            group.onSelect(event -> onSelect.accept(filters.get(group.getChips().indexOf(event.getChip()))));
            return group;
        }
    }

    // ── Inner: DefaultDetailOptions ───────────────────────────────────────────

    /**
     * Consumer-receivable detail panel options. Extends {@link AbstractPanelOptions}
     * for shared header/footer/content/styleName logic.
     *
     * <p>Overrides {@link #materialHeader} and {@link #footer} to capture references so that
     * {@link AbstractMasterDetailConfigurator#wireMobileSheet} can distribute them
     * to the correct {@link Sheet} slots (header / content / footer).</p>
     */
    private static final class DefaultDetailOptions<T>
            extends AbstractPanelOptions<MasterDetailConfigurator.DetailOptions<T>>
            implements MasterDetailConfigurator.DetailOptions<T> {

        private MaterialHeader detailHeader;
        private Footer detailFooter;

        DefaultDetailOptions(Div div) {
            super(div);
            div.addClassNames(CssClasses.CLASS_DETAIL_VIEW,CssClasses.CLASS_DETAIL_VIEW_CONTENT);
        }

        @Override
        protected MasterDetailConfigurator.DetailOptions<T> self() { return this; }

        /** Overrides base to also capture the {@link MaterialHeader} reference. */
        @Override
        public MasterDetailConfigurator.DetailOptions<T> materialHeader(Consumer<MaterialHeaderConfigurator<?>> configure) {
            if (configure != null) {
                MaterialHeaderBuilder builder = MaterialHeaderBuilder.create();
                configure.accept(builder);
                MaterialHeader h = builder.build();
                div.addComponentAsFirst(h);
                this.detailHeader = h;
            }
            return self();
        }

        /** Overrides base to also capture the {@link Footer} reference. */
        @Override
        public MasterDetailConfigurator.DetailOptions<T> footer(Consumer<FooterConfigurator<?>> configure) {
            if (configure != null) {
                Footer f = new Footer();
                configure.accept(FooterConfigurator.configure(f));
                div.add(f);
                this.detailFooter = f;
            }
            return self();
        }

        @Override
        @SuppressWarnings("unchecked")
        public MasterDetailConfigurator.DetailOptions<T> withDetailSync(SerializableConsumer<T> handler) {
            if (handler != null) {
                syncHandlers.add(item -> handler.accept((T) item));
            }
            return this;
        }

        MaterialHeader getDetailHeader() { return detailHeader; }
        Footer getDetailFooter() { return detailFooter; }

        /**
         * Returns children of the wrapper div that are neither the detail {@link MaterialHeader}
         * nor the detail {@link Footer} — i.e. the "body" content components.
         */
        List<Component> getBodyComponents() {
            return div.getChildren()
                    .filter(c -> !(c instanceof MaterialHeader) && !(c instanceof Footer))
                    .toList();
        }
    }

    // ── Inner: DefaultBeanListingOptions ─────────────────────────────────────

    private static final class DefaultBeanListingOptions<T>
            extends AbstractListingBundleConfigurer<T, MasterDetailConfigurator.ListingOptions<T>>
            implements MasterDetailConfigurator.ListingOptions<T> {

        DefaultBeanListingOptions(Class<T> beanType) {
            super(beanType);
        }

        @Override
        protected MasterDetailConfigurator.ListingOptions<T> getConfigurator() { return this; }

        ListingBundle<T> build() { return buildBundle(); }
    }

    // ── Inner: DefaultPropertyBoxListingOptions ───────────────────────────────

    /**
     * Slim adapter for PropertySet-backed master listings inside a master-detail context.
     * All fluent configuration is handled by {@link AbstractPropertyBoxListingAdapter};
     * only the class-specific {@link #build()} terminal is defined here.
     */
    private static final class DefaultPropertyBoxListingOptions
            extends AbstractPropertyBoxListingAdapter<MasterDetailConfigurator.ListingOptions<PropertyBox>>
            implements MasterDetailConfigurator.ListingOptions<PropertyBox> {

        DefaultPropertyBoxListingOptions(PropertySet<?> propertySet) {
            super(propertySet);
        }

        @Override
        protected MasterDetailConfigurator.ListingOptions<PropertyBox> self() { return this; }

        ListingBundle<PropertyBox> build() { return buildBundle(); }
    }

    // ── collectSyncAware ──────────────────────────────────────────────────────

    /**
     * Scans {@code root} and its descendants for {@link DetailSyncAware} instances,
     * appending a typed dispatch {@link Consumer} for each one to {@code out}.
     */
    @SuppressWarnings("unchecked")
    private static void collectSyncAware(Component root, List<SerializableConsumer<Object>> out) {
        if (root instanceof DetailSyncAware<?> aware) {
            out.add(item -> ((DetailSyncAware<Object>) aware).onItemSelected(item));
        }
        root.getChildren().forEach(child -> collectSyncAware(child, out));
    }
}
