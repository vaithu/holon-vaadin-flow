package com.holonplatform.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.HasInputEditorConfigurator;
import com.holonplatform.vaadin.flow.components.Layout;

public class DefaultInputEditorBuilder
        extends AbstractInputEditorConfigurator<HasInputEditorConfigurator.InputEditorBuilder>
        implements HasInputEditorConfigurator.InputEditorBuilder {

    private final Layout horizontalLayout;
    public DefaultInputEditorBuilder(Layout horizontalLayout) {
        super(horizontalLayout);
        this.horizontalLayout = horizontalLayout;
        this.horizontalLayout.addClassName(CssClasses.CLASS_HOLON_INPUT_EDITOR_LAYOUT);
    }

    /**
     * Get the actual configurator.
     *
     * @return the actual configurator
     */
    @Override
    protected InputEditorBuilder getConfigurator() {
        return this;
    }

    @Override
    public Layout build() {
        applyPostProcessors();
        return this.horizontalLayout;
    }
}
