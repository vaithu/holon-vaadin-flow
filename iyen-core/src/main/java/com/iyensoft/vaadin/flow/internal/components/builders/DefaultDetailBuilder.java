package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.CssClasses;

import com.holonplatform.vaadin.flow.components.utils.StyleSheetSupport;

import com.iyensoft.vaadin.flow.components.Components;
import com.iyensoft.vaadin.flow.components.builders.DetailBuilder;
import com.vaadin.flow.component.html.Div;

public class DefaultDetailBuilder
        extends AbstractDetailConfigurator<DetailBuilder>
        implements DetailBuilder {

    public DefaultDetailBuilder(Div detail) {
        super(detail);
        StyleSheetSupport.require(detail, "master-detail-v2.css");
        Components.configure(detail).styleName(CssClasses.CLASS_DETAIL_VIEW);
    }

    @Override
    protected DetailBuilder getConfigurator() {
        return this;
    }

    @Override
    public Div build() {
        applyPostProcessors();
        return getComponent();
    }
}
