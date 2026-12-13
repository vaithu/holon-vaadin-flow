package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasSizeConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasStyleConfigurator;

import com.iyensoft.vaadin.flow.internal.components.builders.DefaultEntityCreationFormConfigurator;
import com.iyensoft.vaadin.flow.components.EntityCreationForm;
import com.iyensoft.vaadin.flow.components.FormStepCard;
import com.iyensoft.vaadin.flow.components.FormViewUtils;
import com.iyensoft.vaadin.flow.components.StickyActionBar;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.breadcrumbs.BreadcrumbsItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Configurator for {@link EntityCreationForm} components.
 *
 * @param <C> Concrete configurator type
 */
public interface EntityCreationFormConfigurator<C extends EntityCreationFormConfigurator<C>>
        extends ComponentConfigurator<C>, HasSizeConfigurator<C>, HasStyleConfigurator<C> {

    C breadcrumb(BreadcrumbsItem... breadcrumbItems);
    C title(String title);
    C subtitle(String subtitle);
    C subtitle(Component component);
    C badge(String badgeText);

    /**
     * Back navigation shown in the header on phones (iOS "‹ label" link, Android arrow). Hidden on desktop.
     *
     * @param label  the label of the screen the user returns to, e.g. "Customers"
     * @param action the navigation to run
     * @return this
     */
    C onBack(String label, Runnable action);

    C headerAction(Component... components);
    C step(FormStepCard card);
    C steps(FormStepCard... cards);
    C status(String text, StickyActionBar.Variant variant);
    C progress(String label, int percent);

    C barAction(Component... components);

    C sticky(boolean sticky);

    /**
     * Presents the steps as sub-headers of one surface ({@code true}) or as separate cards
     * ({@code false}). Default: cards on desktop, sectioned on phones.
     *
     * @param sectioned the presentation
     * @return this
     */
    C sectioned(boolean sectioned);

    /**
     * Overload of {@link #headerAction(Component...)} that also accepts
     * {@link FormViewUtils.MirroredButton}s — for each one, its
     * {@link FormViewUtils.MirroredButton#header header} button is used automatically,
     * so a header/bar button pair created via {@link FormViewUtils#mirroredButton(String, boolean)}
     * can be passed directly here (and to {@link #barAction(Object...)}) without the caller
     * having to write {@code .header} / {@code .bar} themselves.
     *
     * <pre>{@code
     * var save = FormViewUtils.mirroredButton("Save", true);
     * // ...
     * .headerAction(save)   // instead of .headerAction(save.header)
     * .barAction(save)      // instead of .barAction(save.bar)
     * }</pre>
     *
     * @param items a mix of plain {@link Component}s and/or {@link FormViewUtils.MirroredButton}s
     * @return this (fluent)
     */
    default C headerAction(Object... items) {
        return headerAction(resolveActionComponents(items, true));
    }

    /**
     * Overload of {@link #barAction(Component...)} that also accepts
     * {@link FormViewUtils.MirroredButton}s — see {@link #headerAction(Object...)}.
     *
     * @param items a mix of plain {@link Component}s and/or {@link FormViewUtils.MirroredButton}s
     * @return this (fluent)
     */
    default C barAction(Object... items) {
        return barAction(resolveActionComponents(items, false));
    }

    private static Component[] resolveActionComponents(Object[] items, boolean header) {
        List<Component> components = new ArrayList<>();
        if (items != null) {
            for (Object item : items) {
                if (item instanceof FormViewUtils.MirroredButton mirrored) {
                    components.add(header ? mirrored.header : mirrored.bar);
                } else if (item instanceof Component component) {
                    components.add(component);
                } else if (item != null) {
                    throw new IllegalArgumentException(
                            "Unsupported action type: " + item.getClass().getName()
                                    + " — expected a Component or a FormViewUtils.MirroredButton");
                }
            }
        }
        return components.toArray(Component[]::new);
    }

    static BaseEntityCreationFormConfigurator configure(EntityCreationForm form) {
        return new DefaultEntityCreationFormConfigurator(form);
    }

    interface BaseEntityCreationFormConfigurator
            extends EntityCreationFormConfigurator<BaseEntityCreationFormConfigurator> {}
}
