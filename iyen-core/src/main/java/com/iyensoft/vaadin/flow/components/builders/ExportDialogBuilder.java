package com.iyensoft.vaadin.flow.components.builders;

import com.holonplatform.vaadin.flow.components.builders.ComponentBuilder;
import com.iyensoft.vaadin.flow.components.ExportDialog;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultExportDialogBuilder;

/**
 * Holon fluent builder for {@link ExportDialog}.
 *
 * @see ExportDialogConfigurator
 */
public interface ExportDialogBuilder
        extends ExportDialogConfigurator<ExportDialogBuilder>, ComponentBuilder<ExportDialog, ExportDialogBuilder> {

    /**
     * Creates a new {@link ExportDialogBuilder}.
     *
     * @return a new builder
     */
    static ExportDialogBuilder create() {
        return new DefaultExportDialogBuilder();
    }
}
