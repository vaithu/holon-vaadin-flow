package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import java.util.Objects;

import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.menubar.MenuBar;

/**
 * Toggles an application layout between its drawer navigation and a top menu bar.
 * The menu bar is created only when first selected.
 */
@StyleSheet("context://app-bar.css")
public final class DesktopMenuBarToggle extends Button {

    private final AppLayout layout;
    private final MaterialAppBar appBar;
    private final Component nav;
    private final SideNavModel model;

    private MenuBar menuBar;
    private boolean topNavigation;

    public DesktopMenuBarToggle(AppLayout layout, MaterialAppBar appBar, Component nav, SideNavModel model) {
        this.layout = Objects.requireNonNull(layout, "layout must not be null");
        this.appBar = Objects.requireNonNull(appBar, "appBar must not be null");
        this.nav = Objects.requireNonNull(nav, "nav must not be null");
        this.model = Objects.requireNonNull(model, "model must not be null");

        setIcon(LucideIcon.GRID.create());
        setAriaLabel(topNavigationLabel());
        addThemeVariants(ButtonVariant.TERTIARY);
        addClassName(CssClasses.CLASS_APP_BAR_ACTION_BTN);
        addClassName(CssClasses.CLASS_APP_BAR_LAYOUT_TOGGLE);
        addClickListener(event -> toggleNavigation());
    }

    private void toggleNavigation() {
        if (topNavigation) {
            menuBar.addClassName(CssClasses.CLASS_APP_BAR_HIDDEN);
            nav.removeClassName(CssClasses.CLASS_APP_BAR_HIDDEN);
            layout.setDrawerOpened(true);
            setDrawerTogglesHidden(false);
            setIcon(LucideIcon.GRID.create());
            setAriaLabel(topNavigationLabel());
        } else {
            if (menuBar == null) {
                menuBar = model.toMenuBar();
                menuBar.addClassName(CssClasses.CLASS_APP_BAR_NAV_MENUBAR);
                menuBar.addClassName(CssClasses.CLASS_APP_BAR_HIDDEN);
                appBar.addToBottom(menuBar);
            }
            menuBar.removeClassName(CssClasses.CLASS_APP_BAR_HIDDEN);
            nav.addClassName(CssClasses.CLASS_APP_BAR_HIDDEN);
            layout.setDrawerOpened(false);
            setDrawerTogglesHidden(true);
            setIcon(LucideIcon.MENU.create());
            setAriaLabel(sideNavigationLabel());
        }
        topNavigation = !topNavigation;
    }

    /** The drawer has nothing to show while the menu bar is the navigation, so its toggle goes away. */
    private void setDrawerTogglesHidden(boolean hidden) {
        appBar.getLeadingSlot().getChildren().filter(DrawerToggle.class::isInstance)
                .forEach(toggle -> toggle.setVisible(!hidden));
    }

    private static String topNavigationLabel() {
        return LocalizationProvider.localize("Switch to top navigation bar", "app_shell.top_navigation");
    }

    private static String sideNavigationLabel() {
        return LocalizationProvider.localize("Switch to sidebar navigation", "app_shell.side_navigation");
    }
}
