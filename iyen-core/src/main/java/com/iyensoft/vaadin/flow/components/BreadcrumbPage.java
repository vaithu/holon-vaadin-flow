package com.iyensoft.vaadin.flow.components;

import com.holonplatform.core.i18n.Localizable;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;

/**
 * Non-link breadcrumb item representing the current page.
 */
public class BreadcrumbPage extends BreadcrumbItem {

    private final Span content = new Span();

    public BreadcrumbPage(String text) {
        this();
        setText(text);
    }

    public BreadcrumbPage(Localizable localizable) {
        this();
        setLocalizableText(localizable);
    }

    public BreadcrumbPage(Component content) {
        this();
        if (content != null) {
            this.content.add(content);
        }
    }

    public BreadcrumbPage(Component... components) {
        this();
        if (components != null) {
            this.content.add(components);
        }
    }

    private BreadcrumbPage() {
        content.addClassName("breadcrumb__page");
        content.getElement().setAttribute("aria-disabled", "true");
        content.getElement().setAttribute("aria-current", "page");
        content.getElement().setAttribute("role", "link");
        add(content);
    }

    public void setText(String text) {
        content.setText(text != null ? text : "");
    }

    public void setLocalizableText(Localizable localizable) {
        setText(LocalizationProvider.localize(localizable).orElse(""));
    }
}
