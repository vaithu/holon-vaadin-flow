package com.iyensoft.vaadin.flow.internal.components.builders;

import java.util.Arrays;
import java.util.List;

import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;

/**
 * A declared breadcrumb entry. A {@link BreadcrumbsItem} is a component with a single parent, so the builders keep
 * the text and path and create a fresh item every time the header is rendered.
 *
 * @param text the label
 * @param path the navigation path, {@code null} for a plain label
 */
record Crumb(String text, String path) {

    static Crumb of(BreadcrumbsItem item) {
        return new Crumb(item.getText(), item.getPath());
    }

    static List<Crumb> of(String... labels) {
        return Arrays.stream(labels).map(label -> new Crumb(label, null)).toList();
    }

    static List<Crumb> of(BreadcrumbsItem... items) {
        return Arrays.stream(items).map(Crumb::of).toList();
    }

    BreadcrumbsItem toItem() {
        return path == null || path.isEmpty() ? new BreadcrumbsItem(text) : new BreadcrumbsItem(text, path);
    }
}
