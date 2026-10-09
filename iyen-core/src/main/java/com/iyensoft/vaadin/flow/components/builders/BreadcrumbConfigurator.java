package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;

import com.iyensoft.vaadin.flow.internal.components.builders.DefaultBreadcrumbConfigurator;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.Breadcrumbs;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;

/**
 * Fluent configurator for the standard Vaadin {@link Breadcrumbs} component
 * (used in {@link Breadcrumbs.Mode#MANUAL} mode).
 *
 * @param <C> Concrete configurator type
 */
public interface BreadcrumbConfigurator<C extends BreadcrumbConfigurator<C>> extends ComponentConfigurator<C> {

    C add(BreadcrumbsItem... items);

    C clear();

    /** Adds a clickable item linking to the given navigation target view. */
    C item(String text, Class<? extends Component> navigationTarget);

    /** Adds a clickable item linking to the given path. */
    C item(String text, String path);

    /** Adds the current, non-clickable page item. */
    C page(String text);

    /** Adds the current, non-clickable page item, with a localizable text. */
    C page(Localizable localizable);


    static BaseBreadcrumbConfigurator configure(Breadcrumbs breadcrumb) {
        return new DefaultBreadcrumbConfigurator(breadcrumb);
    }

    interface BaseBreadcrumbConfigurator extends BreadcrumbConfigurator<BaseBreadcrumbConfigurator> {
    }
}




