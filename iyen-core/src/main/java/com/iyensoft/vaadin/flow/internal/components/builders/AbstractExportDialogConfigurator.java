package com.iyensoft.vaadin.flow.internal.components.builders;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

import com.holonplatform.vaadin.flow.internal.components.builders.AbstractComponentConfigurator;
import com.iyensoft.vaadin.flow.components.ExportColumn;
import com.iyensoft.vaadin.flow.components.ExportDialog;
import com.iyensoft.vaadin.flow.components.ExportFormat;
import com.iyensoft.vaadin.flow.components.ExportOption;
import com.iyensoft.vaadin.flow.components.ExportRequest;
import com.iyensoft.vaadin.flow.components.builders.ExportDialogConfigurator;
import com.vaadin.flow.component.HasEnabled;
import com.vaadin.flow.component.HasSize;
import com.vaadin.flow.component.HasStyle;
import com.vaadin.flow.component.shared.HasTooltip;

/**
 * Base {@link ExportDialogConfigurator} implementation.
 *
 * @param <C> concrete configurator type
 */
public abstract class AbstractExportDialogConfigurator<C extends ExportDialogConfigurator<C>>
        extends AbstractComponentConfigurator<ExportDialog, C> implements ExportDialogConfigurator<C> {

    private boolean shouldAutoOpen = false;

    /**
     * Constructor.
     *
     * @param dialog the dialog to configure (not null)
     */
    public AbstractExportDialogConfigurator(ExportDialog dialog) {
        super(dialog);
    }

    @Override
    public C title(String title) {
        getComponent().setTitle(title);
        return getConfigurator();
    }

    @Override
    public C subtitle(String subtitle) {
        getComponent().setSubtitle(subtitle);
        return getConfigurator();
    }

    @Override
    public C format(ExportFormat format) {
        getComponent().addFormat(format);
        return getConfigurator();
    }

    @Override
    public C columns(List<ExportColumn> columns) {
        getComponent().setColumns(columns);
        return getConfigurator();
    }

    @Override
    public C dateRange(LocalDate from, LocalDate to) {
        getComponent().enableDateRange(from, to);
        return getConfigurator();
    }

    @Override
    public C applyFiltersRequired(boolean required) {
        getComponent().setApplyFiltersRequired(required);
        return getConfigurator();
    }

    @Override
    public C applyFiltersOption(ExportOption option) {
        getComponent().setApplyFiltersOption(option);
        return getConfigurator();
    }

    @Override
    public C scheduleOption(ExportOption option) {
        getComponent().setScheduleOption(option);
        return getConfigurator();
    }

    @Override
    public C fileName(String fileName) {
        getComponent().setFileName(fileName);
        return getConfigurator();
    }

    @Override
    public C estimatedSize(Function<ExportRequest, String> estimator) {
        getComponent().setSizeEstimator(estimator);
        return getConfigurator();
    }

    @Override
    public C onExport(Consumer<ExportRequest> callback) {
        getComponent().setExportCallback(callback);
        return getConfigurator();
    }

    @Override
    public C onCancel(Runnable callback) {
        getComponent().setCancelCallback(callback);
        return getConfigurator();
    }

    @Override
    public C autoOpen() {
        this.shouldAutoOpen = true;
        return getConfigurator();
    }

    /**
     * Returns {@code true} if {@link #autoOpen()} was called.
     *
     * @return whether to open right after build
     */
    protected boolean isShouldAutoOpen() {
        return shouldAutoOpen;
    }

    @Override
    protected Optional<HasSize> hasSize() {
        return Optional.empty();
    }

    @Override
    protected Optional<HasStyle> hasStyle() {
        return Optional.empty();
    }

    @Override
    protected Optional<HasEnabled> hasEnabled() {
        return Optional.empty();
    }

    @Override
    protected Optional<HasTooltip> hasTooltip() {
        return Optional.empty();
    }
}
