package com.iyensoft.vaadin.flow.components;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.shared.Registration;

/**
 * Placeholder item for collapsed breadcrumb paths.
 */
public class BreadcrumbEllipsis extends BreadcrumbItem {

    private final Span content = new Span();

    public BreadcrumbEllipsis() {
        this((Component) null);
    }

    public BreadcrumbEllipsis(Component customContent) {
        content.addClassName("breadcrumb__ellipsis");
        content.getElement().setAttribute("aria-hidden", "true");
        content.getElement().setAttribute("aria-label", "More");
        content.getElement().setAttribute("role", "presentation");
        content.add(customContent != null ? customContent : defaultContent());
        add(content);
    }

    public Registration addEllipsisClickListener(ComponentEventListener<ClickEvent<Span>> listener) {
        content.addClassName("breadcrumb__ellipsis--clickable");
        return content.addClickListener(listener);
    }

    private static Span defaultContent() {
        Span dots = new Span("...");
        dots.addClassName("breadcrumb__ellipsis-icon");
        return dots;
    }
}
