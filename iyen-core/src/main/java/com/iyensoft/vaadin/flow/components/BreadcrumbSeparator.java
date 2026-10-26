package com.iyensoft.vaadin.flow.components;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;

/**
 * Visual separator between breadcrumb items.
 */
public class BreadcrumbSeparator extends ListItem {

    public BreadcrumbSeparator() {
        this((Component) null);
    }

    public BreadcrumbSeparator(VaadinIcon icon) {
        this(icon != null ? icon.create() : null);
    }

    public BreadcrumbSeparator(Component content) {
        addClassName("breadcrumb__separator");
        getElement().setAttribute("aria-hidden", "true");
        getElement().setAttribute("role", "presentation");
        add(content != null ? content : defaultContent());
    }

    private static Span defaultContent() {
        Span slash = new Span("/");
        slash.addClassName("breadcrumb__separator-icon");
        return slash;
    }
}
