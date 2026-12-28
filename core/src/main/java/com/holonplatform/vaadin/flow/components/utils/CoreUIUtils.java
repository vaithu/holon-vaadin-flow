package com.holonplatform.vaadin.flow.components.utils;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.HasComponent;
import com.holonplatform.vaadin.flow.components.builders.ButtonBuilder;
import com.holonplatform.vaadin.flow.components.builders.LabelBuilder;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H4;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.contextmenu.MenuItem;
import com.vaadin.flow.component.contextmenu.SubMenu;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.menubar.MenuBarVariant;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public final class CoreUIUtils {

    private CoreUIUtils() {
    }

    public static Div div(String className, Component... children) {
        StyleSheetSupport.require("utilities.css", "layout.css");
        Div div = new Div(children);
        if (className != null && !className.isEmpty()) {
            div.addClassName(className);
        }
        return div;
    }

    public static Component[] toComponents(HasComponent[] components) {
        StyleSheetSupport.require("utilities.css");
        return Arrays.stream(components).map(HasComponent::getComponent).toArray(Component[]::new);
    }

    public static LabelBuilder<H4> createH4(String title) {
        StyleSheetSupport.require("utilities.css");
        return LabelBuilder.h4()
                .text(title)
                .title(title)
                .styleNames(titleStyles());
    }

    public static Button createCloseButton() {
        Button close = ButtonBuilder.create()
                .icon(LucideIcon.X)
                .styleName(CssClasses.CLASS_BTN_CLOSE + " " + CssClasses.CLASS_H_DIALOG_CLOSE_BTN)
                .tooltipText(LocalizationProvider.localize("Close", "dialog.close_aria"))
                .ariaLabel("Close", "dialog.close_aria")
                .build();
        close.getElement().getThemeList().remove("error");
        return close;
    }

    public static String[] titleStyles() {
        return new String[]{CssClasses.CLASS_COLOR_TEXT_PRIMARY, CssClasses.CLASS_PADDING_SMALL};
    }

    public static String[] borderStyles() {
        return new String[]{CssClasses.CLASS_BORDER_BOTTOM, CssClasses.CLASS_BORDER_COLOR_CONTRAST_10};
    }

    /**
     * Puts the texts that Vaadin builds into a {@link MenuBar} in the language of the user. Vaadin has no message keys
     * for them: without this call the overflow button of the menu bar is announced in English whatever the language.
     *
     * @param menuBar the menu bar (not null)
     * @return the same menu bar
     */
    public static MenuBar localizeMenuBar(MenuBar menuBar) {
        menuBar.setI18n(new MenuBar.MenuBarI18n()
                .setMoreOptions(com.holonplatform.vaadin.flow.i18n.LocalizationProvider.localize("More items",
                        "menu_bar.more_options")));
        return menuBar;
    }

    /**
     * Puts the texts that Vaadin builds into a {@link com.vaadin.flow.component.sidenav.SideNav} in the language of the
     * user (the toggle that opens and closes the child items of an entry).
     *
     * @param sideNav the side navigation (not null)
     * @return the same side navigation
     */
    public static com.vaadin.flow.component.sidenav.SideNav localizeSideNav(
            com.vaadin.flow.component.sidenav.SideNav sideNav) {
        sideNav.setI18n(new com.vaadin.flow.component.sidenav.SideNav.SideNavI18n()
                .setToggle(com.holonplatform.vaadin.flow.i18n.LocalizationProvider.localize("Toggle child items",
                        "side_nav.toggle")));
        return sideNav;
    }

    /**
     * Puts the texts that Vaadin builds into a {@link com.vaadin.flow.component.breadcrumbs.Breadcrumbs} in the
     * language of the user (the label of the button that opens the items that do not fit).
     *
     * @param breadcrumbs the breadcrumbs (not null)
     * @return the same breadcrumbs
     */
    public static com.vaadin.flow.component.breadcrumbs.Breadcrumbs localizeBreadcrumbs(
            com.vaadin.flow.component.breadcrumbs.Breadcrumbs breadcrumbs) {
        breadcrumbs.setI18n(new com.vaadin.flow.component.breadcrumbs.Breadcrumbs.BreadcrumbsI18n()
                .setMoreItems(com.holonplatform.vaadin.flow.i18n.LocalizationProvider.localize("More items",
                        "breadcrumbs.more_items")));
        return breadcrumbs;
    }

    public static MenuBar createMenuToggle(Map<Grid.Column<?>, String> toggleableColumns) {
        MenuBar menuBar = localizeMenuBar(new MenuBar());
        menuBar.addThemeVariants(MenuBarVariant.TERTIARY);
        MenuItem menuItem = menuBar.addItem(LucideIcon.LAYOUT_GRID.create(),
                (ComponentEventListener<ClickEvent<MenuItem>>) null);
        SubMenu subMenu = menuItem.getSubMenu();

        toggleableColumns.forEach((column, header) -> {
            Checkbox checkbox = new Checkbox(header);
            checkbox.setValue(column.isVisible());
            checkbox.addValueChangeListener(event -> column.setVisible(event.getValue()));
            subMenu.addItem(checkbox, (ComponentEventListener<ClickEvent<MenuItem>>) null);
        });
        return menuBar;
    }

    public static List<FormLayout.ResponsiveStep> updateColumnValues(
            List<FormLayout.ResponsiveStep> steps, int sumOfAllColumnsSize) {
        List<FormLayout.ResponsiveStep> updatedSteps = new ArrayList<>();
        for (FormLayout.ResponsiveStep step : steps) {
            var jsonObject = step.toJson();
            if (jsonObject.has("columns")) {
                double columns = jsonObject.get("columns").asDouble();
                if (columns < sumOfAllColumnsSize) {
                    jsonObject.put("columns", sumOfAllColumnsSize);
                }
            }
            updatedSteps.add(step.readJson(jsonObject));
        }
        return updatedSteps;
    }

    public static int parseMinWidth(FormLayout.ResponsiveStep step) {
        String minWidth = org.apache.commons.lang3.StringUtils.substringAfter(step.toJson().toString(), ":");
        minWidth = org.apache.commons.lang3.StringUtils.substringBetween(minWidth, "\"", "\"");
        if (minWidth.endsWith("px")) {
            return Integer.parseInt(minWidth.replace("px", ""));
        }
        return 0;
    }

    public static final class Icon {

        private Icon() {
        }

        public static com.vaadin.flow.component.icon.SvgIcon createStatusIcon(String status) {
            boolean isAvailable = "Available".equals(status);
            com.vaadin.flow.component.icon.SvgIcon icon = isAvailable
                    ? LucideIcon.CHECK.create()
                    : LucideIcon.X.create();
            icon.getElement().getThemeList().add(isAvailable ? "badge success" : "badge error");
            icon.addClassName(CssClasses.CLASS_PADDING_XSMALL);
            return icon;
        }
    }
}
