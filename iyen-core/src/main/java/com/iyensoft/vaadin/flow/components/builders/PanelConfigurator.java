package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.*;
import com.iyensoft.vaadin.flow.components.Panel;
import com.iyensoft.vaadin.flow.components.PanelVariant;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultPanelConfigurator;
import com.vaadin.flow.component.Component;

public interface PanelConfigurator<C extends PanelConfigurator<C>>
        extends ComponentConfigurator<C>, HasSizeConfigurator<C>, HasStyleConfigurator<C> {

    PanelHeaderBuilder<C> header();

    PanelFooterBuilder<C> footer();

    C content(Component... components);
    C emptyState(String title);

    C header(Component header);

    C header(String title);

    C footer(Component footer);

    C card();

    C padding(boolean padding);

    C background(PanelVariant.Background background);

    C withThemeVariants(PanelVariant.Background... variants);

    default C withoutPadding() {
        return padding(false);
    }

    static BasePanelConfigurator configure(Panel panel) {
        return new DefaultPanelConfigurator(panel);
    }

    interface BasePanelConfigurator extends PanelConfigurator<BasePanelConfigurator> {

    }

    interface PanelHeaderBuilder<B extends PanelConfigurator<B>> extends MaterialHeaderConfigurator<PanelHeaderBuilder<B>> {
        B add();
    }
    interface PanelFooterBuilder<D extends PanelConfigurator<D>> extends FooterConfigurator<PanelFooterBuilder<D>> {
        D add();
    }
}
