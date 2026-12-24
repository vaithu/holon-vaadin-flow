package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.ExceptionDialog;
import com.iyensoft.vaadin.flow.components.builders.ExceptionDialogBuilder;

/**
 * Default {@link ExceptionDialogBuilder} implementation.
 */
public class DefaultExceptionDialogBuilder extends AbstractExceptionDialogConfigurator<ExceptionDialogBuilder>
        implements ExceptionDialogBuilder {

    /**
     * Constructor.
     *
     * @param throwable exception to display
     */
    public DefaultExceptionDialogBuilder(Throwable throwable) {
        super(new ExceptionDialog(throwable));
    }

    @Override
    protected ExceptionDialogBuilder getConfigurator() {
        return this;
    }

    @Override
    public ExceptionDialog build() {
        ExceptionDialog dialog = getComponent();
        if (isShouldAutoOpen()) {
            dialog.open();
        }
        applyPostProcessors();
        return dialog;
    }
}
