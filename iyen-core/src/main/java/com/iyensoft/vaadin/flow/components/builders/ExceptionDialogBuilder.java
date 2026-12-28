package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.ComponentBuilder;
import com.iyensoft.vaadin.flow.components.ExceptionDialog;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultExceptionDialogBuilder;

/**
 * Holon fluent builder for {@link ExceptionDialog}.
 *
 * @see ExceptionDialogConfigurator
 */
public interface ExceptionDialogBuilder
        extends ExceptionDialogConfigurator<ExceptionDialogBuilder>,
        ComponentBuilder<ExceptionDialog, ExceptionDialogBuilder> {

    /**
     * Creates a new builder for the given exception.
     *
     * @param throwable exception to display (not null)
     * @return a new builder
     */
    static ExceptionDialogBuilder create(Throwable throwable) {
        return new DefaultExceptionDialogBuilder(throwable);
    }
}
