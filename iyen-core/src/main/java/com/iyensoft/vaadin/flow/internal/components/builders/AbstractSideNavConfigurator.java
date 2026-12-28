package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;

import com.holonplatform.core.i18n.Localizable;
import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;
import com.iyensoft.vaadin.flow.components.builders.SideNavConfigurator;
import com.iyensoft.vaadin.flow.components.builders.SideNavItemBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.function.SerializableRunnable;
import com.vaadin.flow.shared.Registration;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.shared.HasTooltip;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.holonplatform.vaadin.flow.components.Input;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.RouteParameters;

import java.util.List;
import java.util.Optional;

public abstract class AbstractSideNavConfigurator<C extends SideNavConfigurator<C>>
        extends AbstractComponentConfigurator<SideNav, C>
        implements SideNavConfigurator<C> {
    protected final SideNav sideNav;
    protected boolean searchEnabled     = false;
    protected String  searchPlaceholder = LocalizationProvider.localize("Search...", "app_side_nav.search_placeholder");
    protected boolean collapseEnabled   = false;
    protected Component footerComponent;
    private SerializableRunnable populator;
    private static final String FILTER_EXPANDED = AbstractSideNavConfigurator.class.getName() + ".filterExpanded";

    public AbstractSideNavConfigurator(SideNav sideNav) {
        super(sideNav);
        StyleSheetSupport.require(sideNav, "menu.css");
        this.sideNav = sideNav;
    }

    @Override
    protected Optional<HasSize> hasSize() {
        return Optional.empty();
    }

    @Override
    protected Optional<HasStyle> hasStyle() {
        return Optional.empty();
    }

    @Override
    protected Optional<HasEnabled> hasEnabled() {
        return Optional.empty();
    }

    @Override
    protected Optional<HasTooltip> hasTooltip() {
        return Optional.empty();
    }

    @Override
    public C withItem(SideNavItem... items) {
        sideNav.addItem(items);
        return getConfigurator();
    }

    @Override
    public C withItemAsFirst(SideNavItem item) {
        sideNav.addItemAsFirst(item);
        return getConfigurator();
    }

    @Override
    public C withItemAtIndex(int index, SideNavItem item) {
        sideNav.addItemAtIndex(index, item);
        return getConfigurator();
    }

    @Override
    public C collapsible(boolean collapsible) {
        sideNav.setCollapsible(collapsible);
        return getConfigurator();
    }

    @Override
    public C expanded(boolean expanded) {
        sideNav.setExpanded(expanded);
        return getConfigurator();
    }

    @Override
    public C label(String label) {
        sideNav.setLabel(label);
        // Vaadin makes SideNav collapsible automatically when a label is set.
        // Default to expanded so items are visible without an extra .expanded(true) call.
        sideNav.setExpanded(true);
        return getConfigurator();
    }

    @Override
    public C label(Localizable label) {
        return label(resolve(label));
    }

    @Override
    public List<SideNavItem> getItems() {
        return sideNav.getItems();
    }

    @Override
    public C withSearch() {
        this.searchEnabled = true;
        return getConfigurator();
    }

    @Override
    public C withSearch(String placeholder) {
        this.searchEnabled = true;
        this.searchPlaceholder = (placeholder != null && !placeholder.isBlank())
                ? placeholder : LocalizationProvider.localize("Search...", "app_side_nav.search_placeholder");
        return getConfigurator();
    }

    @Override
    public C withSearch(Localizable placeholder) {
        return withSearch(resolve(placeholder));
    }

    @Override
    public C withCollapse() {
        this.collapseEnabled = true;
        return getConfigurator();
    }

    @Override
    public C withFooter(Component footer) {
        this.footerComponent = footer;
        return getConfigurator();
    }

    @Override
    public C populateOnDrawerOpen(SerializableRunnable populator) {
        this.populator = java.util.Objects.requireNonNull(populator, "populator");
        return getConfigurator();
    }

    private void populate() {
        if (populator != null) {
            SerializableRunnable run = populator;
            populator = null;
            run.run();
        }
    }

    // AppLayout switches the drawer to an overlay below 800px, where it starts closed. isDrawerOpened() cannot be
    // used here: its server-side default is true until the client reports otherwise.
    private static boolean isOverlayDrawer(Component host) {
        var details = host.getUI().map(ui -> ui.getInternals().getExtendedClientDetails()).orElse(null);
        return details != null && details.getWindowInnerWidth() < 800;
    }

    private void populateWhenDrawerOpens(Component host) {
        AppLayout layout = null;
        for (Optional<Component> p = host.getParent(); p.isPresent(); p = p.get().getParent()) {
            if (p.get() instanceof AppLayout) {
                layout = (AppLayout) p.get();
                break;
            }
        }
        if (layout == null || !isOverlayDrawer(host)) {
            populate();
            return;
        }
        AppLayout drawerOwner = layout;
        Registration[] registration = new Registration[1];
        registration[0] = drawerOwner.getElement().addPropertyChangeListener("drawerOpened", e -> {
            if (drawerOwner.isDrawerOpened()) {
                registration[0].remove();
                populate();
            }
        });
    }

    @Override
    public void filter(String filter) {
        String f = (filter == null) ? "" : filter.toLowerCase();
        for (SideNavItem item : getItems()) {
            boolean visible = item.getLabel() != null && item.getLabel().toLowerCase().contains(f);
            item.setVisible(visible);
        }
    }

    public void filterRecursive(String filter) {
        String f = (filter == null) ? "" : filter.toLowerCase();
        for (SideNavItem item : getItems()) {
            filterItemRecursive(item, f);
        }
    }

    protected boolean filterItemRecursive(SideNavItem item, String filter) {
        if (filter.isEmpty()) {
            LazySideNavItems.restoreAfterFilter(item);
        } else {
            LazySideNavItems.ensureLoadedIfMatches(item, filter);
        }
        boolean labelMatches = item.getLabel() != null && item.getLabel().toLowerCase().contains(filter);
        boolean childMatches = false;
        for (SideNavItem child : item.getItems()) {
            childMatches |= filterItemRecursive(child, filter);
        }
        boolean visible = filter.isEmpty() || labelMatches || childMatches;
        item.setVisible(visible);
        if (childMatches && !filter.isEmpty() && !item.isExpanded()) {
            item.setExpanded(true);
            ComponentUtil.setData(item, FILTER_EXPANDED, Boolean.TRUE);
        }
        return visible;
    }

    public Div buildWrapper() {
        var host = Components.div().styleName(CssClasses.CLASS_SIDENAV_HOST).build();
        host.addAttachListener(e -> e.getUI().getPage().addStyleSheet("context://menu.css"));
        if (searchEnabled) {
            Input<String> searchField = Components.input.string()
                    .placeholder(searchPlaceholder)
                    .styleName(CssClasses.CLASS_SIDENAV_SEARCH)
                    .clearButtonVisible(true)
                    .prefixComponent(LucideIcon.SEARCH.create())
                    .valueChangeMode(ValueChangeMode.LAZY)
                    .withValueChangeListener(e -> filterRecursive(e.getValue()))
                    .build();
            searchField.getComponent().getElement().setAttribute("aria-label", searchPlaceholder);
            host.add(searchField.getComponent());
        }
        host.add(sideNav);
        if (populator != null) {
            host.addAttachListener(e -> populateWhenDrawerOpens(host));
        }
        if (footerComponent != null) {
            var footer = Components.div().styleName(CssClasses.CLASS_SIDENAV_FOOTER).build();
            footer.add(footerComponent);
            host.add(footer);
        }
        if (collapseEnabled) {
            // Icon stays CHEVRON_LEFT at all times; menu.css rotates it 180° when
            // sidenav-host--collapsed is present, giving the visual expand/collapse cue.
            // The JS additionally toggles `sidenav-collapsed` on the nearest
            // vaadin-app-layout host so its --shell-nav-width token is overridden,
            // shrinking the actual drawer and letting the main content fill the space.
            Button toggle = Components.button()
                    .styleName(CssClasses.CLASS_SIDENAV_COLLAPSE_TOGGLE)
                    .icon(LucideIcon.CHEVRON_LEFT)
                    .withClickListener(e -> {
                        if (host.hasClassName(CssClasses.CLASS_SIDENAV_HOST_COLLAPSED)) {
                            // Expand
                            host.removeClassName(CssClasses.CLASS_SIDENAV_HOST_COLLAPSED);
                            e.getSource().setAriaLabel(LocalizationProvider.localize(
                                    "Collapse navigation", "app_side_nav.collapse_aria"));
                            e.getSource().getElement().setAttribute("aria-expanded", "true");
                            e.getSource().getUI().ifPresent(ui -> ui.getPage().executeJs(
                                    "var al=$0.closest('vaadin-app-layout');" +
                                    "if(al)al.classList.remove('sidenav-collapsed');",
                                    e.getSource().getElement()));
                        } else {
                            // Collapse
                            host.addClassName(CssClasses.CLASS_SIDENAV_HOST_COLLAPSED);
                            e.getSource().setAriaLabel(LocalizationProvider.localize(
                                    "Expand navigation", "app_side_nav.expand_aria"));
                            e.getSource().getElement().setAttribute("aria-expanded", "false");
                            e.getSource().getUI().ifPresent(ui -> ui.getPage().executeJs(
                                    "var al=$0.closest('vaadin-app-layout');" +
                                    "if(al)al.classList.add('sidenav-collapsed');",
                                    e.getSource().getElement()));
                        }
                    })
                    .build();
            toggle.setAriaLabel(LocalizationProvider.localize(
                    "Collapse navigation", "app_side_nav.collapse_aria"));
            toggle.getElement().setAttribute("aria-expanded", "true");
            host.add(toggle);
        }
        return host;
    }

    @Override
    public SideNavItemBuilder<C> withNavItem(String label) {
        return new DefaultSideNavItemBuilder<>(getConfigurator(), new SideNavItem(label));
    }

    @Override
    public SideNavItemBuilder<C> withNavItem(String label, Class<? extends Component> view) {
        return new DefaultSideNavItemBuilder<>(getConfigurator(), new SideNavItem(label, view));
    }

    @Override
    public SideNavItemBuilder<C> withNavItem(String label, Class<? extends Component> view, Component prefixComponent) {
        return new DefaultSideNavItemBuilder<>(getConfigurator(), new SideNavItem(label, view, prefixComponent));
    }

    @Override
    public SideNavItemBuilder<C> withNavItem(String label, Class<? extends Component> view, RouteParameters params) {
        return new DefaultSideNavItemBuilder<>(getConfigurator(), new SideNavItem(label, view, params));
    }

    @Override
    public SideNavItemBuilder<C> withNavItem(String label, Class<? extends Component> view, RouteParameters params, Component prefixComponent) {
        return new DefaultSideNavItemBuilder<>(getConfigurator(), new SideNavItem(label, view, params, prefixComponent));
    }

    @Override
    public SideNavItemBuilder<C> withNavItem(String label, String path) {
        return new DefaultSideNavItemBuilder<>(getConfigurator(), new SideNavItem(label, path));
    }

    @Override
    public SideNavItemBuilder<C> withNavItem(String label, String path, Component prefixComponent) {
        return new DefaultSideNavItemBuilder<>(getConfigurator(), new SideNavItem(label, path, prefixComponent));
    }

    // ── Localizable withNavItem overloads ─────────────────────────────────────

    @Override
    public SideNavItemBuilder<C> withNavItem(Localizable label) {
        return withNavItem(resolve(label));
    }

    @Override
    public SideNavItemBuilder<C> withNavItem(Localizable label, Class<? extends Component> view) {
        return withNavItem(resolve(label), view);
    }

    @Override
    public SideNavItemBuilder<C> withNavItem(Localizable label, Class<? extends Component> view, Component prefixComponent) {
        return withNavItem(resolve(label), view, prefixComponent);
    }

    @Override
    public SideNavItemBuilder<C> withNavItem(Localizable label, Class<? extends Component> view, RouteParameters params) {
        return withNavItem(resolve(label), view, params);
    }

    @Override
    public SideNavItemBuilder<C> withNavItem(Localizable label, Class<? extends Component> view, RouteParameters params, Component prefixComponent) {
        return withNavItem(resolve(label), view, params, prefixComponent);
    }

    @Override
    public SideNavItemBuilder<C> withNavItem(Localizable label, String path) {
        return withNavItem(resolve(label), path);
    }

    @Override
    public SideNavItemBuilder<C> withNavItem(Localizable label, String path, Component prefixComponent) {
        return withNavItem(resolve(label), path, prefixComponent);
    }

    protected static String resolve(Localizable l) {
        return LocalizationProvider.localize(l)
                .orElseGet(() -> l.getMessage() != null ? l.getMessage() : "");
    }
}
