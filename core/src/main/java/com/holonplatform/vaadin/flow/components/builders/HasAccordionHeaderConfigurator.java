package com.holonplatform.vaadin.flow.components.builders;

import com.vaadin.flow.component.contextmenu.ContextMenu;
import com.holonplatform.vaadin.flow.components.Layout;

import java.util.function.Consumer;

public interface HasAccordionHeaderConfigurator<C extends HasAccordionHeaderConfigurator<C>> extends
        LayoutConfigurator<C>, ComponentBuilder<Layout, C> {

    C title(String title);

    C menuBar(ContextMenu contextMenu);

    C addNewButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator);
    C statusButton(Consumer<ButtonConfigurator.BaseButtonConfigurator> configurator);


}
