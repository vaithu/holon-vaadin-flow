package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasSizeConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasStyleConfigurator;

import com.iyensoft.vaadin.flow.components.MaterialHeader.Variant;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;
import com.holonplatform.vaadin.flow.components.support.ViewMode;

/** Fluent configuration for Material 3 content header slots and actions. */
public interface MaterialHeaderConfigurator<C extends MaterialHeaderConfigurator<C>>
        extends ComponentConfigurator<C>, HasSizeConfigurator<C>, HasStyleConfigurator<C> {

    C variant(Variant variant);

    C headline(Component headline);

    C headline(String headline);

    C headline(String headline, Component badge);

    C subtitle(Component subtitle);

    C breadcrumb(Component breadcrumb);

    C breadcrumb(BreadcrumbsItem... breadcrumbsItems);

    C media(Component media);

    C details(Component... components);

    C tags(Component... components);

    C leading(Component... components);

    C trailing(Component... components);

    /** Adds an item to the ⋮ "More actions" menu. Pair with {@code onMobile(...)} for mobile-only actions. */
    C overflowAction(String label, Runnable action);

    C sticky(boolean sticky);

    default C sticky() {
        return sticky(true);
    }

    /**
     * Sets the responsive {@link ViewMode} on the built {@link com.iyensoft.vaadin.flow.components.MaterialHeader},
     * controlling how responsive actions are rendered (inline vs. overflow menu).
     * <p>Overrides the generic {@link com.holonplatform.vaadin.flow.components.builders.ViewModeConfigurable#viewMode(ViewMode)}
     * mixin method so the header's own view mode state is kept in sync, in addition to the element attribute it sets.</p>
     * @param viewMode the ViewMode to apply (not null)
     * @return this builder
     */
    @Override
    C viewMode(ViewMode viewMode);
}
