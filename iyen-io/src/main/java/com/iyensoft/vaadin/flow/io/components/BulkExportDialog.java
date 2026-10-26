package com.iyensoft.vaadin.flow.io.components;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;

import com.iyensoft.vaadin.flow.io.engine.BulkExporter;
import com.iyensoft.vaadin.flow.io.engine.BulkProgress;
import com.iyensoft.vaadin.flow.io.format.TabularFormat;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * Dialog that exports records to a CSV or XLSX file.
 *
 * <h2>Where the work runs</h2>
 * <p>
 * The export is produced inside the browser's download request, so it runs on a real request
 * thread with the application's usual transaction, security and request scope, and the file is
 * streamed batch by batch rather than assembled in memory. Progress is pushed back into the dialog
 * from that same thread through {@link UI#access}, with polling enabled for the duration so it
 * works without server push.
 * </p>
 *
 * <h2>Round-tripping</h2>
 * <p>
 * The exported file carries the same guidance block as the import template and uses the formats
 * the importer parses, so an export can be edited and imported straight back.
 * </p>
 *
 * @since 12.0.1
 */
public class BulkExportDialog extends Dialog {

	private static final long serialVersionUID = 1L;

	private static final int POLL_INTERVAL_MS = 500;

	private final ImportSchema schema;
	private final transient Supplier<BulkExporter> exporterSupplier;

	private final RadioButtonGroup<TabularFormat> formatChoice = new RadioButtonGroup<>();
	private final Span formatDescription = new Span();
	private final Span fileNameLabel = new Span();
	private final ProgressBar progressBar = new ProgressBar();
	private final Span statusLabel = new Span();
	private final Div actionSlot = new Div();

	private int previousPollInterval = -1;

	/**
	 * Constructor.
	 *
	 * @param schema the schema defining the exported columns
	 * @param exporterSupplier supplies the exporter; called once per download so the row source
	 *        reflects the listing's current filter and selection
	 */
	public BulkExportDialog(ImportSchema schema, Supplier<BulkExporter> exporterSupplier) {
		this.schema = Objects.requireNonNull(schema, "Import schema must not be null");
		this.exporterSupplier = Objects.requireNonNull(exporterSupplier, "Exporter supplier must not be null");

		setHeaderTitle("Export " + schema.getEntityLabel() + " records");
		setWidth("42rem");

		formatChoice.setLabel("File format");
		formatChoice.setItems(TabularFormat.supported());
		formatChoice.setItemLabelGenerator(TabularFormat::getDisplayName);
		formatChoice.setValue(TabularFormat.supported().get(0));
		formatChoice.addValueChangeListener(e -> rebuildAction());

		formatDescription.getStyle().set("font-size", "var(--lumo-font-size-s)");
		formatDescription.getStyle().set("color", "var(--lumo-secondary-text-color)");
		fileNameLabel.getStyle().set("font-size", "var(--lumo-font-size-s)");

		progressBar.setVisible(false);
		statusLabel.getStyle().set("font-size", "var(--lumo-font-size-s)");
		statusLabel.getStyle().set("color", "var(--lumo-secondary-text-color)");

		final VerticalLayout content = new VerticalLayout();
		content.setPadding(false);
		content.add(SchemaPreview.rules(List.of(
				"Every record matching the current filter is exported, not just the page you can see.",
				"Values are written in the same format the importer expects, so you can edit this file "
						+ "and import it straight back.",
				"The file also carries the column instructions, so whoever receives it knows how to fill it in.")),
				formatChoice, formatDescription,
				SchemaPreview.formatPanel(schema, "Show the exact format of the exported file", false),
				fileNameLabel, actionSlot, progressBar, statusLabel);
		add(content);

		final Button close = new Button("Close", e -> close());
		getFooter().add(close);

		rebuildAction();
	}

	private void rebuildAction() {
		actionSlot.removeAll();
		final TabularFormat format = formatChoice.getValue();
		if (format == null) {
			formatDescription.setText("");
			fileNameLabel.setText("");
			return;
		}
		formatDescription.setText(format.getDescription());
		fileNameLabel.setText("You will get: " + BulkExporter.fileName(schema, format));
		actionSlot.add(buildDownloadLink(format));
	}

	/**
	 * Build the download link. The export itself happens inside the download request, streaming
	 * each batch straight to the response.
	 */
	private Anchor buildDownloadLink(TabularFormat format) {
		final String fileName = BulkExporter.fileName(schema, format);
		final UI ui = UI.getCurrent();

		final DownloadHandler handler = DownloadHandler.fromInputStream(event -> {
			// spooled to a temp file rather than memory so that exporting a large table does not
			// depend on heap, and so the response can declare an accurate content length
			final Path spool = Files.createTempFile("bulk-export-", "." + format.getFileExtension());
			try (OutputStream out = Files.newOutputStream(spool)) {
				exporterSupplier.get().exportTo(out, format, progress -> report(ui, progress));
			} catch (IOException | RuntimeException e) {
				Files.deleteIfExists(spool);
				throw e;
			}
			return new DownloadResponse(Files.newInputStream(spool, StandardOpenOption.DELETE_ON_CLOSE), fileName,
					format.getContentType(), Files.size(spool));
		}, fileName);

		final Anchor anchor = new Anchor(handler, "");
		anchor.getElement().setAttribute("download", true);
		anchor.getStyle().set("text-decoration", "none");
		final Button button = new Button("Export to " + format.getDisplayName());
		button.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
		anchor.add(button);
		// the browser navigates to the href directly, so the only hook for starting the progress
		// display is the DOM click itself
		anchor.getElement().addEventListener("click", e -> startProgress());
		return anchor;
	}

	private void startProgress() {
		progressBar.setVisible(true);
		progressBar.setIndeterminate(true);
		statusLabel.setText("Preparing your file…");
		startPolling();
	}

	private void report(UI ui, BulkProgress progress) {
		if (ui == null) {
			return;
		}
		ui.access(() -> {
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
			if (progress.phase() == BulkProgress.Phase.DONE) {
				progressBar.setVisible(false);
				stopPolling();
			}
		});
	}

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
			ui.setPollInterval(previousPollInterval >= 0 ? previousPollInterval : -1);
			previousPollInterval = -1;
		});
	}

}
