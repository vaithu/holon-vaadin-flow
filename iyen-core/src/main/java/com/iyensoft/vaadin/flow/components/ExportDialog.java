package com.iyensoft.vaadin.flow.components;

import java.io.Serial;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

import com.holonplatform.vaadin.flow.components.Input;
import com.holonplatform.vaadin.flow.i18n.LocalizationProvider;
import com.iyensoft.vaadin.flow.components.builders.ExportDialogBuilder;
import com.iyensoft.vaadin.flow.components.utils.UIUtils;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.server.StreamResource;

/**
 * Generic "export data" dialog: format cards, optional date range, a column checklist,
 * optional on/off switches, an estimated size and the Export button.
 *
 * <p>The dialog knows no entity. The application declares the formats (each with its
 * {@link ExportWriter}), the columns and the optional sections; the dialog collects the user's choices
 * into an {@link ExportRequest} and triggers the browser download.</p>
 *
 * <pre>{@code
 * ExportDialog.builder()
 *     .title("Export transactions")
 *     .subtitle("51,712 payments")
 *     .format(ExportFormat.of("csv", "CSV", "Best for spreadsheets", VaadinIcon.TABLE, "csv", "text/csv", writer))
 *     .columns(List.of(ExportColumn.of("customer", "Customer"), ExportColumn.of("email", "Email")))
 *     .dateRange(from, to)
 *     .applyFiltersOption(ExportOption.of("Apply current filters", "No filters active", true))
 *     .scheduleOption(ExportOption.of("Email every Monday", "Next send Mon, 8:00 AM", false))
 *     .estimatedSize(request -> "18.4 MB")
 *     .onExport(request -> scheduler.schedule(request))
 *     .build()
 *     .open();
 * }</pre>
 *
 * <p>Styling lives in {@code export-dialog.css}.</p>
 *
 * @see ExportDialogBuilder
 */
@StyleSheet("context://h-dialog.css")
@StyleSheet("context://export-dialog.css")
public class ExportDialog extends Dialog {

    @Serial
    private static final long serialVersionUID = 1L;

    private final H3 titleHeading;
    private final Span subtitleSpan = new Span();
    private final Div body = new Div();
    private final Span sizeSpan = new Span();
    private final Button cancelBtn;
    private final Button exportBtn;
    private final Anchor downloadAnchor = new Anchor();

    private final List<ExportFormat> formats = new ArrayList<>();
    private final List<ExportColumn> columns = new ArrayList<>();
    private final Map<ExportFormat, Div> formatCards = new LinkedHashMap<>();
    private final Map<ExportColumn, Input<Boolean>> columnInputs = new LinkedHashMap<>();

    private ExportFormat selectedFormat;
    private boolean dateRangeEnabled;
    private LocalDate defaultFrom;
    private LocalDate defaultTo;
    private ExportOption applyFiltersOption;
    private ExportOption scheduleOption;
    private String fileName = "export";
    private Function<ExportRequest, String> sizeEstimator;
    private Consumer<ExportRequest> exportCallback;
    private Runnable cancelCallback;

    private Input<LocalDate> fromInput;
    private Input<LocalDate> toInput;
    private Input<Boolean> applyFiltersInput;
    private boolean applyFiltersRequired;
    private Input<Boolean> scheduleInput;
    private Span columnCount;
    private Button selectAllBtn;

    /**
     * Creates an empty dialog; configure it through {@link #builder()}.
     */
    public ExportDialog() {
        getElement().getThemeList().add("h-dialog");
        getElement().getThemeList().add("export-dialog");
        setDraggable(false);
        setResizable(false);
        setCloseOnEsc(true);
        setCloseOnOutsideClick(false);

        titleHeading = Components.h3()
                .text(LocalizationProvider.localize("Export data", "export_dialog.title"))
                .styleName("h-dialog__title").build();
        subtitleSpan.addClassName("h-dialog__description");
        subtitleSpan.setVisible(false);

        Div headerText = Components.div().add(titleHeading, subtitleSpan).styleName("h-dialog__header-text").build();
        Button closeBtn = UIUtils.Buttons.createCloseButton();
        closeBtn.addClickListener(e -> handleCancel());
        getHeader().add(headerText, closeBtn);

        body.addClassName("exp");
        add(body);

        sizeSpan.addClassName("exp__size");
        cancelBtn = Components.button()
                .text(LocalizationProvider.localize("Cancel", "export_dialog.cancel_btn"))
                .styleName("h-dialog__cancel-btn")
                .link()
                .withClickListener(e -> handleCancel())
                .build();
        exportBtn = Components.button()
                .icon(VaadinIcon.DOWNLOAD_ALT)
                .styleName("h-dialog__action-btn")
                .primary()
                .withClickListener(e -> handleExport())
                .build();
        getFooter().add(sizeSpan, cancelBtn, exportBtn);

        downloadAnchor.getElement().setAttribute("download", true);
        downloadAnchor.addClassName("exp__download");

        addDialogCloseActionListener(e -> handleCancel());
    }

    /**
     * Returns a new fluent builder.
     *
     * @return a new builder
     */
    public static ExportDialogBuilder builder() {
        return ExportDialogBuilder.create();
    }

    // ── Configuration ────────────────────────────────────────────────────────

    /**
     * Sets the header title.
     *
     * @param title the title (not null)
     */
    public void setTitle(String title) {
        titleHeading.setText(Objects.requireNonNull(title, "title must not be null"));
    }

    /**
     * Sets the line shown under the title.
     *
     * @param subtitle the text; null or blank hides the line
     */
    public void setSubtitle(String subtitle) {
        subtitleSpan.setText(subtitle == null ? "" : subtitle);
        subtitleSpan.setVisible(subtitle != null && !subtitle.isBlank());
    }

    /**
     * Adds a format card. The first added format is selected by default.
     *
     * @param format the format (not null)
     */
    public void addFormat(ExportFormat format) {
        formats.add(Objects.requireNonNull(format, "format must not be null"));
        if (selectedFormat == null) {
            selectedFormat = format;
        }
    }

    /**
     * Sets the column checklist.
     *
     * @param columns the columns (not null)
     */
    public void setColumns(List<ExportColumn> columns) {
        this.columns.clear();
        this.columns.addAll(Objects.requireNonNull(columns, "columns must not be null"));
    }

    /**
     * Shows the date range section.
     *
     * @param from initial start, may be null
     * @param to   initial end, may be null
     */
    public void enableDateRange(LocalDate from, LocalDate to) {
        this.dateRangeEnabled = true;
        this.defaultFrom = from;
        this.defaultTo = to;
    }

    /**
     * Shows the "apply filters" switch.
     *
     * @param option the switch declaration (not null)
     */
    public void setApplyFiltersOption(ExportOption option) {
        this.applyFiltersOption = Objects.requireNonNull(option, "option must not be null");
    }

    /**
     * Requires the "apply filters" switch to be on before the export is allowed, e.g. to make the user confirm that\r\n     * all records are exported when no filter is set.
     *
     * @param required true to disable Export while the switch is off
     */
    public void setApplyFiltersRequired(boolean required) {
        this.applyFiltersRequired = required;
    }

    /**
     * Shows the "schedule" switch.
     *
     * @param option the switch declaration (not null)
     */
    public void setScheduleOption(ExportOption option) {
        this.scheduleOption = Objects.requireNonNull(option, "option must not be null");
    }

    /**
     * Sets the file name without extension. Default: {@code "export"}.
     *
     * @param fileName the name (not null)
     */
    public void setFileName(String fileName) {
        this.fileName = Objects.requireNonNull(fileName, "fileName must not be null");
    }

    /**
     * Sets the callback that returns the "Estimated size" text for the current choices; it is
     * re-evaluated whenever a choice changes. Without it the size line is hidden.
     *
     * @param estimator the callback; may be null
     */
    public void setSizeEstimator(Function<ExportRequest, String> estimator) {
        this.sizeEstimator = estimator;
    }

    /**
     * Sets the callback invoked when the user confirms, before the download starts.
     *
     * @param callback the callback; may be null
     */
    public void setExportCallback(Consumer<ExportRequest> callback) {
        this.exportCallback = callback;
    }

    /**
     * Sets the callback invoked when the dialog is cancelled or closed without exporting.
     *
     * @param callback the callback; may be null
     */
    public void setCancelCallback(Runnable callback) {
        this.cancelCallback = callback;
    }

    // ── Lifecycle ────────────────────────────────────────────────────────────

    @Override
    public void open() {
        if (formats.isEmpty()) {
            throw new IllegalStateException("ExportDialog requires at least one format");
        }
        render();
        super.open();
    }

    private void handleCancel() {
        close();
        if (cancelCallback != null) {
            cancelCallback.run();
        }
    }

    private void handleExport() {
        ExportRequest request = currentRequest();
        if (!columns.isEmpty() && request.columns().isEmpty()) {
            return;
        }
        if (exportCallback != null) {
            exportCallback.accept(request);
        }
        download(request);
        close();
    }

    // The anchor lives on the UI, not the dialog: closing the dialog detaches it and would unregister
    // the stream before the browser has requested it.
    private void download(ExportRequest request) {
        ExportFormat format = request.format();
        StreamResource resource = new StreamResource(fileName + "." + format.fileExtension(),
                (stream, session) -> format.writer().write(request, stream));
        resource.setContentType(format.mimeType());
        downloadAnchor.setHref(resource);
        UI ui = UI.getCurrent();
        if (ui != null) {
            if (downloadAnchor.getParent().isEmpty()) {
                ui.add(downloadAnchor);
            }
            downloadAnchor.getElement().executeJs("this.click()");
        }
    }

    // ── Rendering ────────────────────────────────────────────────────────────

    private void render() {
        body.removeAll();
        formatCards.clear();
        columnInputs.clear();
        fromInput = null;
        toInput = null;
        applyFiltersInput = null;
        scheduleInput = null;

        body.add(section("export_dialog.format", "Format", buildFormatCards()));

        if (dateRangeEnabled) {
            fromInput = Components.input.localDate()
                    .label("From", "export_dialog.from").build();
            toInput = Components.input.localDate()
                    .label("To", "export_dialog.to").build();
            fromInput.setValue(defaultFrom);
            toInput.setValue(defaultTo);
            fromInput.addValueChangeListener(e -> refreshState());
            toInput.addValueChangeListener(e -> refreshState());
            body.add(section("export_dialog.date_range", "Date range",
                    Components.div().styleName("exp__range")
                            .add(fromInput.getComponent(), toInput.getComponent()).build()));
        }

        if (!columns.isEmpty()) {
            body.add(buildColumns());
        }
        if (applyFiltersOption != null) {
            applyFiltersInput = switchInput(applyFiltersOption);
            applyFiltersInput.addValueChangeListener(e -> refreshState());
            body.add(switchRow(applyFiltersOption, applyFiltersInput));
        }
        if (scheduleOption != null) {
            scheduleInput = switchInput(scheduleOption);
            body.add(switchRow(scheduleOption, scheduleInput));
        }

        refreshState();
    }

    private Div section(String code, String caption, com.vaadin.flow.component.Component content) {
        Span label = Components.span().text(LocalizationProvider.localize(caption, code))
                .styleName("exp__label").build();
        return Components.div().styleName("exp__section").add(label, content).build();
    }

    private Div buildFormatCards() {
        Div group = Components.div().styleName("exp__formats").build();
        group.getElement().setAttribute("role", "radiogroup");
        for (ExportFormat format : formats) {
            Div card = new Div();
            card.addClassName("exp__format");
            card.getElement().setAttribute("role", "radio");
            card.getElement().setAttribute("tabindex", "0");

            Div icon = new Div(format.icon().create());
            icon.addClassName("exp__format-icon");
            Span radio = new Span();
            radio.addClassName("exp__format-radio");
            Div top = new Div(icon, radio);
            top.addClassName("exp__format-top");

            Span name = new Span(format.label());
            name.addClassName("exp__format-name");
            card.add(top, name);
            if (format.description() != null) {
                Span desc = new Span(format.description());
                desc.addClassName("exp__format-desc");
                card.add(desc);
            }

            card.addClickListener(e -> selectFormat(format));
            card.getElement().addEventListener("keydown", e -> selectFormat(format))
                    .setFilter("event.key === 'Enter' || event.key === ' '");
            formatCards.put(format, card);
            group.add(card);
        }
        return group;
    }

    private void selectFormat(ExportFormat format) {
        selectedFormat = format;
        refreshState();
    }

    private Div buildColumns() {
        selectAllBtn = Components.button().styleName("exp__select-all").link()
                .withClickListener(e -> toggleAllColumns()).build();
        columnCount = Components.span().styleName("exp__column-count").build();
        Span label = Components.span().text(LocalizationProvider.localize("Columns", "export_dialog.columns"))
                .styleName("exp__label").build();
        Div header = Components.div().styleName("exp__columns-header").add(label, columnCount, selectAllBtn).build();

        Div grid = Components.div().styleName("exp__columns").build();
        for (ExportColumn column : columns) {
            Input<Boolean> check = Components.input.boolean_().label(column.label()).build();
            check.setValue(column.selected());
            check.addValueChangeListener(e -> refreshState());
            columnInputs.put(column, check);
            grid.add(check.getComponent());
        }
        return Components.div().styleName("exp__section").add(header, grid).build();
    }

    private void toggleAllColumns() {
        boolean selectAll = selectedColumns().size() < columns.size();
        columnInputs.values().forEach(input -> input.setValue(selectAll));
    }

    private static Input<Boolean> switchInput(ExportOption option) {
        Input<Boolean> input = Input.switch_().build();
        input.setValue(option.value());
        return input;
    }

    private Div switchRow(ExportOption option, Input<Boolean> input) {
        Div text = Components.div().styleName("exp__switch-text")
                .add(Components.span().text(option.label()).styleName("exp__switch-label").build()).build();
        if (option.description() != null) {
            text.add(Components.span().text(option.description()).styleName("exp__switch-desc").build());
        }
        return Components.div().styleName("exp__switch").add(input.getComponent(), text).build();
    }

    // ── State ────────────────────────────────────────────────────────────────

    private List<ExportColumn> selectedColumns() {
        List<ExportColumn> selected = new ArrayList<>();
        columnInputs.forEach((column, input) -> {
            if (Boolean.TRUE.equals(input.getValue())) {
                selected.add(column);
            }
        });
        return selected;
    }

    private ExportRequest currentRequest() {
        return new ExportRequest(selectedFormat, selectedColumns(),
                fromInput == null ? null : fromInput.getValue(),
                toInput == null ? null : toInput.getValue(),
                applyFiltersInput != null && Boolean.TRUE.equals(applyFiltersInput.getValue()),
                scheduleInput != null && Boolean.TRUE.equals(scheduleInput.getValue()));
    }

    private void refreshState() {
        formatCards.forEach((format, card) -> {
            boolean on = format.equals(selectedFormat);
            card.getClassNames().set("exp__format--selected", on);
            card.getElement().setAttribute("aria-checked", String.valueOf(on));
        });

        if (columnCount != null) {
            int selected = selectedColumns().size();
            columnCount.setText(LocalizationProvider.localize("{0} of {1} selected", "export_dialog.column_count")
                    .replace("{0}", String.valueOf(selected)).replace("{1}", String.valueOf(columns.size())));
            selectAllBtn.setText(selected < columns.size()
                    ? LocalizationProvider.localize("Select all", "export_dialog.select_all")
                    : LocalizationProvider.localize("Clear all", "export_dialog.clear_all"));
        }

        exportBtn.setText(LocalizationProvider.localize("Export {0}", "export_dialog.export_btn")
                .replace("{0}", selectedFormat.label()));
        exportBtn.setEnabled((columns.isEmpty() || !selectedColumns().isEmpty())
                && !(applyFiltersRequired && applyFiltersInput != null && !Boolean.TRUE.equals(applyFiltersInput.getValue())));

        String size = sizeEstimator == null ? null : sizeEstimator.apply(currentRequest());
        sizeSpan.setVisible(size != null && !size.isBlank());
        sizeSpan.setText(size == null ? ""
                : LocalizationProvider.localize("Estimated size {0}", "export_dialog.size").replace("{0}", size));
    }
}
