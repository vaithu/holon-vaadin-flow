package com.iyensoft.vaadin.flow.components;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.ListItem;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.RouterLink;

/**
 * Simple breadcrumb list item used by iyen-core headers/builders.
 */
public class BreadcrumbItem extends ListItem {

    private RouterLink link;

    public BreadcrumbItem() {
        addClassName("breadcrumb__item");
    }

    public BreadcrumbItem(String text) {
        this(new Span(text));
    }

    public BreadcrumbItem(Component content) {
        this();
        if (content != null) {
            if (content instanceof RouterLink routerLink) {
                link = routerLink;
                link.addClassName("breadcrumb__link");
            }
            add(content);
        }
    }

    public BreadcrumbItem(String text, Class<? extends Component> navigationTarget) {
        this(new RouterLink(text, navigationTarget));
    }

    public BreadcrumbItem(Component... components) {
        this();
        if (components != null) {
            for (Component component : components) {
                if (component instanceof RouterLink routerLink) {
                    link = routerLink;
                    link.addClassName("breadcrumb__link");
                }
            }
            add(components);
        }
    }

    public void afterNavigation(AfterNavigationEvent event) {
        if (link == null || event == null || event.getLocation() == null) {
            return;
        }
        String href = normalizePath(link.getHref());
        String current = normalizePath(event.getLocation().getPath());
        if (href.equals(current)) {
            link.getElement().setAttribute("aria-current", "page");
        } else {
            link.getElement().removeAttribute("aria-current");
        }
    }

    private static String normalizePath(String path) {
        if (path == null) {
            return "";
        }
        String normalized = path.startsWith("/") ? path.substring(1) : path;
        return normalized.endsWith("/") && normalized.length() > 1
                ? normalized.substring(0, normalized.length() - 1)
                : normalized;
    }
}
