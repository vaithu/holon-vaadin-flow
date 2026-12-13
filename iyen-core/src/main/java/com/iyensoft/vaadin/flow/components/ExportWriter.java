package com.iyensoft.vaadin.flow.components;

import java.io.IOException;
import java.io.OutputStream;
import java.io.Serializable;

/**
 * Writes the export file for one {@link ExportFormat}. Supplied by the application, so the
 * {@link ExportDialog} stays independent of any entity, file library or data source.
 */
@FunctionalInterface
public interface ExportWriter extends Serializable {

    /**
     * Writes the file content.
     *
     * @param request what the user chose in the dialog (not null)
     * @param out     the download stream; do not close it
     * @throws IOException if writing fails
     */
    void write(ExportRequest request, OutputStream out) throws IOException;
}
