package com.holonplatform.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.components.Layout;
import com.vaadin.flow.component.Component;

public class DefaultLayoutBuilder
        extends AbstractLayoutConfigurator<Layout, LayoutBuilder>
        implements LayoutBuilder {

    public DefaultLayoutBuilder(Layout component) {
        super(component);
    }

    public DefaultLayoutBuilder(Component... components) {
        super(new Layout(components));
    }

    @Override
    public Layout build() {
        applyPostProcessors();
        return getComponent();
    }

    @Override
    protected LayoutBuilder getConfigurator() {
        return this;
    }
}
