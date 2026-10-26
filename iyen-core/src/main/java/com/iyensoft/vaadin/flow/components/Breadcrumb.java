package com.iyensoft.vaadin.flow.components;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.Nav;
import com.vaadin.flow.component.html.OrderedList;
import com.vaadin.flow.component.icon.VaadinIcon;

import java.util.function.Supplier;

/**
 * Lightweight breadcrumb component used by iyen-core headers and builders.
 */
public class Breadcrumb extends Nav {

    private final OrderedList list = new OrderedList();

    private Supplier<ListItem> separatorSupplier = BreadcrumbSeparator::new;

    public Breadcrumb() {
        addClassName("breadcrumb");
        getElement().setAttribute("aria-label", "Breadcrumb");
        list.addClassName("breadcrumb__list");
        super.add(list);
    }

    public Breadcrumb(ListItem... items) {
        this();
        add(items);
    }

    public void add(BreadcrumbItem item) {
        if (item != null) {
            list.add(item);
        }
    }

    public void add(ListItem... items) {
        if (items != null) {
            list.add(items);
        }
    }

    @Override
    public void remove(Component... components) {
        list.remove(components);
    }

    @Override
    public void removeAll() {
        list.removeAll();
    }

    public void clear() {
        removeAll();
    }

    public void addWithSeparators(ListItem... items) {
        if (items == null || items.length == 0) {
            return;
        }
        for (ListItem item : items) {
            if (item == null) {
                continue;
            }
            if (list.getComponentCount() > 0) {
                list.add(separatorSupplier.get());
            }
            list.add(item);
        }
    }

    public void setWithSeparators(ListItem... items) {
        removeAll();
        addWithSeparators(items);
    }

    public void item(String text, Class<? extends Component> navigationTarget) {
        add(new BreadcrumbItem(text, navigationTarget));
    }

    public void item(Component content) {
        add(new BreadcrumbItem(content));
    }

    public void separator() {
        list.add(separatorSupplier.get());
    }

    public void separator(VaadinIcon icon) {
        list.add(icon != null ? new BreadcrumbSeparator(icon) : separatorSupplier.get());
    }

    public void separator(Component customContent) {
        list.add(customContent != null ? new BreadcrumbSeparator(customContent) : separatorSupplier.get());
    }

    public void page(String text) {
        add(new BreadcrumbPage(text));
    }

    public void page(Localizable localizable) {
        add(new BreadcrumbPage(localizable));
    }

    public void page(Component... components) {
        add(new BreadcrumbPage(components));
    }

    public void setSeparatorSupplier(Supplier<ListItem> separatorSupplier) {
        if (separatorSupplier == null) {
            throw new IllegalArgumentException("Separator supplier must not be null");
        }
        this.separatorSupplier = separatorSupplier;
    }
}
