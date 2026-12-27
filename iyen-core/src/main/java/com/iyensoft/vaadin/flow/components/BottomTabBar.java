package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.holonplatform.vaadin.flow.components.support.ViewMode;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.utils.responsive.ViewModeContext;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.SvgIcon;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.router.HighlightCondition;
import com.vaadin.flow.router.HighlightConditions;
import com.vaadin.flow.router.RouterLink;

/**
 * Bottom tab bar for the main destinations of an application on phones: iOS tab bar or Material 3 navigation bar
 * depending on {@code <html data-platform>} (see {@code native-look.css}).
 * <p>
 * Add it to the {@code AppLayout} navbar next to the regular app bar. It is hidden on desktop. On phones it replaces
 * the app bar in that navbar, so the application's main destinations stay one tap away. Each tab is a
 * {@link RouterLink}, so navigation, the current-tab highlight and accessibility come from Vaadin.
 * <pre>{@code
 * addToNavbar(true, appBar, Components.bottomTabBar()
 *         .tab(LucideIcon.HOUSE, "Home", IndexView.class)
 *         .tab(LucideIcon.USERS, "Customers", CustomersListView.class)
 *         .tab(LucideIcon.BOX, "Orders", OrdersView.class));
 * }</pre>
 * <p>
 * <b>The tabs exist only on phones and tablets.</b> The bar remembers the tab declarations and creates their
 * components only while the {@link ViewModeContext view mode} is a phone or a tablet, and drops them when the window
 * becomes a desktop. A desktop user never sees the bar, so it must not cost server memory per user (about 10 KB per UI
 * for five tabs). The bar carries the {@code bottom-tab-bar} class, which also hides the app bar on phones, only
 * while its tabs exist.
 *
 * @since 10.0.0
 */
@StyleSheet("context://bottom-tab-bar.css")
public class BottomTabBar extends Nav {

    private static final long serialVersionUID = 1L;

    private static final String BAR_CLASS = CssClasses.CLASS_BOTTOM_TAB_BAR;

    /** A declared tab: what is needed to create its link when the bar is shown. */
    private record Tab(LucideIcon icon, String label, Class<? extends Component> route,
            HighlightCondition<RouterLink> highlight) implements Serializable {
    }

    private final List<Tab> tabs = new ArrayList<>();

    private boolean shown;

    /**
     * Creates an empty tab bar.
     */
    public BottomTabBar() {
        getElement().setAttribute("aria-label",
                LocalizationProvider.localize("Main navigation", "app_side_nav.aria_label"));
        ViewModeContext.bind(this, this::render);
    }

    /**
     * Adds a tab for a view. The tab is highlighted while the current location starts with the view's route.
     * @param icon  the tab icon (not null)
     * @param label the tab label (not null)
     * @param route the view the tab navigates to (not null)
     * @return this
     */
    public BottomTabBar tab(LucideIcon icon, String label, Class<? extends Component> route) {
        return addTab(icon, label, route, HighlightConditions.locationPrefix());
    }

    /**
     * Adds a tab for a view that is highlighted only on its exact location, e.g. a home view.
     * @param icon  the tab icon (not null)
     * @param label the tab label (not null)
     * @param route the view the tab navigates to (not null)
     * @return this
     */
    public BottomTabBar exactTab(LucideIcon icon, String label, Class<? extends Component> route) {
        return addTab(icon, label, route, HighlightConditions.sameLocation());
    }

    /**
     * Adds a tab for a view that stays highlighted on related locations, e.g. the detail screens of a list.
     * @param icon            the tab icon (not null)
     * @param label           the tab label (not null)
     * @param route           the view the tab navigates to (not null)
     * @param highlightPrefix the tab is highlighted while the current location starts with this prefix
     * @return this
     */
    public BottomTabBar tab(LucideIcon icon, String label, Class<? extends Component> route, String highlightPrefix) {
        return addTab(icon, label, route,
                HighlightConditions.locationPrefix(Objects.requireNonNull(highlightPrefix)));
    }

    private BottomTabBar addTab(LucideIcon icon, String label, Class<? extends Component> route,
            HighlightCondition<RouterLink> highlight) {
        Objects.requireNonNull(icon, "icon must not be null");
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(route, "route must not be null");
        Tab tab = new Tab(icon, label, route, highlight);
        tabs.add(tab);
        if (shown) {
            add(link(tab));
        }
        return this;
    }

    /** The tabs are wanted on a phone, and on a tablet, where the touch navbar is moved to the bottom too. */
    private static boolean wanted(ViewMode mode) {
        return mode.isMobile() || mode == ViewMode.TABLET;
    }

    private void render(ViewMode mode) {
        boolean wanted = wanted(mode);
        if (wanted == shown) {
            return;
        }
        shown = wanted;
        if (wanted) {
            addClassName(BAR_CLASS);
            tabs.forEach(tab -> add(link(tab)));
        } else {
            removeClassName(BAR_CLASS);
            removeAll();
        }
    }

    private static RouterLink link(Tab tab) {
        SvgIcon glyph = tab.icon().create();
        glyph.addClassName(CssClasses.CLASS_BOTTOM_TAB_BAR_ICON);
        Span text = new Span(tab.label());
        text.addClassName(CssClasses.CLASS_BOTTOM_TAB_BAR_LABEL);
        RouterLink link = new RouterLink(tab.route());
        link.addClassName(CssClasses.CLASS_BOTTOM_TAB_BAR_TAB);
        link.add(glyph, text);
        link.setHighlightCondition(tab.highlight());
        return link;
    }

}
