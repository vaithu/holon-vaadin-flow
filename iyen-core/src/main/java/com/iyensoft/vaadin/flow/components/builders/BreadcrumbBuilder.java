package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.ComponentBuilder;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultBreadcrumbBuilder;
import com.vaadin.flow.component.breadcrumbs.Breadcrumbs;

public interface BreadcrumbBuilder extends BreadcrumbConfigurator<BreadcrumbBuilder>,
        ComponentBuilder<Breadcrumbs, BreadcrumbBuilder> {

    static BreadcrumbBuilder create() {
        return create(new Breadcrumbs(Breadcrumbs.Mode.MANUAL));
    }

    static BreadcrumbBuilder create(Breadcrumbs breadcrumb) {
        return new DefaultBreadcrumbBuilder(breadcrumb);
    }
}


