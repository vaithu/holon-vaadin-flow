package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.Footer;
import com.iyensoft.vaadin.flow.internal.components.builders.AbstractFooterConfigurator;
import com.iyensoft.vaadin.flow.components.Panel;
import com.iyensoft.vaadin.flow.components.builders.PanelConfigurator;

public class DefaultPanelFooterBuilder<D extends PanelConfigurator<D>>
        extends AbstractFooterConfigurator<PanelConfigurator.PanelFooterBuilder<D>>
        implements PanelConfigurator.PanelFooterBuilder<D> {

    private final Panel panel;
    private final D parent;

    public DefaultPanelFooterBuilder(Footer footer, Panel panel, D parent) {
        super(footer);
        this.panel = panel;
        this.parent = parent;
    }

    @Override
    protected PanelConfigurator.PanelFooterBuilder<D> getConfigurator() {
        return this;
    }

    @Override
    public D add() {
        panel.setFooter(footer());
        return parent;
    }
}
