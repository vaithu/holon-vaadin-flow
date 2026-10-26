package com.iyensoft.vaadin.flow.internal.components.builders;

import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;
import com.iyensoft.vaadin.flow.components.Breadcrumb;
import com.iyensoft.vaadin.flow.components.BreadcrumbItem;
import com.iyensoft.vaadin.flow.components.builders.BreadcrumbConfigurator;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.shared.HasTooltip;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.holonplatform.core.i18n.Localizable;

import java.util.Optional;
import java.util.function.Supplier;

public abstract class AbstractBreadcrumbConfigurator<C extends BreadcrumbConfigurator<C>>
        extends AbstractComponentConfigurator<Breadcrumb, C>
        implements BreadcrumbConfigurator<C> {

    protected AbstractBreadcrumbConfigurator(Breadcrumb component) {
        super(component);
    }


    @Override
    public C add(ListItem... items) {
        getComponent().add(items);
        return getConfigurator();
    }

    @Override
    public C add(BreadcrumbItem item) {
        getComponent().add(item);
        return getConfigurator();
    }

    @Override
    public C clear() {
        getComponent().removeAll();
        return getConfigurator();
    }

    @Override
    public C item(String text, Class<? extends Component> navigationTarget) {
        return add(new BreadcrumbItem(text, navigationTarget));
    }

    @Override
    public C item(Component content) {
        getComponent().item(content);
        return getConfigurator();
    }

    @Override
    public C separator() {
        getComponent().separator();
        return getConfigurator();
    }

    @Override
    public C separator(VaadinIcon icon) {
        getComponent().separator(icon);
        return getConfigurator();
    }

    @Override
    public C separator(Component customContent) {
        getComponent().separator(customContent);
        return getConfigurator();
    }

    @Override
    public C separatorSupplier(Supplier<ListItem> separatorSupplier) {
        if (separatorSupplier == null) {
            throw new IllegalArgumentException("Separator supplier must not be null");
        }
        getComponent().setSeparatorSupplier(separatorSupplier);
        return getConfigurator();
    }

    @Override
    public C page(String text) {
        getComponent().page(text);
        return getConfigurator();
    }

    @Override
    public C page(Localizable localizable) {
        getComponent().page(localizable);
        return getConfigurator();
    }

    @Override
    public C page(Component... components) {
        getComponent().page(components);
        return getConfigurator();
    }

    @Override
    public C addWithSeparators(ListItem... items) {
        getComponent().addWithSeparators(items);
        return getConfigurator();
    }

    @Override
    public C setWithSeparators(ListItem... items) {
        getComponent().setWithSeparators(items);
        return getConfigurator();
    }

    @Override
    protected Optional<HasSize> hasSize() {
        return Optional.empty();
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

