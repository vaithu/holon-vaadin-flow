package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.iyensoft.vaadin.flow.components.ExceptionDialog;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultExceptionDialogConfigurator;

/**
 * Fluent configurator for {@link ExceptionDialog}.
 *
 * @param <C> concrete configurator type
 * @see ExceptionDialogBuilder
 */
public interface ExceptionDialogConfigurator<C extends ExceptionDialogConfigurator<C>>
        extends ComponentConfigurator<C> {

    /**
     * Sets the header title. Default: "An error occurred".
     *
     * @param title title (not null)
     * @return this configurator
     */
    C title(String title);

    /**
     * Permits access to stack-trace details and the copy action. Details are disabled by default.
     *
     * @param permitted true to permit detailed exception information
     * @return this configurator
     */
    C detailsPermitted(boolean permitted);

    /**
     * Opens the dialog immediately after {@code build()}.
     *
     * @return this configurator
     */
    C autoOpen();

    /**
     * Returns a fluent configurator for an existing dialog.
     *
     * @param dialog dialog to configure (not null)
     * @return a new configurator
     */
    static BaseExceptionDialogConfigurator configure(ExceptionDialog dialog) {
        return new DefaultExceptionDialogConfigurator(dialog);
    }

    /**
     * Non-generic base configurator.
     */
    interface BaseExceptionDialogConfigurator extends ExceptionDialogConfigurator<BaseExceptionDialogConfigurator> {
    }
}
