package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.builders.ColumnBuilder;
import com.holonplatform.vaadin.flow.components.builders.RowBuilder;
import com.holonplatform.vaadin.flow.components.support.ColSpan;
import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.components.builders.DashboardBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.dnd.DragSource;
import com.vaadin.flow.component.dnd.DropTarget;
import com.vaadin.flow.component.html.Div;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.function.SerializableRunnable;
import com.vaadin.flow.shared.Registration;

/**
 * A responsive dashboard layout of {@link DashboardWidget}s and {@link DashboardSection}s.
 *
 * <h3>Layout model</h3>
 * <p>The dashboard is a {@link RowBuilder 12-column CSS grid row}. Every top-level item is wrapped
 * in a cell built with {@link ColumnBuilder}, so the framework's existing {@code col-span-*} /
 * {@code md:col-span-*} / {@code lg:col-span-*} utilities drive the responsive behaviour - no
 * client-side layout code is involved.
 *
 * <p>The number of <em>dashboard columns</em> is configured per breakpoint, mobile-first:
 * {@link #setColumns(int)} sets the base (all viewports) and {@link #setColumns(ViewMode, int)}
 * overrides it from a breakpoint upwards. The defaults are 1 column on phones, 2 from
 * {@link ViewMode#TABLET}, 3 from {@link ViewMode#DESKTOP} and 4 from
 * {@link ViewMode#LARGE_DESKTOP}. Column counts must divide 12 (1, 2, 3, 4, 6 or 12).
 *
 * <p>A widget's footprint is normally chosen with a {@link WidgetSize} preset
 * ({@code SMALL, MEDIUM, LARGE, TALL, WIDE, FULL}). A widget spanning {@code c} columns occupies
 * {@code min(c, columns) * 12 / columns} grid tracks at each breakpoint, so wide widgets
 * gracefully collapse to full width on small screens.
 *
 * <h3>Editing</h3>
 * <p>When {@link #setEditable(boolean) editable}, every item gets a compact toolbar (move
 * backward/forward, shrink/grow width and height, remove) and can be reordered with drag and drop.
 * Widgets dropped on another widget take its position; widgets dropped on a section header are
 * appended to that section; sections can be reordered by dragging their header. User edits fire
 * {@link ItemMovedEvent}, {@link ItemResizedEvent} and {@link ItemRemovedEvent}.
 *
 * <h3>Persistence</h3>
 * <p>Give every widget and section an {@link DashboardWidget#setItemKey(String) item key}, save
 * {@link #getLayout()} from the edit listeners and apply it with {@link #setLayout(DashboardLayout)}
 * after building the dashboard. See {@link DashboardLayout}.
 *
 * <pre>{@code
 * Dashboard dashboard = Dashboard.builder()
 *     .columns(1).columns(ViewMode.TABLET, 2).columns(ViewMode.DESKTOP, 4)
 *     .minimumRowHeight("10rem")
 *     .add(DashboardWidget.builder().title("Revenue").content(chart).size(WidgetSize.LARGE).build())
 *     .addSection("Operations", ordersWidget, stockWidget)
 *     .editable(true)
 *     .withItemMovedListener(e -> persistLayout())
 *     .build();
 * }</pre>
 *
 * <p>All styling lives in {@code context://dashboard.css}; grid primitives come from
 * {@code context://layout.css}.
 *
 * @see DashboardWidget
 * @see DashboardSection
 */
@StyleSheet("context://layout.css")
@StyleSheet("context://dashboard.css")
public class Dashboard extends Div {

    /** Number of CSS grid tracks of the underlying {@link RowBuilder} row. */
    public static final int GRID_TRACKS = 12;

    static final String CLASS_ROOT = CssClasses.CLASS_DASHBOARD;
    static final String CLASS_GRID = CssClasses.CLASS_DASHBOARD_GRID;
    static final String CLASS_CELL = CssClasses.CLASS_DASHBOARD_CELL;
    static final String CLASS_SECTION_CELL = CssClasses.CLASS_DASHBOARD_CELL_SECTION;
    static final String CLASS_TOOLBAR = CssClasses.CLASS_DASHBOARD_TOOLBAR;
    static final String CLASS_EDITABLE = CssClasses.CLASS_DASHBOARD_EDITABLE;
    static final String CLASS_DENSE = CssClasses.CLASS_GRID_FLOW_DENSE;

    private static final Set<Integer> SUPPORTED_COLUMNS = Set.of(1, 2, 3, 4, 6, 12);
    private static final Set<ViewMode> SUPPORTED_MODES = EnumSet.of(ViewMode.MOBILE, ViewMode.TABLET,
            ViewMode.DESKTOP, ViewMode.LARGE_DESKTOP, ViewMode.ULTRA_WIDE);

    private final Div grid;
    private final List<Component> items = new ArrayList<>();
    private final Map<Component, Div> cells = new IdentityHashMap<>();
    private final Map<Component, ItemToolbar> toolbars = new IdentityHashMap<>();
    private final Map<DashboardSection, Registration> headerDropRegistrations = new IdentityHashMap<>();
    private final Set<String> removedKeys = new LinkedHashSet<>();

    private int baseColumns = 1;
    private final EnumMap<ViewMode, Integer> columnsByMode = new EnumMap<>(ViewMode.class);

    private boolean editable;
    private boolean denseLayout;
    private I18n i18n = new I18n();

    public Dashboard() {
        addClassName(CLASS_ROOT);
        grid = RowBuilder.create().styleNames(CLASS_GRID).build();
        getElement().appendChild(grid.getElement());

        columnsByMode.put(ViewMode.TABLET, 2);
        columnsByMode.put(ViewMode.DESKTOP, 3);
        columnsByMode.put(ViewMode.LARGE_DESKTOP, 4);
    }

    public Dashboard(Component... items) {
        this();
        add(items);
    }

    // ---------------------------------------------------------------------
    // Items
    // ---------------------------------------------------------------------

    /**
     * Appends widgets and/or sections at the top level of the dashboard.
     *
     * @param components {@link DashboardWidget} or {@link DashboardSection} instances
     * @throws IllegalArgumentException for any other component type
     */
    @Override
    public void add(Component... components) {
        Objects.requireNonNull(components, "Components must be not null");
        for (Component component : components) {
            insertItem(null, items.size(), requireItem(component));
        }
    }

    @Override
    public void add(Collection<Component> components) {
        Objects.requireNonNull(components, "Components must be not null");
        add(components.toArray(new Component[0]));
    }

    /** Inserts a widget or section at the given top-level position. */
    @Override
    public void addComponentAtIndex(int index, Component component) {
        insertItem(null, index, requireItem(component));
    }

    /** Appends a new, empty section with the given title and returns it. */
    public DashboardSection addSection(String title) {
        DashboardSection section = new DashboardSection(title);
        add(section);
        return section;
    }

    /** Appends a new, empty section with the given localizable title and returns it. */
    public DashboardSection addSection(Localizable title) {
        DashboardSection section = new DashboardSection(title);
        add(section);
        return section;
    }

    /**
     * Removes the given widgets and/or sections, wherever they are located in this dashboard.
     * Components not belonging to this dashboard are ignored.
     */
    @Override
    public void remove(Component... components) {
        Objects.requireNonNull(components, "Components must be not null");
        for (Component component : components) {
            if (isOwned(component)) {
                removeItem(component, false);
            }
        }
    }

    @Override
    public void remove(Collection<Component> components) {
        Objects.requireNonNull(components, "Components must be not null");
        remove(components.toArray(new Component[0]));
    }

    /** Removes every widget and section. */
    @Override
    public void removeAll() {
        remove(items.toArray(new Component[0]));
    }

    /**
     * Moves an item to the given position within its current container (the dashboard root or
     * its section).
     */
    public void moveItem(Component item, int index) {
        requireOwned(item);
        moveItem(item, containerOf(item), index, false);
    }

    /**
     * Moves an item into the given container at the given position.
     *
     * @param item the widget or section to move
     * @param section the target section, or {@code null} for the dashboard root
     * @param index the target position within the container
     */
    public void moveItem(Component item, DashboardSection section, int index) {
        requireOwned(item);
        if (section != null) {
            requireOwned(section);
        }
        moveItem(item, section, index, false);
    }

    /** Returns the top-level items (widgets and sections) in display order. */
    public List<Component> getItems() {
        return Collections.unmodifiableList(items);
    }

    /** Returns every widget, including those nested in sections, in display order. */
    public List<DashboardWidget> getWidgets() {
        List<DashboardWidget> result = new ArrayList<>();
        for (Component item : items) {
            if (item instanceof DashboardWidget widget) {
                result.add(widget);
            } else if (item instanceof DashboardSection section) {
                result.addAll(section.widgetList());
            }
        }
        return Collections.unmodifiableList(result);
    }

    /** Returns the sections in display order. */
    public List<DashboardSection> getSections() {
        return items.stream()
                .filter(DashboardSection.class::isInstance)
                .map(DashboardSection.class::cast)
                .toList();
    }

    // ---------------------------------------------------------------------
    // Layout persistence
    // ---------------------------------------------------------------------

    /**
     * Returns a snapshot of the current arrangement: item order, section membership, widget spans
     * and the keys of the items the user removed through the edit toolbar.
     *
     * @return the current layout
     * @throws IllegalStateException if an item has no {@link DashboardWidget#setItemKey(String)
     *         item key} or a key is used more than once
     */
    public DashboardLayout getLayout() {
        Set<String> keys = new HashSet<>();
        List<DashboardLayout.Item> result = new ArrayList<>();
        for (Component item : items) {
            if (item instanceof DashboardSection section) {
                List<DashboardLayout.Item> sectionWidgets = new ArrayList<>();
                for (DashboardWidget widget : section.widgetList()) {
                    sectionWidgets.add(snapshotOf(widget, keys));
                }
                result.add(DashboardLayout.Item.section(requireKey(section, keys), sectionWidgets));
            } else {
                result.add(snapshotOf((DashboardWidget) item, keys));
            }
        }
        Set<String> removed = new LinkedHashSet<>(removedKeys);
        removed.removeAll(keys);
        return new DashboardLayout(result, removed);
    }

    /**
     * Rearranges the items already in this dashboard according to the given layout. The dashboard
     * content (the catalog of widgets and sections) is still built in code; the layout only decides
     * where items go, how large widgets are and which items stay removed. No item events are fired.
     *
     * <p>Items are matched by {@link DashboardWidget#setItemKey(String) item key}:
     * <ul>
     * <li>Items listed in the layout are placed in that order and container, and widgets get the
     * stored colspan / rowspan.</li>
     * <li>Keys in the layout that match no item (for example a widget dropped from the catalog), or
     * that match an item of the other kind, are ignored.</li>
     * <li>Items listed in {@link DashboardLayout#removed()} and not placed are removed.</li>
     * <li>Any other item (for example a widget added after the layout was saved) is kept after the
     * placed items of its current container, in its current relative order. A new widget in a
     * removed section is removed with it.</li>
     * </ul>
     *
     * @param layout the layout to apply (not null)
     * @throws IllegalStateException if two items of this dashboard share the same key
     */
    public void setLayout(DashboardLayout layout) {
        Objects.requireNonNull(layout, "Layout must be not null");
        Map<String, Component> byKey = itemsByKey();
        Set<Component> placed = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Component> root = new ArrayList<>();
        Map<DashboardSection, List<DashboardWidget>> sectionWidgets = new IdentityHashMap<>();
        getSections().forEach(section -> sectionWidgets.put(section, new ArrayList<>()));

        // Spans are applied while every cell is still in its current container
        for (DashboardLayout.Item entry : layout.items()) {
            Component component = byKey.get(entry.key());
            if (entry.section() && component instanceof DashboardSection section && placed.add(section)) {
                root.add(section);
                for (DashboardLayout.Item widgetEntry : entry.widgets()) {
                    if (byKey.get(widgetEntry.key()) instanceof DashboardWidget widget && placed.add(widget)) {
                        applySpans(widget, widgetEntry);
                        sectionWidgets.get(section).add(widget);
                    }
                }
            } else if (!entry.section() && component instanceof DashboardWidget widget && placed.add(widget)) {
                applySpans(widget, entry);
                root.add(widget);
            }
        }

        List<Component> discarded = new ArrayList<>();
        for (Component item : items) {
            if (item instanceof DashboardSection section) {
                for (DashboardWidget widget : section.widgetList()) {
                    if (!placed.contains(widget)) {
                        if (isListedAsRemoved(widget, layout)) {
                            discarded.add(widget);
                        } else {
                            sectionWidgets.get(section).add(widget);
                        }
                    }
                }
            }
            if (!placed.contains(item)) {
                if (isListedAsRemoved(item, layout)) {
                    discarded.add(item);
                } else {
                    root.add(item);
                }
            }
        }

        items.clear();
        items.addAll(root);
        sectionWidgets.forEach((section, widgets) -> {
            section.widgetList().clear();
            section.widgetList().addAll(widgets);
            widgets.forEach(widget -> widget.setOwner(this, section));
        });
        root.stream().filter(DashboardWidget.class::isInstance)
                .forEach(widget -> ((DashboardWidget) widget).setOwner(this, null));
        for (Component item : discarded) {
            if (item instanceof DashboardSection section) {
                releaseSection(section);
            } else {
                ((DashboardWidget) item).setOwner(null, null);
            }
            item.getElement().removeFromParent();
        }

        removedKeys.clear();
        removedKeys.addAll(layout.removed());
        refreshAll();
    }

    // ---------------------------------------------------------------------
    // Layout configuration
    // ---------------------------------------------------------------------

    /**
     * Sets a fixed number of dashboard columns at all viewport sizes, clearing any per-breakpoint
     * configuration.
     *
     * @param columns 1, 2, 3, 4, 6 or 12
     */
    public void setColumns(int columns) {
        baseColumns = requireColumns(columns);
        columnsByMode.clear();
        refreshAll();
    }

    /**
     * Sets the number of dashboard columns from the given breakpoint upwards (mobile-first).
     *
     * @param mode one of {@code MOBILE, TABLET, DESKTOP, LARGE_DESKTOP, ULTRA_WIDE}
     * @param columns 1, 2, 3, 4, 6 or 12
     */
    public void setColumns(ViewMode mode, int columns) {
        columnsByMode.put(requireMode(mode), requireColumns(columns));
        refreshAll();
    }

    /** Returns the base column count (applies below the first configured breakpoint). */
    public int getColumns() {
        return baseColumns;
    }

    /** Returns the effective column count at the given breakpoint (inherited mobile-first). */
    public int getColumns(ViewMode mode) {
        requireMode(mode);
        int effective = baseColumns;
        for (Map.Entry<ViewMode, Integer> entry : columnsByMode.entrySet()) {
            if (entry.getKey().ordinal() <= mode.ordinal()) {
                effective = entry.getValue();
            }
        }
        return effective;
    }

    /** Returns the largest column count across all breakpoints (upper bound for widget colspan edits). */
    public int getMaximumColumnCount() {
        return columnsByMode.values().stream().mapToInt(Integer::intValue).reduce(baseColumns, Math::max);
    }

    /** Sets the minimum height of a grid row (e.g. {@code "12rem"}); {@code null} resets to auto. */
    public void setMinimumRowHeight(String height) {
        setStyleVariable("--dashboard-row-min-height", height);
    }

    public String getMinimumRowHeight() {
        return getStyle().get("--dashboard-row-min-height");
    }

    /** Sets the gap between items (e.g. {@code "1.5rem"}); {@code null} resets to the default. */
    public void setGap(String gap) {
        setStyleVariable("--dashboard-gap", gap);
    }

    public String getGap() {
        return getStyle().get("--dashboard-gap");
    }

    /** Sets the inner padding of the dashboard; {@code null} resets to the default. */
    public void setPadding(String padding) {
        setStyleVariable("--dashboard-padding", padding);
    }

    public String getPadding() {
        return getStyle().get("--dashboard-padding");
    }

    /** Enables CSS grid dense packing so smaller items back-fill gaps left by larger ones. */
    public void setDenseLayout(boolean denseLayout) {
        this.denseLayout = denseLayout;
        grid.setClassName(CLASS_DENSE, denseLayout);
        for (DashboardSection section : getSections()) {
            section.getGrid().setClassName(CLASS_DENSE, denseLayout);
        }
    }

    public boolean isDenseLayout() {
        return denseLayout;
    }

    /** Enables or disables edit mode (toolbars + drag and drop). */
    public void setEditable(boolean editable) {
        if (this.editable != editable) {
            this.editable = editable;
            setClassName(CLASS_EDITABLE, editable);
            refreshAll();
        }
    }

    public boolean isEditable() {
        return editable;
    }

    /** Sets the labels used by the edit toolbar (tooltips and ARIA labels). */
    public void setI18n(I18n i18n) {
        this.i18n = Objects.requireNonNull(i18n, "I18n must be not null");
        if (editable) {
            refreshAll();
        }
    }

    public I18n getI18n() {
        return i18n;
    }

    // ---------------------------------------------------------------------
    // Listeners
    // ---------------------------------------------------------------------

    public Registration addItemMovedListener(ComponentEventListener<ItemMovedEvent> listener) {
        return addListener(ItemMovedEvent.class, listener);
    }

    public Registration addItemResizedListener(ComponentEventListener<ItemResizedEvent> listener) {
        return addListener(ItemResizedEvent.class, listener);
    }

    public Registration addItemRemovedListener(ComponentEventListener<ItemRemovedEvent> listener) {
        return addListener(ItemRemovedEvent.class, listener);
    }

    /**
     * Returns a new {@link DashboardBuilder} to fluently create a {@link Dashboard}.
     *
     * @return a new {@link DashboardBuilder}
     */
    public static DashboardBuilder builder() {
        return DashboardBuilder.create();
    }

    // ---------------------------------------------------------------------
    // Internal model operations (also used by DashboardSection / DashboardWidget)
    // ---------------------------------------------------------------------

    void insertItem(DashboardSection target, int index, Component item) {
        if (item instanceof DashboardSection && target != null) {
            throw new IllegalArgumentException("Sections cannot be nested");
        }
        detachFromCurrentOwner(item);

        int position = clamp(index, sizeOf(target));
        listInsert(target, position, item);
        if (item instanceof DashboardWidget widget) {
            widget.setOwner(this, target);
        } else if (item instanceof DashboardSection section) {
            section.setOwner(this);
            adoptSection(section);
        }
        gridOf(target).addComponentAtIndex(position, createCell(item));
        keysOf(item).forEach(removedKeys::remove);
        updateToolbars();
    }

    void removeItem(Component item, boolean fromClient) {
        DashboardSection container = containerOf(item);
        if (indexOf(container, item) < 0) {
            return;
        }
        if (fromClient) {
            removedKeys.addAll(keysOf(item));
        }
        listRemove(container, item);
        disposeCell(item);
        item.getElement().removeFromParent();

        if (item instanceof DashboardWidget widget) {
            widget.setOwner(null, null);
        } else if (item instanceof DashboardSection section) {
            releaseSection(section);
        }
        updateToolbars();
        if (fromClient) {
            fireEvent(new ItemRemovedEvent(this, item, container));
        }
    }

    void refreshItem(DashboardWidget widget) {
        Div previous = cells.get(widget);
        if (previous == null) {
            return;
        }
        Div container = gridOf(containerOf(widget));
        int index = container.getElement().indexOfChild(previous.getElement());
        Div fresh = createCell(widget);
        container.getElement().setChild(index, fresh.getElement());
        updateToolbars();
    }

    static void detachFromCurrentOwner(Component item) {
        if (item instanceof DashboardWidget widget) {
            Optional<Dashboard> dashboard = widget.getDashboard();
            if (dashboard.isPresent()) {
                dashboard.get().removeItem(widget, false);
            } else {
                widget.getSection().ifPresent(section -> section.widgetList().remove(widget));
                widget.setOwner(null, null);
            }
        } else if (item instanceof DashboardSection section) {
            section.getDashboard().ifPresent(dashboard -> dashboard.removeItem(section, false));
        }
    }

    static Component requireItem(Component component) {
        if (component instanceof DashboardWidget || component instanceof DashboardSection) {
            return component;
        }
        throw new IllegalArgumentException("Only DashboardWidget and DashboardSection can be added to a Dashboard, got "
                + (component == null ? "null" : component.getClass().getName()));
    }

    static DashboardWidget requireWidget(Component component) {
        if (component instanceof DashboardWidget widget) {
            return widget;
        }
        throw new IllegalArgumentException("Only DashboardWidget can be added to a DashboardSection, got "
                + (component == null ? "null" : component.getClass().getName()));
    }

    /** Returns the grid cell wrapping the given item (package-private for testing). */
    Optional<Div> getCell(Component item) {
        return Optional.ofNullable(cells.get(item));
    }

    // ---------------------------------------------------------------------
    // Rendering
    // ---------------------------------------------------------------------

    private Div createCell(Component item) {
        ColumnBuilder column = ColumnBuilder.create().styleName(CLASS_CELL);
        if (item instanceof DashboardWidget widget) {
            column.span(gridSpan(widget.getColspan(), baseColumns));
            columnsByMode.forEach((mode, cols) -> column.at(mode, toColSpan(gridSpan(widget.getColspan(), cols))));
        } else {
            column.span(ColSpan.COL_12).styleName(CLASS_SECTION_CELL);
        }

        if (editable) {
            ItemToolbar toolbar = new ItemToolbar(item);
            toolbars.put(item, toolbar);
            column.add(toolbar.root);
        } else {
            toolbars.remove(item);
        }
        column.add(item);

        Div cell = column.build();
        if (item instanceof DashboardWidget widget && widget.getRowspan() > 1) {
            cell.getStyle().set("--dashboard-cell-row-span", Integer.toString(widget.getRowspan()));
        }
        if (editable && item instanceof DashboardWidget) {
            DragSource.configure(cell, true);
            DropTarget.configure(cell, true)
                    .addDropListener(e -> onDrop(e.getDragSourceComponent().orElse(null), item));
        }
        cells.put(item, cell);
        return cell;
    }

    private void refreshAll() {
        cells.clear();
        toolbars.clear();
        grid.getElement().removeAllChildren();
        for (Component item : items) {
            if (item instanceof DashboardSection section) {
                renderSection(section);
            }
            grid.add(createCell(item));
        }
        updateToolbars();
    }

    private void adoptSection(DashboardSection section) {
        DropTarget<Div> dropTarget = DropTarget.configure(section.getHeader(), editable);
        headerDropRegistrations.put(section,
                dropTarget.addDropListener(e -> onDrop(e.getDragSourceComponent().orElse(null), section)));
        for (DashboardWidget widget : section.widgetList()) {
            widget.setOwner(this, section);
        }
        renderSection(section);
    }

    private void renderSection(DashboardSection section) {
        DragSource.configure(section.getHeader(), editable);
        DropTarget.configure(section.getHeader(), editable);
        section.getGrid().setClassName(CLASS_DENSE, denseLayout);
        section.getGrid().getElement().removeAllChildren();
        for (DashboardWidget widget : section.widgetList()) {
            section.getGrid().add(createCell(widget));
        }
    }

    private void releaseSection(DashboardSection section) {
        Registration registration = headerDropRegistrations.remove(section);
        if (registration != null) {
            registration.remove();
        }
        DragSource.configure(section.getHeader(), false);
        DropTarget.configure(section.getHeader(), false);
        for (DashboardWidget widget : section.widgetList()) {
            disposeCell(widget);
            widget.getElement().removeFromParent();
            widget.setOwner(null, section);
        }
        section.getGrid().getElement().removeAllChildren();
        section.setOwner(null);
    }

    private void disposeCell(Component item) {
        toolbars.remove(item);
        Div cell = cells.remove(item);
        if (cell != null) {
            cell.getElement().removeFromParent();
        }
    }

    private void updateToolbars() {
        toolbars.values().forEach(ItemToolbar::update);
    }

    // ---------------------------------------------------------------------
    // User edits
    // ---------------------------------------------------------------------

    private void moveItem(Component item, DashboardSection target, int index, boolean fromClient) {
        if (item instanceof DashboardSection && target != null) {
            throw new IllegalArgumentException("Sections cannot be nested");
        }
        DashboardSection source = containerOf(item);
        int previousIndex = indexOf(source, item);

        listRemove(source, item);
        int position = clamp(index, sizeOf(target));
        listInsert(target, position, item);
        if (item instanceof DashboardWidget widget) {
            widget.setOwner(this, target);
        }

        Div cell = cells.get(item);
        cell.getElement().removeFromParent();
        gridOf(target).addComponentAtIndex(position, cell);
        updateToolbars();

        if (fromClient && (source != target || previousIndex != position)) {
            fireEvent(new ItemMovedEvent(this, item, target, position, source, previousIndex));
        }
    }

    private void moveBy(Component item, int delta) {
        DashboardSection container = containerOf(item);
        int target = indexOf(container, item) + delta;
        if (target >= 0 && target < sizeOf(container)) {
            moveItem(item, container, target, true);
        }
    }

    private void resize(DashboardWidget widget, int colspanDelta, int rowspanDelta) {
        int maxColumns = getMaximumColumnCount();
        // FULL (or any oversized) widgets are measured against the real column count first.
        int current = Math.min(maxColumns, widget.getColspan());
        int colspan = Math.max(1, Math.min(maxColumns, current + colspanDelta));
        int rowspan = Math.max(1, widget.getRowspan() + rowspanDelta);
        if (colspan == widget.getColspan() && rowspan == widget.getRowspan()) {
            return;
        }
        widget.setColspan(colspan);
        widget.setRowspan(rowspan);
        fireEvent(new ItemResizedEvent(this, widget, colspan, rowspan));
    }

    private void onDrop(Component dragHandle, Component target) {
        Component dragged = resolveDragged(dragHandle);
        if (dragged == null || dragged == target) {
            return;
        }
        if (target instanceof DashboardSection section) {
            if (dragged instanceof DashboardWidget) {
                int index = containerOf(dragged) == section ? sizeOf(section) - 1 : sizeOf(section);
                moveItem(dragged, section, index, true);
            } else {
                moveItem(dragged, null, indexOf(null, section), true);
            }
        } else {
            DashboardSection container = containerOf(target);
            if (dragged instanceof DashboardSection && container != null) {
                return;
            }
            moveItem(dragged, container, indexOf(container, target), true);
        }
    }

    private Component resolveDragged(Component dragHandle) {
        if (dragHandle == null) {
            return null;
        }
        for (Map.Entry<Component, Div> entry : cells.entrySet()) {
            if (entry.getValue() == dragHandle && entry.getKey() instanceof DashboardWidget) {
                return entry.getKey();
            }
        }
        for (Component item : items) {
            if (item instanceof DashboardSection section && section.getHeader() == dragHandle) {
                return section;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------------
    // Container helpers (null container = dashboard root)
    // ---------------------------------------------------------------------

    private DashboardSection containerOf(Component item) {
        return item instanceof DashboardWidget widget ? widget.getSection().orElse(null) : null;
    }

    private Div gridOf(DashboardSection container) {
        return container == null ? grid : container.getGrid();
    }

    private int sizeOf(DashboardSection container) {
        return container == null ? items.size() : container.widgetList().size();
    }

    private int indexOf(DashboardSection container, Component item) {
        List<? extends Component> list = container == null ? items : container.widgetList();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) == item) {
                return i;
            }
        }
        return -1;
    }

    private void listInsert(DashboardSection container, int index, Component item) {
        if (container == null) {
            items.add(index, item);
        } else {
            container.widgetList().add(index, (DashboardWidget) item);
        }
    }

    private void listRemove(DashboardSection container, Component item) {
        int index = indexOf(container, item);
        if (index >= 0) {
            (container == null ? items : container.widgetList()).remove(index);
        }
    }

    private boolean isOwned(Component component) {
        if (component instanceof DashboardWidget widget) {
            return widget.getDashboard().orElse(null) == this;
        }
        if (component instanceof DashboardSection section) {
            return section.getDashboard().orElse(null) == this;
        }
        return false;
    }

    private void requireOwned(Component component) {
        if (!isOwned(component)) {
            throw new IllegalArgumentException("Component does not belong to this dashboard");
        }
    }

    // ---------------------------------------------------------------------
    // Utilities
    // ---------------------------------------------------------------------

    static int gridSpan(int colspan, int columns) {
        return Math.min(colspan, columns) * (GRID_TRACKS / columns);
    }

    private static ColSpan toColSpan(int span) {
        return ColSpan.values()[span - 1];
    }

    private static String titleOf(Component item) {
        if (item instanceof DashboardWidget widget) {
            return widget.getHeaderTitle();
        }
        return item instanceof DashboardSection section ? section.getHeaderTitle() : null;
    }

    private static Optional<String> keyOf(Component item) {
        if (item instanceof DashboardWidget widget) {
            return widget.getItemKey();
        }
        return item instanceof DashboardSection section ? section.getItemKey() : Optional.empty();
    }

    /** Keys of the item and, for a section, of its widgets. */
    private static List<String> keysOf(Component item) {
        List<String> keys = new ArrayList<>();
        keyOf(item).ifPresent(keys::add);
        if (item instanceof DashboardSection section) {
            section.widgetList().forEach(widget -> widget.getItemKey().ifPresent(keys::add));
        }
        return keys;
    }

    private Map<String, Component> itemsByKey() {
        Map<String, Component> byKey = new HashMap<>();
        for (Component item : items) {
            List<Component> group = new ArrayList<>();
            group.add(item);
            if (item instanceof DashboardSection section) {
                group.addAll(section.widgetList());
            }
            for (Component component : group) {
                keyOf(component).ifPresent(key -> {
                    if (byKey.putIfAbsent(key, component) != null) {
                        throw new IllegalStateException("Duplicate dashboard item key: " + key);
                    }
                });
            }
        }
        return byKey;
    }

    private static String requireKey(Component item, Set<String> usedKeys) {
        String key = keyOf(item).orElseThrow(() -> new IllegalStateException("Dashboard item '"
                + titleOf(item) + "' has no item key: call setItemKey(...) before getLayout()"));
        if (!usedKeys.add(key)) {
            throw new IllegalStateException("Duplicate dashboard item key: " + key);
        }
        return key;
    }

    private static DashboardLayout.Item snapshotOf(DashboardWidget widget, Set<String> usedKeys) {
        return DashboardLayout.Item.widget(requireKey(widget, usedKeys), widget.getColspan(), widget.getRowspan());
    }

    private static void applySpans(DashboardWidget widget, DashboardLayout.Item entry) {
        widget.setColspan(entry.colspan());
        widget.setRowspan(entry.rowspan());
    }

    private static boolean isListedAsRemoved(Component item, DashboardLayout layout) {
        return keyOf(item).map(layout.removed()::contains).orElse(false);
    }

    private static int clamp(int index, int size) {
        return Math.max(0, Math.min(index, size));
    }

    private static int requireColumns(int columns) {
        if (!SUPPORTED_COLUMNS.contains(columns)) {
            throw new IllegalArgumentException(
                    "Dashboard columns must divide " + GRID_TRACKS + " (1, 2, 3, 4, 6 or 12), got " + columns);
        }
        return columns;
    }

    private static ViewMode requireMode(ViewMode mode) {
        Objects.requireNonNull(mode, "ViewMode must be not null");
        if (!SUPPORTED_MODES.contains(mode)) {
            throw new IllegalArgumentException("Unsupported ViewMode for dashboard columns: " + mode
                    + " (use MOBILE, TABLET, DESKTOP, LARGE_DESKTOP or ULTRA_WIDE)");
        }
        return mode;
    }

    private void setStyleVariable(String name, String value) {
        if (value == null || value.isBlank()) {
            getStyle().remove(name);
        } else {
            getStyle().set(name, value);
        }
    }

    // ---------------------------------------------------------------------
    // Edit toolbar
    // ---------------------------------------------------------------------

    private final class ItemToolbar implements Serializable {

        private final Component item;
        private final Div root;
        private final Button moveBackward;
        private final Button moveForward;
        private final Button decreaseWidth;
        private final Button increaseWidth;
        private final Button decreaseHeight;
        private final Button increaseHeight;

        ItemToolbar(Component item) {
            this.item = item;
            moveBackward = button(LucideIcon.ARROW_LEFT, i18n.getMoveBackward(), () -> moveBy(item, -1));
            moveForward = button(LucideIcon.ARROW_RIGHT, i18n.getMoveForward(), () -> moveBy(item, 1));
            Button remove = button(LucideIcon.X, i18n.getRemove(), () -> removeItem(item, true));

            ResponsiveDiv.FlexBuilder bar = ResponsiveDiv.flex()
                    .row().wrap().alignCenter().justifyEnd().gapXS()
                    .add(moveBackward, moveForward);
            if (item instanceof DashboardWidget widget) {
                decreaseWidth = button(LucideIcon.CHEVRONS_LEFT, i18n.getDecreaseWidth(), () -> resize(widget, -1, 0));
                increaseWidth = button(LucideIcon.CHEVRONS_RIGHT, i18n.getIncreaseWidth(), () -> resize(widget, 1, 0));
                decreaseHeight = button(LucideIcon.CHEVRONS_UP, i18n.getDecreaseHeight(), () -> resize(widget, 0, -1));
                increaseHeight = button(LucideIcon.CHEVRONS_DOWN, i18n.getIncreaseHeight(), () -> resize(widget, 0, 1));
                bar.add(decreaseWidth, increaseWidth, decreaseHeight, increaseHeight);
            } else {
                decreaseWidth = null;
                increaseWidth = null;
                decreaseHeight = null;
                increaseHeight = null;
            }
            root = bar.add(remove).styleName(CLASS_TOOLBAR).build();
            root.getElement().setAttribute("role", "toolbar");
        }

        void update() {
            DashboardWidget.setAccessibleName(root.getElement(), titleOf(item));
            DashboardSection container = containerOf(item);
            int index = indexOf(container, item);
            moveBackward.setEnabled(index > 0);
            moveForward.setEnabled(index >= 0 && index < sizeOf(container) - 1);
            if (item instanceof DashboardWidget widget) {
                decreaseWidth.setEnabled(widget.getColspan() > 1);
                increaseWidth.setEnabled(widget.getColspan() < getMaximumColumnCount());
                decreaseHeight.setEnabled(widget.getRowspan() > 1);
            }
        }

        private Button button(LucideIcon icon, String label, SerializableRunnable action) {
            Button button = new Button(icon.create());
            button.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ICON,
                    ButtonVariant.LUMO_SMALL);
            button.setAriaLabel(label);
            button.setTooltipText(label);
            button.addClickListener(e -> action.run());
            return button;
        }
    }

    // ---------------------------------------------------------------------
    // I18n
    // ---------------------------------------------------------------------

    /** Labels used by the edit toolbar (tooltips and ARIA labels). */
    public static class I18n implements Serializable {

        private String moveBackward = LocalizationProvider.localize("Move backward", "dashboard.move_backward");
        private String moveForward = LocalizationProvider.localize("Move forward", "dashboard.move_forward");
        private String decreaseWidth = LocalizationProvider.localize("Decrease width", "dashboard.decrease_width");
        private String increaseWidth = LocalizationProvider.localize("Increase width", "dashboard.increase_width");
        private String decreaseHeight = LocalizationProvider.localize("Decrease height", "dashboard.decrease_height");
        private String increaseHeight = LocalizationProvider.localize("Increase height", "dashboard.increase_height");
        private String remove = LocalizationProvider.localize("Remove", "dashboard.remove");

        public String getMoveBackward() { return moveBackward; }
        public I18n setMoveBackward(String moveBackward) { this.moveBackward = moveBackward; return this; }

        public String getMoveForward() { return moveForward; }
        public I18n setMoveForward(String moveForward) { this.moveForward = moveForward; return this; }

        public String getDecreaseWidth() { return decreaseWidth; }
        public I18n setDecreaseWidth(String decreaseWidth) { this.decreaseWidth = decreaseWidth; return this; }

        public String getIncreaseWidth() { return increaseWidth; }
        public I18n setIncreaseWidth(String increaseWidth) { this.increaseWidth = increaseWidth; return this; }

        public String getDecreaseHeight() { return decreaseHeight; }
        public I18n setDecreaseHeight(String decreaseHeight) { this.decreaseHeight = decreaseHeight; return this; }

        public String getIncreaseHeight() { return increaseHeight; }
        public I18n setIncreaseHeight(String increaseHeight) { this.increaseHeight = increaseHeight; return this; }

        public String getRemove() { return remove; }
        public I18n setRemove(String remove) { this.remove = remove; return this; }
    }

    // ---------------------------------------------------------------------
    // Events
    // ---------------------------------------------------------------------

    /** Fired when the user moves a widget or section (toolbar or drag and drop). */
    public static class ItemMovedEvent extends ComponentEvent<Dashboard> {

        private final Component item;
        private final DashboardSection section;
        private final int index;
        private final DashboardSection previousSection;
        private final int previousIndex;

        public ItemMovedEvent(Dashboard source, Component item, DashboardSection section, int index,
                DashboardSection previousSection, int previousIndex) {
            super(source, true);
            this.item = item;
            this.section = section;
            this.index = index;
            this.previousSection = previousSection;
            this.previousIndex = previousIndex;
        }

        /** The moved {@link DashboardWidget} or {@link DashboardSection}. */
        public Component getItem() { return item; }

        /** The section the item now belongs to; empty when it is at the dashboard root. */
        public Optional<DashboardSection> getSection() { return Optional.ofNullable(section); }

        /** The new position within {@link #getSection()} (or the root). */
        public int getIndex() { return index; }

        public Optional<DashboardSection> getPreviousSection() { return Optional.ofNullable(previousSection); }

        public int getPreviousIndex() { return previousIndex; }
    }

    /** Fired when the user changes a widget's colspan or rowspan from the edit toolbar. */
    public static class ItemResizedEvent extends ComponentEvent<Dashboard> {

        private final DashboardWidget item;
        private final int colspan;
        private final int rowspan;

        public ItemResizedEvent(Dashboard source, DashboardWidget item, int colspan, int rowspan) {
            super(source, true);
            this.item = item;
            this.colspan = colspan;
            this.rowspan = rowspan;
        }

        public DashboardWidget getItem() { return item; }

        public int getColspan() { return colspan; }

        public int getRowspan() { return rowspan; }
    }

    /** Fired when the user removes a widget or section from the edit toolbar. */
    public static class ItemRemovedEvent extends ComponentEvent<Dashboard> {

        private final Component item;
        private final DashboardSection section;

        public ItemRemovedEvent(Dashboard source, Component item, DashboardSection section) {
            super(source, true);
            this.item = item;
            this.section = section;
        }

        /** The removed {@link DashboardWidget} or {@link DashboardSection}. */
        public Component getItem() { return item; }

        /** The section the widget was removed from; empty for top-level items. */
        public Optional<DashboardSection> getSection() { return Optional.ofNullable(section); }
    }
}
