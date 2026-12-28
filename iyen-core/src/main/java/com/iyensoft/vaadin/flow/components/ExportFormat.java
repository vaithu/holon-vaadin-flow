package com.iyensoft.vaadin.flow.components;

import java.io.Serializable;
import java.util.Objects;

import com.holonplatform.vaadin.flow.util.LucideIcon;

/**
 * A file format offered by the {@link ExportDialog}: how it is presented (label, description, icon)
 * and how it is produced ({@link ExportWriter}).
 *
 * @param id            unique id within one dialog
 * @param label         card title, e.g. "CSV"
 * @param description   card sub-title, e.g. "Best for spreadsheets"
 * @param icon          card icon
 * @param fileExtension file extension without the dot, e.g. "csv"
 * @param mimeType      download content type
 * @param writer        produces the file
 */
public record ExportFormat(String id, String label, String description, LucideIcon icon, String fileExtension,
        String mimeType, ExportWriter writer) implements Serializable {

    public ExportFormat {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(icon, "icon must not be null");
        Objects.requireNonNull(fileExtension, "fileExtension must not be null");
        Objects.requireNonNull(mimeType, "mimeType must not be null");
        Objects.requireNonNull(writer, "writer must not be null");
    }

    /**
     * Creates a format.
     *
     * @return a new format
     */
    public static ExportFormat of(String id, String label, String description, LucideIcon icon,
            String fileExtension, String mimeType, ExportWriter writer) {
        return new ExportFormat(id, label, description, icon, fileExtension, mimeType, writer);
    }
}
