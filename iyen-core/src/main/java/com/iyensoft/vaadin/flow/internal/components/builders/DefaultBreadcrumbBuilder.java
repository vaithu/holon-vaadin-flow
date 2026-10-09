package com.iyensoft.vaadin.flow.internal.components.builders;

import com.vaadin.flow.component.breadcrumbs.Breadcrumbs;
import com.iyensoft.vaadin.flow.components.builders.BreadcrumbBuilder;

public class DefaultBreadcrumbBuilder extends AbstractBreadcrumbConfigurator<BreadcrumbBuilder>
        implements BreadcrumbBuilder {

    public DefaultBreadcrumbBuilder(Breadcrumbs component) {
        super(component);
    }

    @Override
    public Breadcrumbs build() {
        applyPostProcessors();
        return getComponent();
    }

    @Override
    protected BreadcrumbBuilder getConfigurator() {
        return this;
    }
}

