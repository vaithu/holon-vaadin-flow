package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.components.builders.DashboardWidgetBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.dom.Element;

/**
 * A card-like tile placed inside a {@link Dashboard} (directly or through a {@link DashboardSection}).
 *
 * <p>A widget is made of an optional header (title + header content, laid out with a
 * {@link ResponsiveDiv#flex() ResponsiveDiv flex row}) and a body content area. Any Vaadin
 * {@link Component} (charts, grids, hero strips, cards...) can be used as content. Its footprint
 * in the dashboard grid is normally chosen with a {@link WidgetSize} preset through
 * {@link #setSize(WidgetSize)}; {@link #setColspan(int)} and {@link #setRowspan(int)} remain
 * available for custom footprints. The owning {@link Dashboard} translates the column span into
 * responsive {@code col-span-*} classes per breakpoint, clamping it to the column count available
 * at each viewport size.
 *
 * <pre>{@code
 * DashboardWidget sales = DashboardWidget.builder()
 *     .title("Sales")
 *     .headerContent(refreshButton)
 *     .content(salesChart)
 *     .size(WidgetSize.LARGE)
 *     .build();
 * }</pre>
 *
 * <p>All styling lives in {@code context://dashboard.css}.
 *
 * @see Dashboard
 * @see DashboardSection
 */
@StyleSheet("context://dashboard.css")
public class DashboardWidget extends Div {

    static final String CLASS_ROOT = CssClasses.CLASS_DASHBOARD_WIDGET;

    private final Div header;
    private final H3 title = new H3();
    private final Div headerContent = new Div();
    private final Div content = new Div();

    private int colspan = 1;
    private int rowspan = 1;
    private String itemKey;

    private Dashboard dashboard;
    private DashboardSection section;

    /** Creates an empty widget without title. */
    public DashboardWidget() {
        addClassName(CLASS_ROOT);
        getElement().setAttribute("role", "region");

        title.addClassName(CLASS_ROOT + CssClasses.CLASS_TITLE);
        headerContent.addClassName(CLASS_ROOT + CssClasses.CLASS_HEADER_CONTENT);
        content.addClassName(CLASS_ROOT + CssClasses.CLASS_CONTENT);

        header = ResponsiveDiv.flex()
                .row().noWrap().alignCenter().justifyBetween().gapS()
                .add(title, headerContent)
                .styleName(CLASS_ROOT + CssClasses.CLASS_MODIFIER_HEADER)
                .build();

        // Internal structure is appended at element level: add(...) is reserved for body content.
        getElement().appendChild(header.getElement(), content.getElement());
        updateHeaderVisibility();
    }

    public DashboardWidget(String title) {
        this();
        setHeaderTitle(title);
    }

    public DashboardWidget(Localizable title) {
        this();
        setHeaderTitle(title);
    }

    public DashboardWidget(String title, Component... content) {
        this(title);
        setContent(content);
    }

    // ---------------------------------------------------------------------
    // Header
    // ---------------------------------------------------------------------

    /** Sets the widget title. A {@code null} or empty title hides the title element. */
    public void setHeaderTitle(String title) {
        this.title.setText(title != null ? title : "");
        setAccessibleName(getElement(), title);
        updateHeaderVisibility();
    }

    /** Sets the widget title from a {@link Localizable} (resolved at call time). */
    public void setHeaderTitle(Localizable title) {
        setHeaderTitle(resolve(title));
    }

    /** Returns the widget title text (never {@code null}). */
    public String getHeaderTitle() {
        return title.getText();
    }

    /** Replaces the header content (e.g. action buttons, badges) with the given components. */
    public void setHeaderContent(Component... components) {
        headerContent.removeAll();
        addHeaderContent(components);
    }

    /** Appends the given components to the header content. */
    public void addHeaderContent(Component... components) {
        appendNonNull(headerContent, components);
        updateHeaderVisibility();
    }

    // ---------------------------------------------------------------------
    // Body
    // ---------------------------------------------------------------------

    /** Replaces the body content with the given components. */
    public void setContent(Component... components) {
        content.removeAll();
        appendNonNull(content, components);
    }

    /** Appends the given components to the body content. */
    @Override
    public void add(Component... components) {
        appendNonNull(content, components);
    }

    @Override
    public void add(Collection<Component> components) {
        Objects.requireNonNull(components, "Components must be not null");
        add(components.toArray(new Component[0]));
    }

    @Override
    public void remove(Component... components) {
        content.remove(components);
    }

    @Override
    public void remove(Collection<Component> components) {
        Objects.requireNonNull(components, "Components must be not null");
        content.remove(components);
    }

    @Override
    public void removeAll() {
        content.removeAll();
    }

    // ---------------------------------------------------------------------
    // Grid footprint
    // ---------------------------------------------------------------------

    /**
     * Sets the widget footprint from a {@link WidgetSize} preset (preferred over raw spans).
     *
     * @param size the preset (not null)
     */
    public void setSize(WidgetSize size) {
        Objects.requireNonNull(size, "Size must be not null");
        if (colspan != size.getColspan() || rowspan != size.getRowspan()) {
            this.colspan = size.getColspan();
            this.rowspan = size.getRowspan();
            notifyLayoutChanged();
        }
    }

    /**
     * Returns the preset matching the current spans, empty when a custom colspan / rowspan is used.
     *
     * @return the current {@link WidgetSize}, if any
     */
    public Optional<WidgetSize> getSize() {
        return WidgetSize.of(colspan, rowspan);
    }

    /**
     * Sets how many dashboard columns this widget spans (minimum 1). The value is clamped per
     * breakpoint to the number of columns the dashboard exposes at that viewport size.
     *
     * @param colspan the column span (must be &gt;= 1)
     */
    public void setColspan(int colspan) {
        if (colspan < 1) {
            throw new IllegalArgumentException("Colspan must be >= 1, got " + colspan);
        }
        if (this.colspan != colspan) {
            this.colspan = colspan;
            notifyLayoutChanged();
        }
    }

    public int getColspan() {
        return colspan;
    }

    /**
     * Sets how many grid rows this widget spans (minimum 1). The row height is driven by
     * {@link Dashboard#setMinimumRowHeight(String)}.
     *
     * @param rowspan the row span (must be &gt;= 1)
     */
    public void setRowspan(int rowspan) {
        if (rowspan < 1) {
            throw new IllegalArgumentException("Rowspan must be >= 1, got " + rowspan);
        }
        if (this.rowspan != rowspan) {
            this.rowspan = rowspan;
            notifyLayoutChanged();
        }
    }

    public int getRowspan() {
        return rowspan;
    }

    // ---------------------------------------------------------------------
    // Layout persistence
    // ---------------------------------------------------------------------

    /**
     * Sets the stable key identifying this widget in a {@link DashboardLayout}. Use a technical,
     * non-localized value (e.g. {@code "sales.revenue"}) that stays the same across releases and
     * locales; it must be unique within the dashboard.
     *
     * @param itemKey the item key, {@code null} or blank to clear it
     */
    public void setItemKey(String itemKey) {
        this.itemKey = normalizeKey(itemKey);
    }

    /** Returns the item key used by {@link DashboardLayout}, if set. */
    public Optional<String> getItemKey() {
        return Optional.ofNullable(itemKey);
    }

    // ---------------------------------------------------------------------
    // Accessors
    // ---------------------------------------------------------------------

    /** Returns the dashboard this widget currently belongs to, if any. */
    public Optional<Dashboard> getDashboard() {
        return Optional.ofNullable(dashboard);
    }

    /** Returns the section this widget currently belongs to, if any. */
    public Optional<DashboardSection> getSection() {
        return Optional.ofNullable(section);
    }

    /** Returns the header container ({@link ResponsiveDiv} flex row). */
    public Div getHeader() {
        return header;
    }

    /** Returns the header content container. */
    public Div getHeaderContent() {
        return headerContent;
    }

    /** Returns the body content container. */
    public Div getContent() {
        return content;
    }

    /**
     * Returns a new {@link DashboardWidgetBuilder} to fluently create a {@link DashboardWidget}.
     *
     * @return a new {@link DashboardWidgetBuilder}
     */
    public static DashboardWidgetBuilder builder() {
        return DashboardWidgetBuilder.create();
    }

    // ---------------------------------------------------------------------
    // Package-private ownership hooks (managed by Dashboard)
    // ---------------------------------------------------------------------

    void setOwner(Dashboard dashboard, DashboardSection section) {
        this.dashboard = dashboard;
        this.section = section;
    }

    private void notifyLayoutChanged() {
        if (dashboard != null) {
            dashboard.refreshItem(this);
        }
    }

    private void updateHeaderVisibility() {
        boolean hasTitle = !title.getText().isEmpty();
        title.setVisible(hasTitle);
        header.setVisible(hasTitle || headerContent.getComponentCount() > 0);
    }

    static void appendNonNull(Div target, Component... components) {
        if (components != null) {
            for (Component component : components) {
                if (component != null) {
                    target.add(component);
                }
            }
        }
    }

    static String resolve(Localizable label) {
        if (label == null) {
            return "";
        }
        return LocalizationProvider.localize(label)
                .orElseGet(() -> label.getMessage() != null ? label.getMessage() : "");
    }

    static String normalizeKey(String key) {
        return key == null || key.isBlank() ? null : key.strip();
    }

    static void setAccessibleName(Element element, String name) {
        if (name == null || name.isBlank()) {
            element.removeAttribute("aria-label");
        } else {
            element.setAttribute("aria-label", name);
        }
    }
}
