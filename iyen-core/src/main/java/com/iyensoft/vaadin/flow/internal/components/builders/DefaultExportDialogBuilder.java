package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.ExportDialog;
import com.iyensoft.vaadin.flow.components.builders.ExportDialogBuilder;

/**
 * Default {@link ExportDialogBuilder} implementation.
 */
public class DefaultExportDialogBuilder extends AbstractExportDialogConfigurator<ExportDialogBuilder>
        implements ExportDialogBuilder {

    /**
     * Constructor.
     */
    public DefaultExportDialogBuilder() {
        super(new ExportDialog());
    }

    @Override
    protected ExportDialogBuilder getConfigurator() {
        return this;
    }

    @Override
    public ExportDialog build() {
        ExportDialog dialog = getComponent();
        if (isShouldAutoOpen()) {
            dialog.open();
        }
        applyPostProcessors();
        return dialog;
    }
}
