package com.holonplatform.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.internal.components.builders.DefaultBaseTitleConfigurator;
import com.holonplatform.vaadin.flow.components.Layout;

public interface TitleConfigurator<C extends TitleConfigurator<C>> extends
        ComponentConfigurator<C>,
        HasTextConfigurator<C>,
        HasBorderLayoutConfigurator<C>, HasComponentsConfigurator<C> {


    interface BaseTitleConfigurator extends TitleConfigurator<BaseTitleConfigurator> {

    }


    static BaseTitleConfigurator configure(Layout layout) {
        return new DefaultBaseTitleConfigurator(layout);
    }

}
