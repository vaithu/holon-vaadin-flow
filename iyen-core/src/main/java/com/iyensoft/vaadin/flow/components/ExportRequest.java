package com.iyensoft.vaadin.flow.components;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

/**
 * What the user chose in the {@link ExportDialog}. Sections the application did not enable are
 * {@code null} (date range) or {@code false} (switches).
 *
 * @param format       the chosen format
 * @param columns      the ticked columns, in dialog order
 * @param from         range start, or null
 * @param to           range end, or null
 * @param applyFilters state of the "apply filters" switch
 * @param scheduled    state of the "schedule" switch
 */
public record ExportRequest(ExportFormat format, List<ExportColumn> columns, LocalDate from, LocalDate to,
        boolean applyFilters, boolean scheduled) implements Serializable {
}
