package com.iyensoft.vaadin.flow.components;

import com.holonplatform.vaadin.flow.components.CssClasses;
import java.util.Objects;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.Tag;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.dependency.JsModule;

/**
 * The application navigation drawer, rendered in the browser from a shared {@link SideNavModel}.
 * <p>
 * It is a drop-in for the drawer content that {@code SideNavBuilder#buildWrapper()} produces: the same look
 * ({@code menu.css}, the collapsed icon rail), a filter field, the official
 * {@code vaadin-side-nav} with automatic highlighting of the current item. The difference is the cost. A
 * {@code SideNav} holds a server-side component for every item and icon of every UI; this holds one element and
 * the one JSON string every UI shares, so it stays flat however many entries the menu has and however many users are
 * connected.
 * <pre>{@code
 * addToDrawer(Components.appSideNav(MENU)
 *         .brand("My App")
 *         .searchable("Filter")
 *         .collapsible()
 *         .footer("v1.0"));
 * }</pre>
 * What it does not do: items cannot carry server-side listeners, badges or arbitrary components; the menu is data.
 * Use {@code SideNavBuilder} for a menu that needs those.
 *
 * @since 12.0.1
 */
@Tag("app-side-nav")
@JsModule("./app-side-nav.js")
public class AppSideNav extends Component implements HasStyle {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the navigation for a menu.
     * @param model the menu; share one instance between UIs (not null)
     */
    public AppSideNav(SideNavModel model) {
        StyleSheetSupport.require(this, "menu.css");
        addClassName(CssClasses.CLASS_SIDENAV_HOST);
        getElement().setProperty("model", Objects.requireNonNull(model, "model must not be null").json());
        getElement().setProperty("navLabel", LocalizationProvider.localize("Main navigation", "app_side_nav.aria_label"));
        getElement().setProperty("collapseLabel",
                LocalizationProvider.localize("Collapse navigation", "app_side_nav.collapse_aria"));
        getElement().setProperty("expandLabel",
                LocalizationProvider.localize("Expand navigation", "app_side_nav.expand_aria"));
    }

    /**
     * Shows a name above the menu.
     * @param text the text
     * @return this
     */
    public AppSideNav brand(String text) {
        getElement().setProperty("brand", text);
        return this;
    }

    /**
     * Shows a translated name above the menu.
     * @param text the text, translated for the current user
     * @return this
     */
    public AppSideNav brand(Localizable text) {
        return brand(localize(text));
    }

    /**
     * Shows a line of text below the menu.
     * @param text the text
     * @return this
     */
    public AppSideNav footer(String text) {
        getElement().setProperty("footer", text);
        return this;
    }

    /**
     * Shows a translated line of text below the menu.
     * @param text the text, translated for the current user
     * @return this
     */
    public AppSideNav footer(Localizable text) {
        return footer(localize(text));
    }

    /**
     * Shows a field above the menu that filters the entries, expanding the groups that contain a match.
     * @param placeholder the field's placeholder
     * @return this
     */
    public AppSideNav searchable(String placeholder) {
        getElement().setProperty("searchPlaceholder", placeholder);
        return this;
    }

    /**
     * Shows a filter field with a translated placeholder.
     * @param placeholder the placeholder, translated for the current user
     * @return this
     */
    public AppSideNav searchable(Localizable placeholder) {
        return searchable(localize(placeholder));
    }

    /**
     * Sets the accessible name of the navigation landmark, which screen readers announce. Defaults to a translated
     * "Main navigation".
     * @param label the name
     * @return this
     */
    public AppSideNav ariaLabel(String label) {
        getElement().setProperty("navLabel", label);
        return this;
    }

    /**
     * Sets the accessible name of the navigation landmark.
     * @param label the name, translated for the current user
     * @return this
     */
    public AppSideNav ariaLabel(Localizable label) {
        return ariaLabel(localize(label));
    }

    private static String localize(Localizable text) {
        Localizable value = Objects.requireNonNull(text, "text");
        return LocalizationProvider.localize(value)
                .orElse(value.getMessage() != null ? value.getMessage() : value.getMessageCode());
    }

    /**
     * Renders each top-level group as its own labelled, collapsible section (the Aura dashboard layout) instead of
     * one expandable tree. The section holding the current page starts open.
     * @return this
     */
    public AppSideNav sections() {
        getElement().setProperty("sections", true);
        return this;
    }

    /**
     * Shows a toggle at the bottom that collapses the drawer to an icon rail.
     * @return this
     */
    public AppSideNav collapsible() {
        getElement().setProperty("collapsible", true);
        return this;
    }

    /**
     * Collapses this navigation to the icon rail, or expands it again. Works whether or not
     * {@link #collapsible()} shows the toggle; the toggle and this method drive the same state.
     * @param collapsed {@code true} for the icon rail
     * @return this
     */
    public AppSideNav setCollapsed(boolean collapsed) {
        getElement().setProperty("collapsed", collapsed);
        return this;
    }

    /**
     * Collapses or expands the navigation drawer of the current page from any view, e.g. a view that needs the
     * full width collapses it in {@code onAttach} and expands it again in {@code onDetach}. Works for this
     * component and for the drawer built by {@code SideNavBuilder} (which shows no tooltips in the rail).
     * @param ui the UI (not null)
     * @param collapsed {@code true} for the icon rail
     */
    public static void setCollapsed(UI ui, boolean collapsed) {
        Objects.requireNonNull(ui, "ui must not be null");
        ui.getPage().executeJs("var h=document.querySelector('.sidenav-host');if(!h)return;"
                + "if(h.localName==='app-side-nav'){h.collapsed=$0;return;}"
                + "h.classList.toggle('sidenav-host--collapsed',$0);"
                + "var al=h.closest('vaadin-app-layout');if(al)al.classList.toggle('sidenav-collapsed',$0);",
                collapsed);
    }

}
