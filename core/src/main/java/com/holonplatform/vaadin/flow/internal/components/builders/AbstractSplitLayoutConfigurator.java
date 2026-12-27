package com.holonplatform.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.components.builders.SplitLayoutConfigurator;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.shared.HasTooltip;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.component.splitlayout.SplitLayoutVariant;

import java.util.Optional;
import java.util.Objects;

public abstract class AbstractSplitLayoutConfigurator<C extends SplitLayoutConfigurator<C>>
        extends AbstractComponentConfigurator<SplitLayout, C> implements SplitLayoutConfigurator<C> {
    public AbstractSplitLayoutConfigurator(SplitLayout component) {
        super(component);
    }

    @Override
    public C withThemeVariants(SplitLayoutVariant... variants) {
        getComponent().addThemeVariants(variants);
        return getConfigurator();
    }

    @Override
    public C primaryComponent(Component... components) {
        getComponent().addToPrimary(components);
        return getConfigurator();
    }

    @Override
    public C secondaryComponent(Component... components) {
        getComponent().addToSecondary(components);
        return getConfigurator();
    }

    @Override
    public void toggle(ToggleMode toggleMode) {

        switch (toggleMode) {
            case PRIMARY_VISIBLE_ONLY :
                getComponent().getSecondaryComponent().setVisible(false);
                break;
            case SECONDARY_VISIBLE_ONlY :
                getComponent().getPrimaryComponent().setVisible(false);
                break;
            case BOTH_VISIBLE :
                getComponent().getPrimaryComponent().setVisible(true);
                getComponent().getSecondaryComponent().setVisible(true);
        }
    }

    @Override
    public void remove(Component... components) {
        getComponent().remove(components);
    }

    @Override
    public void removeAll() {
        getComponent().removeAll();
    }

    @Override
    public C orientation(SplitLayout.Orientation orientation) {
        getComponent().setOrientation(orientation);
        return getConfigurator();
    }

    @Override
    public C splitterPosition(double position) {
        getComponent().setSplitterPosition(position);
        return getConfigurator();
    }

    @Override
    public C primaryStyle(String styleName, String value) {
        requireCustomProperty(styleName);
        getComponent().getPrimaryComponent().getElement().getStyle().set(styleName, value);
        return getConfigurator();
    }

    @Override
    public C secondaryStyle(String styleName, String value) {
        requireCustomProperty(styleName);
        getComponent().getSecondaryComponent().getElement().getStyle().set(styleName, value);
        return getConfigurator();
    }

    private static void requireCustomProperty(String name) {
        Objects.requireNonNull(name, "CSS custom property name must not be null");
        if (!name.startsWith("--") || name.length() == 2) {
            throw new IllegalArgumentException("Style name must be a CSS custom property beginning with '--'");
        }
    }

    @Override
    protected Optional<HasSize> hasSize() {
        return Optional.of(getComponent());
    }

    @Override
    protected Optional<HasStyle> hasStyle() {
        return Optional.of(getComponent());
    }

    @Override
    protected Optional<HasEnabled> hasEnabled() {
        return Optional.empty();
    }

    @Override
    protected Optional<HasTooltip> hasTooltip() {
        return Optional.empty();
    }
}
