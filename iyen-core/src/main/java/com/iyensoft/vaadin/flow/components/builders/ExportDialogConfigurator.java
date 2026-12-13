package com.iyensoft.vaadin.flow.components.builders;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import com.holonplatform.vaadin.flow.components.builders.ComponentConfigurator;
import com.iyensoft.vaadin.flow.components.ExportColumn;
import com.iyensoft.vaadin.flow.components.ExportDialog;
import com.iyensoft.vaadin.flow.components.ExportFormat;
import com.iyensoft.vaadin.flow.components.ExportOption;
import com.iyensoft.vaadin.flow.components.ExportRequest;
import com.iyensoft.vaadin.flow.internal.components.builders.DefaultExportDialogConfigurator;

/**
 * Fluent configurator for {@link ExportDialog}.
 *
 * @param <C> the concrete configurator type for fluent chaining
 *
 * @see ExportDialogBuilder
 */
public interface ExportDialogConfigurator<C extends ExportDialogConfigurator<C>> extends ComponentConfigurator<C> {

    /**
     * Sets the header title. Default: "Export data".
     *
     * @param title the title (not null)
     * @return this configurator
     */
    C title(String title);

    /**
     * Sets the line under the title, e.g. "51,712 payments".
     *
     * @param subtitle the text
     * @return this configurator
     */
    C subtitle(String subtitle);

    /**
     * Adds a format card; the first one added is selected initially.
     *
     * @param format the format (not null)
     * @return this configurator
     */
    C format(ExportFormat format);

    /**
     * Sets the column checklist.
     *
     * @param columns the columns (not null)
     * @return this configurator
     */
    C columns(List<ExportColumn> columns);

    /**
     * Shows the date range section.
     *
     * @param from initial start, may be null
     * @param to   initial end, may be null
     * @return this configurator
     */
    C dateRange(LocalDate from, LocalDate to);

    /**
     * Shows the "apply current filters" switch.
     *
     * @param option label, description and initial state (not null)
     * @return this configurator
     */
    C applyFiltersOption(ExportOption option);

    /**
     * Disables Export while the "apply filters" switch is off.
     *
     * @param required true to require the switch
     * @return this configurator
     */
    C applyFiltersRequired(boolean required);

    /**
     * Shows the "schedule" switch (for example "Email every Monday"). The dialog only reports its state
     * in the {@link ExportRequest}; the application schedules.
     *
     * @param option label, description and initial state (not null)
     * @return this configurator
     */
    C scheduleOption(ExportOption option);

    /**
     * Sets the downloaded file name without extension. Default: "export".
     *
     * @param fileName the name (not null)
     * @return this configurator
     */
    C fileName(String fileName);

    /**
     * Sets the callback returning the "Estimated size" text for the current choices.
     *
     * @param estimator the callback (not null)
     * @return this configurator
     */
    C estimatedSize(Function<ExportRequest, String> estimator);

    /**
     * Registers the callback invoked on confirm, before the download starts.
     *
     * @param callback the callback (not null)
     * @return this configurator
     */
    C onExport(Consumer<ExportRequest> callback);

    /**
     * Registers the callback invoked when the dialog is cancelled or closed.
     *
     * @param callback the callback (not null)
     * @return this configurator
     */
    C onCancel(Runnable callback);

    /**
     * Opens the dialog right after {@code build()}.
     *
     * @return this configurator
     */
    C autoOpen();

    /**
     * Returns a fluent configurator for an existing {@link ExportDialog}.
     *
     * @param dialog the dialog to configure (not null)
     * @return a new {@link BaseExportDialogConfigurator}
     */
    static BaseExportDialogConfigurator configure(ExportDialog dialog) {
        return new DefaultExportDialogConfigurator(dialog);
    }

    /**
     * Non-generic base configurator.
     */
    interface BaseExportDialogConfigurator extends ExportDialogConfigurator<BaseExportDialogConfigurator> {
    }
}
