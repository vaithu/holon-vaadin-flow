package com.holonplatform.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.HasComponent;
import com.holonplatform.vaadin.flow.components.utils.CoreUIUtils;
import com.holonplatform.vaadin.flow.internal.components.builders.DefaultSplitLayoutConfigurator;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.component.splitlayout.SplitLayoutVariant;

public interface SplitLayoutConfigurator<C extends SplitLayoutConfigurator<C>>
        extends ComponentConfigurator<C>, HasStyleConfigurator<C>,
        HasThemeVariantConfigurator<SplitLayoutVariant, C>,HasSizeConfigurator<C> {

    C primaryComponent(Component... components);

    default C primaryComponent(HasComponent... components) {
        return primaryComponent(CoreUIUtils.toComponents(components));
    }

    C secondaryComponent(Component... components);

    default C secondaryComponent(HasComponent... components) {
        return secondaryComponent(CoreUIUtils.toComponents(components));
    }

    void toggle(ToggleMode toggleMode);

    void remove(Component... components);

    default void remove(HasComponent... components) {
        remove(CoreUIUtils.toComponents(components));
    }

    void removeAll();

    C orientation(SplitLayout.Orientation orientation);

    C splitterPosition(double position);

    /**
     * Sets a runtime CSS custom property on the primary content.
     *
     * @param styleName CSS custom property name, beginning with {@code --}
     * @param value CSS custom property value
     * @return this configurator
     */
    C primaryStyle(String styleName, String value);

    /**
     * Sets a runtime CSS custom property on the secondary content.
     *
     * @param styleName CSS custom property name, beginning with {@code --}
     * @param value CSS custom property value
     * @return this configurator
     */
    C secondaryStyle(String styleName, String value);

    static BaseSplitLayoutConfigurator configure(SplitLayout splitLayout) {
        return new DefaultSplitLayoutConfigurator(splitLayout);
    }

    interface BaseSplitLayoutConfigurator extends SplitLayoutConfigurator<BaseSplitLayoutConfigurator> {

    }

    enum ToggleMode {
        PRIMARY_VISIBLE_ONLY,
        SECONDARY_VISIBLE_ONlY,
        BOTH_VISIBLE
    }


}
