package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.MaterialAppBar;
import com.iyensoft.vaadin.flow.components.builders.MaterialAppBarBuilder;
import com.vaadin.flow.component.Component;

/** Default {@link MaterialAppBarBuilder} implementation. */
public class DefaultMaterialAppBarBuilder extends AbstractMaterialAppBarConfigurator<MaterialAppBarBuilder>
        implements MaterialAppBarBuilder {

    public DefaultMaterialAppBarBuilder(Component... components) {
        super(new MaterialAppBar());
        leading(components);
    }

    @Override
    protected MaterialAppBarBuilder getConfigurator() {
        return this;
    }

    @Override
    public MaterialAppBar build() {
        applyPostProcessors();
        return getComponent();
    }
}