package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.utils.CoreUIUtils;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.components.MaterialAppBar;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.LanguageSelector;
import com.iyensoft.vaadin.flow.components.builders.AppShellLayoutConfigurator;
import com.iyensoft.vaadin.flow.utils.responsive.MobileNative;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.contextmenu.ContextMenu;
import com.vaadin.flow.component.contextmenu.SubMenu;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.menubar.MenuBarVariant;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.RouterLink;
import com.holonplatform.vaadin.flow.components.utils.ColorSchemeSupport;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Base {@link AppShellLayoutConfigurator} implementation that holds all state and
 * provides the {@link #applyTo(AppLayout)} logic shared by builder and configurator.
 *
 * @param <C> Concrete configurator type
 */
public abstract class AbstractAppShellLayoutConfigurator<C extends AppShellLayoutConfigurator<C>>
        implements AppShellLayoutConfigurator<C> {

    // brand
    private String brandTitle;
    private String brandVersion;
    private Class<? extends Component> brandView;
    private Component brandLogo;

    // search
    private String searchPlaceholder;
    private Consumer<String> searchListener;

    // notifications
    private boolean showNotifications = false;
    private final List<String> notificationItems = new ArrayList<>();
    private int notificationBadge = 0;

    // languages
    private final List<String> languageItems = new ArrayList<>();
    private final List<LanguageSelector.Language> languages = new ArrayList<>();
    private Consumer<String> languageListener;

    // theme toggle
    private boolean themeToggle = false;

    // user
    private String userName;
    private String userAvatarUrl;
    private final List<String> userMenuItems = new ArrayList<>();

    // drawer
    private Component drawerHeader;
    private Div navWrapper;
    private boolean showDrawerToggle = true;
    private SideNav sideNavRef;

    // desktop menubar flip
    private boolean desktopMenuBarEnabled = false;

    // escape hatches
    private Consumer<MaterialAppBar> startCustomizer;
    private Consumer<MaterialAppBar> endCustomizer;

    protected abstract C getConfigurator();

    // ── Navbar Brand ──────────────────────────────────────────────────────────────

    @Override
    public C navbarBrandLogo(Component logo) {
        this.brandLogo = Objects.requireNonNull(logo, "logo");
        return getConfigurator();
    }

    @Override
    public C navbarBrand(String title) {
        this.brandTitle = Objects.requireNonNull(title);
        return getConfigurator();
    }

    @Override
    public C navbarBrand(String title, String version) {
        this.brandTitle   = Objects.requireNonNull(title);
        this.brandVersion = version;
        return getConfigurator();
    }

    @Override
    public C navbarBrand(String title, Class<? extends Component> homeView) {
        this.brandTitle = Objects.requireNonNull(title);
        this.brandView  = homeView;
        return getConfigurator();
    }

    @Override
    public C navbarBrand(String title, String version, Class<? extends Component> homeView) {
        this.brandTitle   = Objects.requireNonNull(title);
        this.brandVersion = version;
        this.brandView    = homeView;
        return getConfigurator();
    }

    // ── Search ─────────────────────────────────────────────────────────────────────

    @Override
    public C search(String placeholder) {
        this.searchPlaceholder = Objects.requireNonNull(placeholder);
        return getConfigurator();
    }

    @Override
    public C search(String placeholder, Consumer<String> valueListener) {
        this.searchPlaceholder = Objects.requireNonNull(placeholder);
        this.searchListener    = valueListener;
        return getConfigurator();
    }

    // ── Notifications ──────────────────────────────────────────────────────────────

    @Override
    public C notifications(String... items) {
        this.showNotifications = true;
        addAll(notificationItems, items);
        return getConfigurator();
    }

    @Override
    public C notifications(int badgeCount, String... items) {
        this.showNotifications = true;
        this.notificationBadge = Math.max(0, badgeCount);
        addAll(notificationItems, items);
        return getConfigurator();
    }

    // ── Languages ──────────────────────────────────────────────────────────────────

    @Override
    public C languages(String... langs) {
        languages.clear();
        languageListener = null;
        addAll(languageItems, langs);
        return getConfigurator();
    }

    @Override
    public C languageOptions(LanguageSelector.Language... languages) {
        languageItems.clear();
        if (languages != null) {
            for (var language : languages) {
                this.languages.add(Objects.requireNonNull(language, "language must not be null"));
            }
        }
        return getConfigurator();
    }

    @Override
    public C withLanguageListener(Consumer<String> listener) {
        this.languageListener = Objects.requireNonNull(listener, "listener must not be null");
        return getConfigurator();
    }

    // ── Theme toggle ───────────────────────────────────────────────────────────────

    @Override
    public C themeToggle() {
        this.themeToggle = true;
        return getConfigurator();
    }

    // ── User ───────────────────────────────────────────────────────────────────────

    @Override
    public C user(Consumer<AppShellLayoutConfigurator.UserConfig> config) {
        var cfg = new DefaultUserConfig();
        Objects.requireNonNull(config, "config").accept(cfg);
        this.userName      = cfg.userName;
        this.userAvatarUrl = cfg.userAvatarUrl;
        addAll(userMenuItems, cfg.userMenuItems.toArray(String[]::new));
        return getConfigurator();
    }

    // ── Drawer ─────────────────────────────────────────────────────────────────────

    @Override
    public C drawerBrand(Component brand) {
        this.drawerHeader = Objects.requireNonNull(brand);
        return getConfigurator();
    }

    @Override
    public C nav(Div navWrapper) {
        this.navWrapper = Objects.requireNonNull(navWrapper);
        return getConfigurator();
    }

    @Override
    public C nav(Div navWrapper, SideNav sideNav) {
        this.navWrapper  = Objects.requireNonNull(navWrapper, "navWrapper");
        this.sideNavRef  = Objects.requireNonNull(sideNav, "sideNav");
        return getConfigurator();
    }

    @Override
    public C drawerToggle(boolean show) {
        this.showDrawerToggle = show;
        return getConfigurator();
    }

    @Override
    public C desktopMenuBar() {
        this.desktopMenuBarEnabled = true;
        return getConfigurator();
    }

    // ── Escape hatches ─────────────────────────────────────────────────────────────

    @Override
    public C customizeStart(Consumer<MaterialAppBar> customizer) {
        this.startCustomizer = Objects.requireNonNull(customizer);
        return getConfigurator();
    }

    @Override
    public C customizeEnd(Consumer<MaterialAppBar> customizer) {
        this.endCustomizer = Objects.requireNonNull(customizer);
        return getConfigurator();
    }

    // ── Core wiring ────────────────────────────────────────────────────────────────

    protected void applyTo(AppLayout layout) {
        var appBar = new MaterialAppBar();

        // DrawerToggle — always first in the leading slot when a drawer is configured.
        boolean hasDrawer = navWrapper != null || drawerHeader != null;
        if (hasDrawer && showDrawerToggle) {
            var toggle = new DrawerToggle();
            toggle.setAriaLabel(com.holonplatform.vaadin.flow.i18n.LocalizationProvider.localize(
                    "Toggle navigation panel", "shell.drawer_toggle_aria"));
            toggle.addClassName(CssClasses.CLASS_APP_BAR_ACTION_BTN);
            appBar.addToLeading(toggle);
        }

        // Brand (leading slot) — optional logo + name + optional version badge
        if (brandLogo != null || brandTitle != null) {
            var brandWrap = new Div();
            brandWrap.addClassName(CssClasses.CLASS_APP_BAR_BRAND);

            if (brandLogo != null) {
                brandLogo.addClassName(CssClasses.CLASS_APP_BAR_BRAND_LOGO);
                brandWrap.add(brandLogo);
            }

            if (brandTitle != null) {
                Component nameComp;
                if (brandView != null) {
                    // The link carries the brand text itself: .app-bar__brand-name styles
                    // it and relies on overflow/text-overflow, which only take effect on
                    // the element holding the text — an inner Span would defeat the
                    // ellipsis as well as costing an extra element.
                    var link = new RouterLink(brandTitle, brandView);
                    link.addClassName(CssClasses.CLASS_APP_BAR_BRAND_NAME);
                    nameComp = link;
                } else {
                    var nameSpan = new Span(brandTitle);
                    nameSpan.addClassName(CssClasses.CLASS_APP_BAR_BRAND_NAME);
                    nameComp = nameSpan;
                }
                brandWrap.add(nameComp);

                if (brandVersion != null) {
                    var versionSpan = new Span(brandVersion);
                    versionSpan.addClassName(CssClasses.CLASS_APP_BAR_BRAND_VERSION);
                    brandWrap.add(versionSpan);
                }
            }

            appBar.addToLeading(brandWrap);
        }
        if (startCustomizer != null) {
            startCustomizer.accept(appBar);
        }

        // Search (content/headline slot)
        if (searchPlaceholder != null) {
            var search = new TextField();
            search.setPlaceholder(searchPlaceholder);
            search.setAriaLabel(searchPlaceholder.isBlank()
                    ? LocalizationProvider.localize("Search", "utils.search_aria")
                    : searchPlaceholder);
            search.setPrefixComponent(LucideIcon.SEARCH.create());
            search.addClassName(CssClasses.CLASS_APP_BAR_SEARCH);
            if (searchListener != null) {
                search.addValueChangeListener(e -> searchListener.accept(e.getValue()));
            }
            appBar.setHeadline(search);
            appBar.setSearch(true);
        }

        // ── Trailing slot ────────────────────────────────────────────────────────────
        // 1. Desktop layout-toggle (leftmost in trailing slot)
        if (desktopMenuBarEnabled && sideNavRef != null) {
            var navMenuBar = buildNavMenuBar(sideNavRef);
            navMenuBar.addClassName(CssClasses.CLASS_APP_BAR_NAV_MENUBAR);
            navMenuBar.addClassName(CssClasses.CLASS_APP_BAR_HIDDEN);

            var inMenuBarMode = new boolean[]{false};
            var layoutToggleBtn = new Button(LucideIcon.GRID.create());
            layoutToggleBtn.addThemeVariants(ButtonVariant.TERTIARY);
            layoutToggleBtn.addClassName(CssClasses.CLASS_APP_BAR_ACTION_BTN);
            layoutToggleBtn.addClassName(CssClasses.CLASS_APP_BAR_LAYOUT_TOGGLE);
            String topNavigationLabel = LocalizationProvider.localize(
                    "Switch to top navigation bar", "shell.switch_to_top_navigation_aria");
            layoutToggleBtn.setAriaLabel(topNavigationLabel);
            layoutToggleBtn.getElement().setAttribute("title", topNavigationLabel);

            layoutToggleBtn.addClickListener(e -> {
                inMenuBarMode[0] = !inMenuBarMode[0];
                if (inMenuBarMode[0]) {
                    navMenuBar.removeClassName(CssClasses.CLASS_APP_BAR_HIDDEN);
                    if (navWrapper != null) navWrapper.addClassName(CssClasses.CLASS_APP_BAR_HIDDEN);
                    layout.setDrawerOpened(false);
                    layoutToggleBtn.setIcon(LucideIcon.MENU.create());
                    String sidebarNavigationLabel = LocalizationProvider.localize(
                            "Switch to sidebar navigation", "shell.switch_to_sidebar_navigation_aria");
                    layoutToggleBtn.setAriaLabel(sidebarNavigationLabel);
                    layoutToggleBtn.getElement().setAttribute("title", sidebarNavigationLabel);
                    appBar.addToBottom(navMenuBar);
                } else {
                    navMenuBar.addClassName(CssClasses.CLASS_APP_BAR_HIDDEN);
                    if (navWrapper != null) navWrapper.removeClassName(CssClasses.CLASS_APP_BAR_HIDDEN);
                    layoutToggleBtn.setIcon(LucideIcon.GRID.create());
                    layoutToggleBtn.setAriaLabel(topNavigationLabel);
                    layoutToggleBtn.getElement().setAttribute("title", topNavigationLabel);
                }
            });

            appBar.addToTrailing(layoutToggleBtn);
        }

        // 2. Notification bell
        if (showNotifications) {
            var notifBtn = new Button(LucideIcon.BELL.create());
            notifBtn.addThemeVariants(ButtonVariant.TERTIARY);
            notifBtn.addClassName(CssClasses.CLASS_APP_BAR_ACTION_BTN);
            notifBtn.setAriaLabel(notificationBadge > 0
                    ? LocalizationProvider.localize("Notifications, {0} new", "shell.notifications_count_aria",
                            notificationBadge)
                    : LocalizationProvider.localize("Notifications", "shell.notifications_aria"));

            var notifWrap = new Div(notifBtn);
            notifWrap.addClassName(CssClasses.CLASS_APP_BAR_BADGE_WRAP);
            if (notificationBadge > 0) {
                notifWrap.getElement().setAttribute("data-badge",
                        notificationBadge > 99 ? "99+" : String.valueOf(notificationBadge));
            }

            var menu = new ContextMenu(notifBtn);
            menu.setOpenOnClick(true);
            notificationItems.forEach(menu::addItem);
            appBar.addToTrailing(notifWrap);
        }

        // 3. Language selector
        if (!languages.isEmpty()) {
            if (languageListener == null) {
                throw new IllegalStateException("withLanguageListener is required when using typed languages");
            }
            appBar.addToTrailing(Components.languageButton(languageListener,
                    languages.toArray(LanguageSelector.Language[]::new)));
        } else if (!languageItems.isEmpty()) {
            appBar.addToTrailing(Components.languageButton(languageItems.toArray(String[]::new)));
        }

        // 4. Theme toggle
        if (themeToggle) {
            var themeBtn = new Button(LucideIcon.MOON.create());
            themeBtn.addThemeVariants(ButtonVariant.TERTIARY);
            themeBtn.addClassName(CssClasses.CLASS_APP_BAR_ACTION_BTN);
            themeBtn.setAriaLabel(LocalizationProvider.localize(
                    "Switch to dark theme", "shell.switch_to_dark_theme_aria"));

            themeBtn.addClickListener(e -> {
                var ui = e.getSource().getUI().orElseThrow();
                boolean dark = !ColorSchemeSupport.isDark(ui);
                ColorSchemeSupport.setDark(ui, dark);
                themeBtn.setIcon((dark ? LucideIcon.SUN : LucideIcon.MOON).create());
                themeBtn.setAriaLabel(LocalizationProvider.localize(dark
                        ? "Switch to light theme" : "Switch to dark theme",
                        dark ? "shell.switch_to_light_theme_aria" : "shell.switch_to_dark_theme_aria"));
                ui.getPage().executeJs("try{localStorage.setItem('vaadin-theme',$0)}catch(_){}",
                        dark ? "dark" : "light");
            });

            themeBtn.addAttachListener(e -> e.getUI().getPage().executeJs(
                    """
                    (function(){
                      var t='';
                      try{t=localStorage.getItem('vaadin-theme')||''}catch(_){}
                      if(!t) t='mixed';
                      return t;
                    })()
                    """).then(String.class, theme -> {
                String scheme = java.util.Set.of("light", "dark", "auto", "mixed").contains(theme) ? theme : "mixed";
                ColorSchemeSupport.setScheme(e.getUI(), scheme);
                if (ColorSchemeSupport.DARK.equals(scheme) || "mixed".equals(scheme)) {
                    themeBtn.setIcon(LucideIcon.SUN.create());
                    themeBtn.setAriaLabel(LocalizationProvider.localize(
                            "Switch to light theme", "shell.switch_to_light_theme_aria"));
                } else {
                    themeBtn.setAriaLabel(LocalizationProvider.localize(
                            "Switch to dark theme", "shell.switch_to_dark_theme_aria"));
                }
            }));

            appBar.addToTrailing(themeBtn);
        }

        // 5. User avatar (rightmost in trailing slot)
        if (userName != null) {
            var avatar = new Avatar(userName);
            if (userAvatarUrl != null) {
                avatar.setImage(userAvatarUrl);
            }
            if (!userMenuItems.isEmpty()) {
                var menu = new ContextMenu(avatar);
                menu.setOpenOnClick(true);
                menu.addItem(userName);
                userMenuItems.forEach(menu::addItem);
            }
            appBar.addToTrailing(avatar);
        }

        // Trailing-slot escape hatch
        if (endCustomizer != null) {
            endCustomizer.accept(appBar);
        }

        // Assemble
        layout.setPrimarySection(AppLayout.Section.DRAWER);
        layout.addToNavbar(true, appBar);

        List<Component> drawerContent = new ArrayList<>();
        if (drawerHeader != null) drawerContent.add(drawerHeader);
        if (navWrapper   != null) drawerContent.add(navWrapper);
        if (!drawerContent.isEmpty()) {
            layout.addToDrawer(drawerContent.toArray(Component[]::new));
        }

        // Native-app behaviour on phones/tablets: global stylesheet, window-size tracking, bottom-nav marker.
        // The navbar above is touch-optimised (addToNavbar(true, ...)), hence bottomNavOnPhones = true.
        MobileNative.install(layout, true);
    }

    // ── Desktop MenuBar helpers ────────────────────────────────────────────────────

    private static MenuBar buildNavMenuBar(SideNav nav) {
        var menuBar = CoreUIUtils.localizeMenuBar(new MenuBar());
        menuBar.addThemeVariants(MenuBarVariant.TERTIARY);
        for (SideNavItem item : nav.getItems()) {
            addNavMenuItem(menuBar, item);
        }
        return menuBar;
    }

    private static void addNavMenuItem(MenuBar menuBar, SideNavItem item) {
        boolean hasChildren = !item.getItems().isEmpty();
        var mi = menuBar.addItem(navItemLabel(item.getLabel(), hasChildren));
        if (hasChildren) {
            addSubNavItems(mi.getSubMenu(), item.getItems());
        } else {
            String path = item.getPath();
            if (path != null && !path.isBlank()) {
                mi.addClickListener(e -> e.getSource().getUI().ifPresent(ui -> ui.navigate(path)));
            }
        }
    }

    private static Span navItemLabel(String text, boolean hasChildren) {
        var wrap = new Span();
        wrap.addClassName(CssClasses.CLASS_APP_BAR_NAV_ITEM_LABEL);
        // setText() before add(): it clears children. The label is an inline-flex row,
        // so the text is an anonymous flex item and still gets the gap before the
        // chevron — without paying for a class-less inner Span on every nav item.
        wrap.setText(text);
        if (hasChildren) {
            var chevron = LucideIcon.CHEVRON_DOWN.create();
            chevron.addClassName(CssClasses.CLASS_APP_BAR_NAV_CHEVRON);
            wrap.add(chevron);
        }
        return wrap;
    }

    private static void addSubNavItems(SubMenu subMenu, List<SideNavItem> items) {
        for (SideNavItem item : items) {
            var mi = subMenu.addItem(item.getLabel());
            if (item.getItems().isEmpty()) {
                String path = item.getPath();
                if (path != null && !path.isBlank()) {
                    mi.addClickListener(e -> e.getSource().getUI().ifPresent(ui -> ui.navigate(path)));
                }
            } else {
                addSubNavItems(mi.getSubMenu(), item.getItems());
            }
        }
    }

    // ── Internal helpers ──────────────────────────────────────────────────────────

    protected static void addAll(List<String> target, String... values) {
        if (values == null) return;
        for (var v : values) {
            if (v != null) target.add(v);
        }
    }

    /** Default implementation of {@link AppShellLayoutConfigurator.UserConfig}. */
    private static final class DefaultUserConfig implements AppShellLayoutConfigurator.UserConfig {

        String userName;
        String userAvatarUrl;
        final List<String> userMenuItems = new ArrayList<>();

        @Override
        public AppShellLayoutConfigurator.UserConfig name(String name) {
            this.userName = Objects.requireNonNull(name, "name");
            return this;
        }

        @Override
        public AppShellLayoutConfigurator.UserConfig avatar(String imageUrl) {
            this.userAvatarUrl = imageUrl;
            return this;
        }

        @Override
        public AppShellLayoutConfigurator.UserConfig menu(Consumer<AppShellLayoutConfigurator.UserConfig.MenuConfigurator> config) {
            var menuConfig = new DefaultMenuConfig();
            Objects.requireNonNull(config, "config").accept(menuConfig);
            addAll(userMenuItems, menuConfig.userMenuItems.toArray(String[]::new));
            return this;
        }

        private static final class DefaultMenuConfig
                implements AppShellLayoutConfigurator.UserConfig.MenuConfigurator {

            final List<String> userMenuItems = new ArrayList<>();

            @Override
            public AppShellLayoutConfigurator.UserConfig.MenuConfigurator item(String menuItem) {
                if (menuItem != null) {
                    userMenuItems.add(menuItem);
                }
                return this;
            }
        }
    }
}
