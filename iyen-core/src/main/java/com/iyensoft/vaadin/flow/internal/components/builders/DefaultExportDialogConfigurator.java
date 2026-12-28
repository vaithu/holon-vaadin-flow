package com.iyensoft.vaadin.flow.internal.components.builders;

import com.iyensoft.vaadin.flow.components.ExportDialog;
import com.iyensoft.vaadin.flow.components.builders.ExportDialogConfigurator;

/**
 * Default {@link ExportDialogConfigurator.BaseExportDialogConfigurator} implementation, returned by
 * {@link ExportDialogConfigurator#configure(ExportDialog)}.
 */
public class DefaultExportDialogConfigurator
        extends AbstractExportDialogConfigurator<ExportDialogConfigurator.BaseExportDialogConfigurator>
        implements ExportDialogConfigurator.BaseExportDialogConfigurator {

    /**
     * Constructor.
     *
     * @param dialog the existing dialog to configure (not null)
     */
    public DefaultExportDialogConfigurator(ExportDialog dialog) {
        super(dialog);
    }

    @Override
    protected ExportDialogConfigurator.BaseExportDialogConfigurator getConfigurator() {
        return this;
    }
}
