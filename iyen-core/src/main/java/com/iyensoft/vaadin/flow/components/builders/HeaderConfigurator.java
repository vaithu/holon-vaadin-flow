package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.ButtonConfigurator;
import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasEnabledConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasSizeConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasStyleConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasThemeVariantConfigurator;

import com.iyensoft.vaadin.flow.internal.components.builders.DefaultHeaderConfigurator;
import com.iyensoft.vaadin.flow.components.Layout;
import com.iyensoft.vaadin.flow.components.Breadcrumb;
import com.iyensoft.vaadin.flow.components.BreadcrumbItem;
import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.Header;
import com.iyensoft.vaadin.flow.enums.HeaderVariant;
import com.iyensoft.vaadin.flow.enums.HeadingLevel;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.menubar.MenuBar;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;

import java.util.Optional;
import java.util.function.Consumer;

@SuppressWarnings("all")
public interface HeaderConfigurator<C extends HeaderConfigurator<C>> extends ComponentConfigurator<C>,
        HasSizeConfigurator<C>, HasStyleConfigurator<C>, HasEnabledConfigurator<C>,
        HasThemeVariantConfigurator<HeaderVariant, C> {

    C prefix(Component... components);

    default C heading(Component component) {
        return heading(component, HeadingLevel.NONE);
    }

    C heading(Component component, HeadingLevel headingLevel);

    default C heading(String title) {
        return heading(title, HeadingLevel.H2);
    }

    C heading(String title, HeadingLevel headingLevel);

    default C hidePrefixOnDesktop() {
        return hidePrefixOnDesktop(true);
    }

    C hidePrefixOnDesktop(boolean hidePrefixOnDesktop);

    C sticky(boolean sticky);

    default C withoutSticky() {
        return sticky(false);
    }

    C breadcrumb(BreadcrumbItem... items);
    C breadcrumb(Breadcrumb breadcrumb);

    C details(Component... components);

    C actions(Component... components);

    /**
     * Components rendered inline right after the heading, e.g. a status badge.
     */
    C suffix(Component... components);

    /**
     * Shows a muted count pill after the heading (e.g. {@code "48 total"}).
     */
    default C count(String text) {
        return suffix(Components.span().text(text).styleName("iyen-header__count").build());
    }

    /**
     * Appends a call-to-action button that keeps its full-size primary look
     * (plain {@link #actions} are normalised to small buttons).
     */
    C primaryAction(String text, VaadinIcon icon, Runnable onClick);

    /**
     * Appends an outlined secondary button at full size (e.g. {@code "Save draft"}).
     */
    C secondaryAction(String text, VaadinIcon icon, Runnable onClick);

    /**
     * Prefixes the header with a tertiary back chevron (the native phone top-bar pattern).
     */
    C back(Runnable onBack);

    /**
     * Appends a text link action (e.g. {@code "Edit"}, {@code "+ Add address"}), styled {@code .iyen-header__link}.
     */
    C link(String text, Runnable onClick);

    /**
     * Appends a tertiary icon-only action with an accessible label and tooltip
     * (toolbar icons such as Filter / Export / Search), styled {@code .iyen-header__icon}.
     */
    C iconAction(VaadinIcon icon, String label, Runnable onClick);

    /**
     * Muted one-line subtitle under the heading (styled {@code .iyen-header__subtitle}).
     */
    default C subtitle(String text) {
        return details(Components.span().text(text).styleName("iyen-header__subtitle").build());
    }

    /**
     * Back chevron that navigates to the given route target.
     */
    default C back(Class<? extends Component> target) {
        return back(() -> UI.getCurrent().navigate(target));
    }

    C edit(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator);

    C options(MenuBar menuBar);
    C options(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator);

    C newBtn(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator);

    C refresh(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator);

    C close(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator);

    Optional<Tabs> getTabs();

    C tabs(Tab... tabs);

    C tabs(Tabs tabs);

    C withoutBorder();

    C withoutColumnGap();

    Layout getColumnLayout();
    Layout getRowLayout();

    static HeaderConfigurator.BaseHeaderConfigurator configure(Header header) {
        return new DefaultHeaderConfigurator(header);
    }

    interface BaseHeaderConfigurator extends HeaderConfigurator<HeaderConfigurator.BaseHeaderConfigurator> {

    }
}
