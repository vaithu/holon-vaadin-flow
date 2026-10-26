package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasSizeConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasStyleConfigurator;
import com.iyensoft.vaadin.flow.components.ShellColor;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultSideNavConfigurator;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.router.RouteParameters;

import java.util.List;

public interface SideNavConfigurator<C extends SideNavConfigurator<C>>
        extends ComponentConfigurator<C>,
        HasStyleConfigurator<C>,
        HasSizeConfigurator<C> {

    /* ---------- SideNav operations ---------- */

    C withItem(SideNavItem... items);

    C withItemAsFirst(SideNavItem item);

    C withItemAtIndex(int index, SideNavItem item);

    C collapsible(boolean collapsible);

    C expanded(boolean expanded);

    C label(String label);

    /**
     * Sets the navigation group label from a {@link Localizable} descriptor.
     *
     * @param label localizable group label (not null)
     * @return this configurator
     */
    C label(Localizable label);

    /**
     * Applies a predefined {@link ShellColor} theme to the navigation host,
     * recoloring the active item background/text/border, active icon, badges,
     * and collapse-toggle hover state. Applied to the {@code sidenav-host}
     * wrapper Div produced by {@code SideNavBuilder.buildWrapper()}.
     *
     * @param color the color theme to apply (not null)
     */
    C colorTheme(ShellColor color);

    List<SideNavItem> getItems();

    void filter(String filter);

    /* ---------- Item builders ---------- */

    SideNavItemBuilder<C> withNavItem(String label);

    SideNavItemBuilder<C> withNavItem(String label, Class<? extends Component> view);

    SideNavItemBuilder<C> withNavItem(
            String label,
            Class<? extends Component> view,
            Component prefixComponent
    );

    SideNavItemBuilder<C> withNavItem(
            String label,
            Class<? extends Component> view,
            RouteParameters routeParameters
    );

    SideNavItemBuilder<C> withNavItem(
            String label,
            Class<? extends Component> view,
            RouteParameters routeParameters,
            Component prefixComponent
    );

    SideNavItemBuilder<C> withNavItem(String label, String path);

    SideNavItemBuilder<C> withNavItem(
            String label,
            String path,
            Component prefixComponent
    );

    // ── Localizable withNavItem overloads ─────────────────────────────────────

    /** Creates a nav item with a localizable label. */
    SideNavItemBuilder<C> withNavItem(Localizable label);

    /** Creates a nav item with a localizable label navigating to the given view. */
    SideNavItemBuilder<C> withNavItem(Localizable label, Class<? extends Component> view);

    /** Creates a nav item with a localizable label, view, and prefix component. */
    SideNavItemBuilder<C> withNavItem(
            Localizable label,
            Class<? extends Component> view,
            Component prefixComponent
    );

    /** Creates a nav item with a localizable label, view, and route parameters. */
    SideNavItemBuilder<C> withNavItem(
            Localizable label,
            Class<? extends Component> view,
            RouteParameters routeParameters
    );

    /** Creates a nav item with a localizable label, view, route parameters, and prefix component. */
    SideNavItemBuilder<C> withNavItem(
            Localizable label,
            Class<? extends Component> view,
            RouteParameters routeParameters,
            Component prefixComponent
    );

    /** Creates a nav item with a localizable label and explicit path string. */
    SideNavItemBuilder<C> withNavItem(Localizable label, String path);

    /** Creates a nav item with a localizable label, path, and prefix component. */
    SideNavItemBuilder<C> withNavItem(
            Localizable label,
            String path,
            Component prefixComponent
    );

    /**
     * Adds a search {@link com.vaadin.flow.component.textfield.TextField} above the navigation
     * with the default placeholder "Search…".
     * The field filters items recursively (parent is shown when a child matches).
     * Use {@code SideNavBuilder.buildWrapper()} to obtain the composite component.
     */
    C withSearch();

    /**
     * Adds a search field with a custom placeholder text.
     * Use {@code SideNavBuilder.buildWrapper()} to obtain the composite component.
     *
     * @param placeholder placeholder shown inside the empty field
     */
    C withSearch(String placeholder);

    /**
     * Adds a search field with a localizable placeholder.
     *
     * @param placeholder localizable placeholder (not null)
     * @return this configurator
     */
    C withSearch(Localizable placeholder);

    /**
     * Adds a collapse/expand toggle button at the bottom of the navigation host.
     * When collapsed, only prefix icons are visible; labels, group headers, and
     * the search field are hidden via CSS.
     * Use {@code SideNavBuilder.buildWrapper()} to obtain the composite component.
     */
    C withCollapse();

    /**
     * Adds a footer area below the navigation items (above the collapse toggle, if any) —
     * e.g. a promo/upsell card or pinned "Settings" / "Sign out" items.
     * Wrapped in a {@code .sidenav-footer} Div; use {@code SideNavBuilder.buildWrapper()} to
     * obtain the composite component.
     *
     * @param footer the footer content (not null)
     */
    C withFooter(Component footer);

    /**
     * Defers sending the children of every top-level navigation group to the browser until that
     * group is first expanded.
     *
     * <p>A large drawer is normally the single biggest item in a Vaadin application's UIDL: every
     * {@link SideNavItem} costs an element tag, a label text node, a resolved route path, an
     * {@code expanded-changed} listener registration and — when it has a prefix icon — a second
     * server-side component. A 130-item drawer therefore accounts for the majority of the payload
     * of <em>every</em> full page load, even though only one group is visible at a time. The
     * resulting round trip routinely exceeds the 300&nbsp;ms default
     * {@code LoadingIndicatorConfiguration} first delay, which is what makes the progress bar flash
     * at the top of the page on simple views.
     *
     * <p>With this option enabled each collapsed group is sent with a single hidden placeholder
     * child instead (so the web component still renders its expand toggle) and the real children
     * are attached on the round trip that expands the group. Groups are materialised automatically
     * when:
     * <ul>
     *   <li>the group is expanded by the user;</li>
     *   <li>the group contains the currently active route — so deep links and in-app navigation
     *       still highlight and expand the correct group;</li>
     *   <li>a non-empty search filter is applied, which has to see the whole tree.</li>
     * </ul>
     *
     * <p>Only applies to items added <em>after</em> this call, so invoke it before the first
     * {@code withNavItem(...).add()}.
     */
    C withLazyItems();

    // ── configure factory ─────────────────────────────────────────────────────────────

    /**
     * Configure an existing {@link SideNav} instance using the fluent configurator API.
     *
     * @param sideNav the SideNav instance to configure (not null)
     * @return a {@link BaseSideNavConfigurator}
     */
    static BaseSideNavConfigurator configure(SideNav sideNav) {
        return new DefaultSideNavConfigurator(sideNav);
    }

    /**
     * Base (non-building) configurator for an existing {@link SideNav}.
     */
    interface BaseSideNavConfigurator extends SideNavConfigurator<BaseSideNavConfigurator> {
    }
}
