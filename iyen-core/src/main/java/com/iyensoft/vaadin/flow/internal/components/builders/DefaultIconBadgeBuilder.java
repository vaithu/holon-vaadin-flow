package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.builders.IconBadgeBuilder;
import com.iyensoft.vaadin.flow.components.Alert;
import com.iyensoft.vaadin.flow.components.IconBadge;
import com.vaadin.flow.component.Component;
import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * Default {@link IconBadgeBuilder} implementation.
 */
public class DefaultIconBadgeBuilder
        extends AbstractIconBadgeConfigurator<IconBadgeBuilder>
        implements IconBadgeBuilder {

    public DefaultIconBadgeBuilder(Component icon, Alert.Variant variant, IconBadge.Size size) {
        super(new IconBadge(
                icon != null ? icon : LucideIcon.CIRCLE.create(),
                variant,
                size != null ? size : IconBadge.Size.DEFAULT));
    }

    @Override
    protected IconBadgeBuilder getConfigurator() {
        return this;
    }

    @Override
    public IconBadge build() {
        return getComponent();
    }
}



