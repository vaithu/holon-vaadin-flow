package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.ExceptionDialog;
import com.iyensoft.vaadin.flow.components.builders.ExceptionDialogConfigurator;

/**
 * Default configurator for an existing {@link ExceptionDialog}.
 */
public class DefaultExceptionDialogConfigurator
        extends AbstractExceptionDialogConfigurator<ExceptionDialogConfigurator.BaseExceptionDialogConfigurator>
        implements ExceptionDialogConfigurator.BaseExceptionDialogConfigurator {

    /**
     * Constructor.
     *
     * @param dialog dialog to configure
     */
    public DefaultExceptionDialogConfigurator(ExceptionDialog dialog) {
        super(dialog);
    }

    @Override
    protected ExceptionDialogConfigurator.BaseExceptionDialogConfigurator getConfigurator() {
        return this;
    }
}
