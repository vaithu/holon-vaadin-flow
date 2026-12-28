package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasAriaLabelConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasPlaceholderConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasSizeConfigurator;
import com.holonplatform.vaadin.flow.components.builders.HasStyleConfigurator;

import com.holonplatform.core.i18n.Localizable;
import com.iyensoft.vaadin.flow.components.GridToolbar;
import com.holonplatform.vaadin.flow.components.BeanListing;
import com.holonplatform.vaadin.flow.components.PropertyListing;
import com.iyensoft.vaadin.flow.components.DynamicFilterPanel;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.holonplatform.vaadin.flow.util.LucideIcon;

/** Fluent configuration for a {@link GridToolbar}. */
public interface GridToolbarConfigurator<C extends GridToolbarConfigurator<C>>
        extends ComponentConfigurator<C>, HasSizeConfigurator<C>, HasStyleConfigurator<C>, HasAriaLabelConfigurator<C>, HasPlaceholderConfigurator<C> {

    C searchPlaceholder(Localizable placeholder);

    default C searchPlaceholder(String placeholder) {
        return searchPlaceholder((placeholder == null) ? null : Localizable.builder().message(placeholder).build());
    }

    default C searchPlaceholder(String defaultPlaceholder, String messageCode, Object... arguments) {
        return searchPlaceholder(Localizable.builder().message((defaultPlaceholder == null) ? "" : defaultPlaceholder)
                .messageCode(messageCode).messageArguments(arguments).build());
    }

    @Override
    default C placeholder(String placeholder) {
        return searchPlaceholder(placeholder);
    }

    @Override
    default C placeholder(Localizable placeholder) {
        return searchPlaceholder(placeholder);
    }

    C filterContent(Component content);

    C filterPanel(DynamicFilterPanel<?> panel);

    C filterActiveCount(int count);

    C primaryAction(Component action);

    /** Puts components on the toolbar row right after the search field, such as a chip group. */
    C afterSearch(Component... components);

    C selectionGrid(Grid<?> grid);
    C selectionListing(BeanListing<?> listing);
    C selectionListing(PropertyListing listing);

    C selectedCount(int count);

    C clearSelection(Runnable action);

    C bulkAction(Localizable label, Runnable action);

    default C bulkAction(String label, Runnable action) {
        return bulkAction((label == null) ? null : Localizable.builder().message(label).build(), action);
    }

    default C bulkAction(String defaultLabel, String messageCode, Runnable action) {
        return bulkAction(Localizable.builder().message((defaultLabel == null) ? "" : defaultLabel)
                .messageCode(messageCode).build(), action);
    }

    C bulkAction(LucideIcon icon, Localizable label, Runnable action);

    /**
     * A bulk action that is enabled only while a condition on the selection holds. The toolbar asks it each time the
     * selection changes, so it must be cheap and must not query: read the selected items the listing already has.
     *
     * @param enabledWhen the condition; null means always enabled
     */
    C bulkAction(LucideIcon icon, Localizable label, java.util.function.BooleanSupplier enabledWhen, Runnable action);

    /** Like {@link #bulkAction(LucideIcon, Localizable, java.util.function.BooleanSupplier, Runnable)}, destructive. */
    C destructiveBulkAction(LucideIcon icon, Localizable label, java.util.function.BooleanSupplier enabledWhen,
            Runnable action);

    default C bulkAction(LucideIcon icon, String label, Runnable action) {
        return bulkAction(icon, (label == null) ? null : Localizable.builder().message(label).build(), action);
    }

    default C bulkAction(LucideIcon icon, String defaultLabel, String messageCode, Runnable action) {
        return bulkAction(icon, Localizable.builder().message((defaultLabel == null) ? "" : defaultLabel)
                .messageCode(messageCode).build(), action);
    }

    C destructiveBulkAction(Localizable label, Runnable action);

    default C destructiveBulkAction(String label, Runnable action) {
        return destructiveBulkAction((label == null) ? null : Localizable.builder().message(label).build(), action);
    }

    default C destructiveBulkAction(String defaultLabel, String messageCode, Runnable action) {
        return destructiveBulkAction(Localizable.builder().message((defaultLabel == null) ? "" : defaultLabel)
                .messageCode(messageCode).build(), action);
    }

    C destructiveBulkAction(LucideIcon icon, Localizable label, Runnable action);

    default C destructiveBulkAction(LucideIcon icon, String label, Runnable action) {
        return destructiveBulkAction(icon, (label == null) ? null : Localizable.builder().message(label).build(), action);
    }

    default C destructiveBulkAction(LucideIcon icon, String defaultLabel, String messageCode, Runnable action) {
        return destructiveBulkAction(icon, Localizable.builder().message((defaultLabel == null) ? "" : defaultLabel)
                .messageCode(messageCode).build(), action);
    }

    // Options menu methods
    C optionsMenu(boolean enable);

    default C optionsMenu() {
        return optionsMenu(true);
    }

    C optionsMenuAction(Localizable label, Runnable action);

    default C optionsMenuAction(String label, Runnable action) {
        return optionsMenuAction((label == null) ? null : Localizable.builder().message(label).build(), action);
    }

    default C optionsMenuAction(String defaultLabel, String messageCode, Runnable action) {
        return optionsMenuAction(Localizable.builder().message((defaultLabel == null) ? "" : defaultLabel)
                .messageCode(messageCode).build(), action);
    }

    C optionsMenuActionWithContent(Component content, Runnable action);

    // Configuration methods for standard grid operations
    C sort(boolean enabled);
    C refresh(boolean enabled);
    C resetColumnWidths(boolean enabled);
    C showHideColumns(boolean enabled);
    C viewModeToggle(boolean enabled);
}