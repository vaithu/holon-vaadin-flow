package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.builders.RowBuilder;
import com.iyensoft.vaadin.flow.components.builders.DashboardSectionBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;

/**
 * A titled, full-width group of {@link DashboardWidget}s inside a {@link Dashboard}.
 *
 * <p>The section always spans the full dashboard width and lays out its widgets on its own
 * {@link RowBuilder 12-column row}, using the same responsive column configuration as the owning
 * dashboard so widgets line up with the top-level ones.
 *
 * <pre>{@code
 * DashboardSection kpis = dashboard.addSection("Key figures");
 * kpis.add(revenueWidget, marginWidget, churnWidget);
 *
 * // or fluently
 * DashboardSection team = DashboardSection.builder().title("Team").itemKey("team")
 *     .add(onCallWidget, deploysWidget).build();
 * }</pre>
 *
 * <p>Only {@link DashboardWidget}s may be added; sections cannot be nested.
 *
 * @see Dashboard
 */
@StyleSheet("context://dashboard.css")
public class DashboardSection extends Div {

    static final String CLASS_ROOT = CssClasses.CLASS_DASHBOARD_SECTION;

    private final Div header;
    private final H2 title = new H2();
    private final Div headerContent = new Div();
    private final Div grid;

    private final List<DashboardWidget> widgets = new ArrayList<>();

    private String itemKey;
    private Dashboard dashboard;

    public DashboardSection() {
        addClassName(CLASS_ROOT);
        getElement().setAttribute("role", "region");

        title.addClassName(CLASS_ROOT + CssClasses.CLASS_TITLE);
        headerContent.addClassName(CLASS_ROOT + CssClasses.CLASS_HEADER_CONTENT);

        header = ResponsiveDiv.flex()
                .row().noWrap().alignCenter().justifyBetween().gapS()
                .add(title, headerContent)
                .styleName(CLASS_ROOT + CssClasses.CLASS_MODIFIER_HEADER)
                .build();

        grid = RowBuilder.create().styleNames(Dashboard.CLASS_GRID).build();

        getElement().appendChild(header.getElement(), grid.getElement());
    }

    public DashboardSection(String title) {
        this();
        setHeaderTitle(title);
    }

    public DashboardSection(Localizable title) {
        this();
        setHeaderTitle(title);
    }

    // ---------------------------------------------------------------------
    // Header
    // ---------------------------------------------------------------------

    public void setHeaderTitle(String title) {
        this.title.setText(title != null ? title : "");
        DashboardWidget.setAccessibleName(getElement(), title);
    }

    public void setHeaderTitle(Localizable title) {
        setHeaderTitle(DashboardWidget.resolve(title));
    }

    public String getHeaderTitle() {
        return title.getText();
    }

    /** Replaces the header content (e.g. actions shown next to the title). */
    public void setHeaderContent(Component... components) {
        headerContent.removeAll();
        DashboardWidget.appendNonNull(headerContent, components);
    }

    // ---------------------------------------------------------------------
    // Widgets
    // ---------------------------------------------------------------------

    /**
     * Appends widgets to this section.
     *
     * @param components the widgets to add (only {@link DashboardWidget} instances are accepted)
     * @throws IllegalArgumentException if a component is not a {@link DashboardWidget}
     */
    @Override
    public void add(Component... components) {
        Objects.requireNonNull(components, "Components must be not null");
        for (Component component : components) {
            addWidgetAtIndex(widgets.size(), Dashboard.requireWidget(component));
        }
    }

    @Override
    public void add(Collection<Component> components) {
        Objects.requireNonNull(components, "Components must be not null");
        add(components.toArray(new Component[0]));
    }

    @Override
    public void addComponentAtIndex(int index, Component component) {
        addWidgetAtIndex(index, Dashboard.requireWidget(component));
    }

    /**
     * Inserts a widget at the given position within this section.
     *
     * @param index the position (0..widget count)
     * @param widget the widget to insert (not null)
     */
    public void addWidgetAtIndex(int index, DashboardWidget widget) {
        Objects.requireNonNull(widget, "Widget must be not null");
        if (dashboard != null) {
            dashboard.insertItem(this, index, widget);
        } else {
            Dashboard.detachFromCurrentOwner(widget);
            widgets.add(Math.max(0, Math.min(index, widgets.size())), widget);
            widget.setOwner(null, this);
        }
    }

    @Override
    public void remove(Component... components) {
        Objects.requireNonNull(components, "Components must be not null");
        for (Component component : components) {
            if (component instanceof DashboardWidget widget && widgets.contains(widget)) {
                if (dashboard != null) {
                    dashboard.removeItem(widget, false);
                } else {
                    widgets.remove(widget);
                    widget.setOwner(null, null);
                }
            }
        }
    }

    @Override
    public void remove(Collection<Component> components) {
        Objects.requireNonNull(components, "Components must be not null");
        remove(components.toArray(new Component[0]));
    }

    /** Removes all widgets from this section. */
    @Override
    public void removeAll() {
        remove(widgets.toArray(new Component[0]));
    }

    /** Returns an unmodifiable view of the widgets of this section, in display order. */
    public List<DashboardWidget> getWidgets() {
        return Collections.unmodifiableList(widgets);
    }

    // ---------------------------------------------------------------------
    // Layout persistence
    // ---------------------------------------------------------------------

    /**
     * Sets the stable key identifying this section in a {@link DashboardLayout}. It must be unique
     * within the dashboard, widget keys included.
     *
     * @param itemKey the item key, {@code null} or blank to clear it
     * @see DashboardWidget#setItemKey(String)
     */
    public void setItemKey(String itemKey) {
        this.itemKey = DashboardWidget.normalizeKey(itemKey);
    }

    /** Returns the item key used by {@link DashboardLayout}, if set. */
    public Optional<String> getItemKey() {
        return Optional.ofNullable(itemKey);
    }

    // ---------------------------------------------------------------------
    // Accessors
    // ---------------------------------------------------------------------

    /** Returns the dashboard this section currently belongs to, if any. */
    public Optional<Dashboard> getDashboard() {
        return Optional.ofNullable(dashboard);
    }

    /** Returns the header container ({@link ResponsiveDiv} flex row); also the drag handle in edit mode. */
    public Div getHeader() {
        return header;
    }

    /** Returns the header content container. */
    public Div getHeaderContent() {
        return headerContent;
    }

    /** Returns the section grid ({@link RowBuilder} row) hosting the widget cells. */
    public Div getGrid() {
        return grid;
    }

    /**
     * Returns a new {@link DashboardSectionBuilder} to fluently create a {@link DashboardSection}.
     *
     * @return a new {@link DashboardSectionBuilder}
     */
    public static DashboardSectionBuilder builder() {
        return DashboardSectionBuilder.create();
    }

    // ---------------------------------------------------------------------
    // Package-private hooks (managed by Dashboard)
    // ---------------------------------------------------------------------

    List<DashboardWidget> widgetList() {
        return widgets;
    }

    void setOwner(Dashboard dashboard) {
        this.dashboard = dashboard;
    }
}
