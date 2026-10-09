package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.MaterialHeader;
import com.iyensoft.vaadin.flow.components.Panel;
import com.iyensoft.vaadin.flow.components.builders.PanelConfigurator;

public class DefaultPanelHeaderBuilder<B extends PanelConfigurator<B>>
        extends AbstractMaterialHeaderConfigurator<PanelConfigurator.PanelHeaderBuilder<B>>
        implements PanelConfigurator.PanelHeaderBuilder<B> {

    private final Panel panel;
    private final B parent;

    public DefaultPanelHeaderBuilder(MaterialHeader header, Panel panel, B parent) {
        super(header);
        this.panel = panel;
        this.parent = parent;
    }

    @Override
    protected PanelConfigurator.PanelHeaderBuilder<B> getConfigurator() {
        return this;
    }

    @Override
    public B add() {
        panel.setHeader(getComponent());
        return parent;
    }
}
