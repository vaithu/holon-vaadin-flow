package com.iyensoft.vaadin.flow.io.components;

import java.io.File;
import java.io.IOException;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.server.streams.UploadHandler;

import com.iyensoft.vaadin.flow.io.engine.BulkImportResult;
import com.iyensoft.vaadin.flow.io.engine.BulkImporter;
import com.iyensoft.vaadin.flow.io.engine.BulkProgress;
import com.iyensoft.vaadin.flow.io.format.TabularFormat;
import com.iyensoft.vaadin.flow.io.schema.ImportRowException;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * Dialog that walks the user through a bulk import: download the template, upload a file, watch it
 * being checked and saved, and — if anything is wrong — see exactly which row to fix and what a
 * correct value looks like.
 *
 * <h2>Where the work runs</h2>
 * <p>
 * The import runs on the upload request thread rather than a pool thread, so the datastore sees
 * the same Spring transaction manager, security context and request scope as the rest of the
 * application. Progress reaches the browser through {@link UI#access}, with polling switched on
 * for the duration so the dialog updates even when server push is not configured.
 * </p>
 *
 * @since 12.0.1
 */
public class BulkImportDialog extends Dialog {

	private static final long serialVersionUID = 1L;

	/** How often the browser asks for progress while the import runs, in milliseconds. */
	private static final int POLL_INTERVAL_MS = 500;

	private final ImportSchema schema;
	private final transient Supplier<BulkImporter> importerSupplier;
	private final transient Consumer<BulkImportResult> onFinished;

	private final Span statusLabel = new Span();
	private final ProgressBar progressBar = new ProgressBar();
	private final Div resultPanel = new Div();
	private final Upload upload;
	private final Button closeButton = new Button("Close");

	private int previousPollInterval = -1;

	/**
	 * Constructor.
	 *
	 * @param schema the schema describing the expected file
	 * @param importerSupplier supplies the importer; called once per upload so that a new
	 *        datastore-bound importer can be created per attempt
	 * @param onFinished called on the UI thread when an import finishes, successfully or not;
	 *        typically refreshes the listing. May be {@code null}
	 */
	public BulkImportDialog(ImportSchema schema, Supplier<BulkImporter> importerSupplier,
			Consumer<BulkImportResult> onFinished) {
		this.schema = Objects.requireNonNull(schema, "Import schema must not be null");
		this.importerSupplier = Objects.requireNonNull(importerSupplier, "Importer supplier must not be null");
		this.onFinished = onFinished;

		setHeaderTitle("Import " + schema.getEntityLabel() + " records");
		setWidth("46rem");
		setCloseOnOutsideClick(false);

		this.upload = buildUpload();

		final VerticalLayout content = new VerticalLayout();
		content.setPadding(false);
		content.setSpacing(true);
		content.add(buildIntro(), upload, buildProgressSection(), resultPanel);
		add(content);

		closeButton.addClickListener(e -> close());
		getFooter().add(closeButton);

		showIdleState();
	}

	// =========================================================================
	// Layout
	// =========================================================================

	private Div buildIntro() {
		final Div intro = new Div();
		intro.add(new Span("Upload a " + TabularFormat.supported().stream().map(TabularFormat::getDisplayName)
				.reduce((a, b) -> a + " or " + b).orElse("") + " file. "));
		intro.add(new Span("The import is all or nothing: if a single row is wrong, nothing is saved and "
				+ "you will be told exactly which row to correct."));

		final HorizontalLayout templates = new HorizontalLayout();
		templates.setPadding(false);
		templates.add(new Span("Not sure about the format?"));
		for (TabularFormat format : TabularFormat.supported()) {
			templates.add(BulkIoDownloads.templateLink(schema, format,
					"Download " + format.getDisplayName() + " template"));
		}
		intro.add(templates);
		// the same breakdown the template carries, shown here so the format can be checked without
		// downloading anything first
		intro.add(SchemaPreview.formatPanel(schema, "Show the required file format", true));
		return intro;
	}

	private Upload buildUpload() {
		final Upload component = new Upload(UploadHandler.toTempFile(this::handleUpload));
		component.setAcceptedFileTypes(TabularFormat.acceptedFileTypes());
		component.setMaxFiles(1);
		component.setDropAllowed(true);
		return component;
	}

	private Div buildProgressSection() {
		progressBar.setVisible(false);
		statusLabel.getStyle().set("font-size", "var(--lumo-font-size-s)");
		statusLabel.getStyle().set("color", "var(--lumo-secondary-text-color)");
		final Div section = new Div(progressBar, statusLabel);
		section.setWidthFull();
		return section;
	}

	// =========================================================================
	// Import lifecycle
	// =========================================================================

	/**
	 * Receives the uploaded file and runs the import. Called on the upload request thread, which
	 * does not hold the UI lock, so every UI change below goes through {@link UI#access}.
	 */
	private void handleUpload(com.vaadin.flow.server.streams.UploadMetadata metadata, File file) throws IOException {
		final UI ui = getUI().orElse(UI.getCurrent());
		if (ui == null) {
			throw new IOException("The import dialog is no longer attached to a UI.");
		}
		final TabularFormat format = TabularFormat.forFileName(metadata.fileName()).orElse(null);
		if (format == null) {
			ui.access(() -> showFailure(new ImportRowException(1,
					"'" + metadata.fileName() + "' is not a supported file type",
					"Upload a file ending in " + TabularFormat.acceptedFileTypes()
							+ ". Downloading the import template is the easiest way to start.",
					null)));
			return;
		}

		ui.access(this::showRunningState);
		try {
			final BulkImportResult result = importerSupplier.get().importFrom(file.toPath(), format,
					progress -> ui.access(() -> showProgress(progress)));
			ui.access(() -> finish(result));
		} finally {
			deleteQuietly(file);
		}
	}

	private void showIdleState() {
		progressBar.setVisible(false);
		statusLabel.setText("");
		resultPanel.removeAll();
		upload.setVisible(true);
		closeButton.setText("Close");
	}

	private void showRunningState() {
		resultPanel.removeAll();
		upload.setVisible(false);
		progressBar.setVisible(true);
		progressBar.setIndeterminate(true);
		statusLabel.setText("Starting…");
		setCloseOnEsc(false);
		startPolling();
	}

	private void showProgress(BulkProgress progress) {
		progressBar.setVisible(true);
		if (progress.isDeterminate()) {
			progressBar.setIndeterminate(false);
			progressBar.setMin(0);
			progressBar.setMax(1);
			progressBar.setValue(progress.ratio());
		} else {
			progressBar.setIndeterminate(true);
		}
		statusLabel.setText(progress.message());
	}

	private void finish(BulkImportResult result) {
		stopPolling();
		setCloseOnEsc(true);
		progressBar.setVisible(false);
		if (result.succeeded()) {
			showSuccess(result);
		} else {
			result.getFailure().ifPresent(this::showFailure);
		}
		if (onFinished != null) {
			onFinished.accept(result);
		}
	}

	private void showSuccess(BulkImportResult result) {
		statusLabel.setText("");
		resultPanel.removeAll();
		final Div panel = buildPanel("var(--lumo-success-color-10pct)", "var(--lumo-success-text-color)");
		panel.add(title("Imported " + result.getRowsWritten() + " " + schema.getEntityLabel() + " record(s)."));
		panel.add(detail("Read " + result.getRowsRead() + " row(s) in " + result.getBatches() + " batch(es), in "
				+ result.getDuration().toMillis() + " ms."));
		resultPanel.add(panel);
		Notification.show("Import complete", 3000, Notification.Position.BOTTOM_START)
				.addThemeVariants(NotificationVariant.LUMO_SUCCESS);
		closeButton.setText("Done");
	}

	private void showFailure(ImportRowException failure) {
		stopPolling();
		setCloseOnEsc(true);
		progressBar.setVisible(false);
		statusLabel.setText("");
		upload.setVisible(true);
		resultPanel.removeAll();

		final Div panel = buildPanel("var(--lumo-error-color-10pct)", "var(--lumo-error-text-color)");
		panel.add(title("Nothing was imported."));
		panel.add(detail("Every change was undone, so your data is exactly as it was before. "
				+ "Correct the row below and upload the file again."));
		panel.add(labelled("Row", String.valueOf(failure.getRowNumber())));
		failure.getColumnHeader().ifPresent(header -> panel.add(labelled("Column", header)));
		failure.getRawValue().filter(value -> !value.isBlank())
				.ifPresent(value -> panel.add(labelled("Value found", value)));
		panel.add(labelled("Problem", failure.getProblem()));
		final String howToFix = failure.getHowToFix();
		if (!howToFix.isEmpty()) {
			panel.add(labelled("How to fix it", howToFix));
		}

		final HorizontalLayout actions = new HorizontalLayout();
		actions.setPadding(false);
		for (TabularFormat format : TabularFormat.supported()) {
			actions.add(BulkIoDownloads.templateLink(schema, format, "Download " + format.getDisplayName()
					+ " template"));
		}
		panel.add(actions);
		resultPanel.add(panel);
		closeButton.setText("Close");
	}

	// =========================================================================
	// Polling: keeps the dialog live without requiring server push
	// =========================================================================

	private void startPolling() {
		getUI().ifPresent(ui -> {
			if (previousPollInterval < 0) {
				previousPollInterval = ui.getPollInterval();
			}
			ui.setPollInterval(POLL_INTERVAL_MS);
		});
	}

	private void stopPolling() {
		getUI().ifPresent(ui -> {
			if (previousPollInterval >= 0) {
				ui.setPollInterval(previousPollInterval);
				previousPollInterval = -1;
			} else {
				ui.setPollInterval(-1);
			}
		});
	}

	// =========================================================================
	// Small presentation helpers
	// =========================================================================

	private static Div buildPanel(String background, String textColor) {
		final Div panel = new Div();
		panel.getStyle().set("background", background);
		panel.getStyle().set("color", textColor);
		panel.getStyle().set("padding", "var(--lumo-space-m)");
		panel.getStyle().set("border-radius", "var(--lumo-border-radius-m)");
		panel.setWidthFull();
		return panel;
	}

	private static Div title(String text) {
		final Div div = new Div(new Span(text));
		div.getStyle().set("font-weight", "600");
		div.getStyle().set("margin-bottom", "var(--lumo-space-xs)");
		return div;
	}

	private static Div detail(String text) {
		final Div div = new Div(new Span(text));
		div.getStyle().set("font-size", "var(--lumo-font-size-s)");
		div.getStyle().set("margin-bottom", "var(--lumo-space-s)");
		return div;
	}

	private static Div labelled(String label, String value) {
		final Div div = new Div();
		final Span name = new Span(label + ": ");
		name.getStyle().set("font-weight", "600");
		div.add(name, new Span(value));
		div.getStyle().set("font-size", "var(--lumo-font-size-s)");
		return div;
	}

	private static void deleteQuietly(File file) {
		try {
			java.nio.file.Files.deleteIfExists(file.toPath());
		} catch (IOException ignored) {
			// a leftover temp file is harmless; the OS cleans it up
			file.deleteOnExit();
		}
	}

}
