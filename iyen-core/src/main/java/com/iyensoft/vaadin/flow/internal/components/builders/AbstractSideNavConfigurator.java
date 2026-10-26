package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;

import com.holonplatform.core.i18n.Localizable;
import com.iyensoft.vaadin.flow.components.Components;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;
import com.iyensoft.vaadin.flow.components.ShellColor;
import com.iyensoft.vaadin.flow.components.builders.SideNavConfigurator;
import com.iyensoft.vaadin.flow.components.builders.SideNavItemBuilder;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.shared.HasTooltip;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.holonplatform.vaadin.flow.components.Input;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.dom.DomListenerRegistration;
import com.vaadin.flow.router.Location;
import com.vaadin.flow.router.RouteParameters;
import com.vaadin.flow.shared.Registration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public abstract class AbstractSideNavConfigurator<C extends SideNavConfigurator<C>>
        extends AbstractComponentConfigurator<SideNav, C>
        implements SideNavConfigurator<C> {

    /**
     * CSS class of the stand-in child used to keep a lazy group's expand toggle rendered while its
     * real children have not been sent to the browser yet. Hidden by {@code menu.css}.
     */
    private static final String LAZY_PLACEHOLDER_CLASS = "sidenav-lazy-placeholder";

    protected final SideNav sideNav;
    protected boolean searchEnabled     = false;
    protected String  searchPlaceholder = "Search...";
    protected boolean collapseEnabled   = false;
    protected ShellColor colorTheme;
    protected Component footerComponent;

    /** Whether {@link #withLazyItems()} was called; affects items added afterwards only. */
    protected boolean lazyItems = false;

    /** Top-level groups whose children have not been attached yet, in insertion order. */
    private final Map<SideNavItem, DeferredChildren> deferred = new LinkedHashMap<>();

    /** Guards against registering the UI-level navigation hooks more than once. */
    private boolean lazyHooksInstalled = false;

    private record DeferredChildren(List<SideNavItem> children, SideNavItem placeholder,
                                    DomListenerRegistration registration) {}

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
        if (lazyItems) {
            for (SideNavItem item : items) {
                deferChildren(item);
            }
        }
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
    public C colorTheme(ShellColor color) {
        this.colorTheme = java.util.Objects.requireNonNull(color, "color");
        return getConfigurator();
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
        this.searchPlaceholder = (placeholder != null && !placeholder.isBlank()) ? placeholder : "Search...";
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
    public C withLazyItems() {
        this.lazyItems = true;
        installLazyHooks();
        return getConfigurator();
    }

    // ── lazy item materialisation ─────────────────────────────────────────────

    /**
     * Detaches {@code group}'s children and replaces them with a single hidden placeholder, so the
     * group costs one element instead of N in the UIDL until it is first expanded.
     *
     * <p>Items that carry no children (plain links) are left untouched.
     */
    private void deferChildren(SideNavItem group) {
        List<SideNavItem> children = new ArrayList<>(group.getItems());
        if (children.isEmpty() || deferred.containsKey(group)) {
            return;
        }
        group.remove(children.toArray(SideNavItem[]::new));

        SideNavItem placeholder = new SideNavItem("");
        placeholder.getElement().getClassList().add(LAZY_PLACEHOLDER_CLASS);
        group.addItem(placeholder);

        // A plain DOM listener, NOT addPropertyChangeListener: the latter also turns on
        // property synchronisation, and vaadin-side-nav-item re-evaluates `expanded` on every
        // route change. That produced an `expanded-changed` event plus an `expanded=false`
        // mSync from *every* group on *every* navigation — a whole extra round trip that
        // yielded zero UIDL changes.
        //
        // setFilter keeps the event on the client unless the group actually opened, so the only
        // expand that ever reaches the server is the one that has work to do.
        DomListenerRegistration registration = group.getElement()
                .addEventListener("expanded-changed", event -> materialize(group))
                .setFilter("element.expanded");
        deferred.put(group, new DeferredChildren(children, placeholder, registration));
    }

    /** Swaps a deferred group's placeholder for its real children. No-op if already materialised. */
    private void materialize(SideNavItem group) {
        DeferredChildren pending = deferred.remove(group);
        if (pending == null) {
            return;
        }
        // Nothing left to defer: drop the listener so this group stops talking to the server.
        pending.registration().remove();
        group.remove(pending.placeholder());
        group.addItem(pending.children().toArray(SideNavItem[]::new));
    }

    /**
     * Materialises every deferred group. Needed whenever the full tree must be observable —
     * currently only when a search filter is applied.
     */
    protected void materializeAllItems() {
        for (SideNavItem group : new ArrayList<>(deferred.keySet())) {
            materialize(group);
        }
    }

    /**
     * Materialises (and expands) the group that owns {@code path}, so the active route is still
     * highlighted and revealed even though its siblings are not sent to the browser.
     */
    protected void materializeActiveItem(String path) {
        if (path == null || deferred.isEmpty()) {
            return;
        }
        String normalized = normalizePath(path);
        for (SideNavItem group : new ArrayList<>(deferred.keySet())) {
            DeferredChildren pending = deferred.get(group);
            if (pending != null && containsPath(pending.children(), normalized)) {
                materialize(group);
                group.setExpanded(true);
                return;
            }
        }
    }

    private boolean containsPath(List<SideNavItem> items, String path) {
        for (SideNavItem item : items) {
            String itemPath = item.getPath();
            if (itemPath != null && normalizePath(itemPath).equals(path)) {
                return true;
            }
            if (item.getPathAliases() != null
                    && item.getPathAliases().stream().anyMatch(a -> normalizePath(a).equals(path))) {
                return true;
            }
            if (containsPath(item.getItems(), path)) {
                return true;
            }
        }
        return false;
    }

    private static String normalizePath(String path) {
        String p = (path == null) ? "" : path;
        while (p.startsWith("/")) {
            p = p.substring(1);
        }
        while (p.endsWith("/")) {
            p = p.substring(0, p.length() - 1);
        }
        return p;
    }

    /**
     * Resolves the active route on attach and on every subsequent in-app navigation, so the owning
     * group is materialised at exactly the point it becomes relevant.
     */
    private void installLazyHooks() {
        if (lazyHooksInstalled) {
            return;
        }
        lazyHooksInstalled = true;
        // Re-registered on every attach because the UI-scoped listener dies with the old UI;
        // both registrations are released on detach so repeated attach/detach cycles do not
        // accumulate listeners.
        final Registration[] navigation = new Registration[1];
        final Registration[] detach = new Registration[1];
        sideNav.addAttachListener(event -> {
            UI ui = event.getUI();
            materializeActiveItem(activePath(ui));
            if (navigation[0] != null) {
                navigation[0].remove();
            }
            if (detach[0] != null) {
                detach[0].remove();
            }
            navigation[0] = ui.addAfterNavigationListener(
                    e -> materializeActiveItem(e.getLocation().getPath()));
            detach[0] = sideNav.addDetachListener(e -> {
                if (navigation[0] != null) {
                    navigation[0].remove();
                    navigation[0] = null;
                }
            });
        });
    }

    private static String activePath(UI ui) {
        Location location = ui.getInternals().getActiveViewLocation();
        return (location == null) ? null : location.getPath();
    }

    @Override
    public void filter(String filter) {
        materializeAllItems();
        String f = (filter == null) ? "" : filter.toLowerCase();
        for (SideNavItem item : getItems()) {
            boolean visible = item.getLabel() != null && item.getLabel().toLowerCase().contains(f);
            item.setVisible(visible);
        }
    }

    public void filterRecursive(String filter) {
        String f = (filter == null) ? "" : filter.toLowerCase();
        if (!f.isEmpty()) {
            materializeAllItems();
        }
        for (SideNavItem item : getItems()) {
            filterItemRecursive(item, f);
        }
    }

    protected boolean filterItemRecursive(SideNavItem item, String filter) {
        if (item.getElement().getClassList().contains(LAZY_PLACEHOLDER_CLASS)) {
            return false;
        }
        boolean labelMatches = item.getLabel() != null && item.getLabel().toLowerCase().contains(filter);
        boolean childMatches = false;
        for (SideNavItem child : item.getItems()) {
            childMatches |= filterItemRecursive(child, filter);
        }
        boolean visible = filter.isEmpty() || labelMatches || childMatches;
        item.setVisible(visible);
        if (childMatches) item.setExpanded(true);
        return visible;
    }

    public Div buildWrapper() {
        var host = Components.div().styleName("sidenav-host").build();
        host.addAttachListener(e -> e.getUI().getPage().addStyleSheet("context://menu.css"));
        if (colorTheme != null) {
            host.addClassName(colorTheme.cssClassName());
            // Mirror the theme class onto the ancestor <vaadin-app-layout>, if any.
            //
            // The drawer's own width and background are painted from
            // --sidenav-width / --sidenav-bg, which are read off the app-layout
            // element (::part(drawer) lives in ITS shadow root, so it resolves
            // custom properties against the app-layout host, not against this
            // wrapper). Without this mirror a theme set on the SideNav builder
            // would style the nav but leave the drawer at the default 225px
            // width — clipping or letterboxing a 275-285px surface theme.
            //
            // Same technique already used by the collapse toggle below.
            String themeClass = colorTheme.cssClassName();
            host.addAttachListener(e -> e.getUI().getPage().executeJs(
                    "var al=$0.closest('vaadin-app-layout');" +
                    "if(al)al.classList.add($1);", host.getElement(), themeClass));
        }
        if (searchEnabled) {
            Input<String> searchField = Components.input.string()
                    .placeholder(searchPlaceholder)
                    .styleName("sidenav-search")
                    .clearButtonVisible(true)
                    .prefixComponent(VaadinIcon.SEARCH.create())
                    .valueChangeMode(ValueChangeMode.LAZY)
                    .withValueChangeListener(e -> filterRecursive(e.getValue()))
                    .build();
            host.add(searchField.getComponent());
        }
        host.add(sideNav);
        if (footerComponent != null) {
            var footer = Components.div().styleName("sidenav-footer").build();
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
                    .styleName("sidenav-collapse-toggle")
                    .icon(VaadinIcon.CHEVRON_LEFT)
                    .withClickListener(e -> {
                        boolean collapse = !host.hasClassName("sidenav-host--collapsed");
                        setCollapsed(host, collapse);
                        e.getSource().getUI().ifPresent(ui -> ui.getPage().executeJs(
                                "var al=$0.closest('vaadin-app-layout');" +
                                "if(al)al.classList.toggle('sidenav-collapsed',$1);",
                                e.getSource().getElement(), collapse));
                    })
                    .build();
            host.add(toggle);
        }
        return host;
    }

    /**
     * Applies (or removes) the collapsed icon-rail state on the wrapper produced by
     * {@link #buildWrapper()}.
     *
     * <p>Besides the CSS modifier, top-level item labels are mirrored into tooltips while
     * collapsed: the rail hides label text entirely, so without a tooltip an icon-only item
     * is unidentifiable. Tooltips are cleared on expand so they never duplicate a label that
     * is already visible.
     */
    protected void setCollapsed(Div host, boolean collapsed) {
        if (collapsed) {
            host.addClassName("sidenav-host--collapsed");
        } else {
            host.removeClassName("sidenav-host--collapsed");
        }
        for (SideNavItem item : getItems()) {
            item.setTooltipText(collapsed ? item.getLabel() : null);
        }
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
