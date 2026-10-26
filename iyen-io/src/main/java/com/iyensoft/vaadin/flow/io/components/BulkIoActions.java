package com.iyensoft.vaadin.flow.io.components;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;

import com.iyensoft.vaadin.flow.components.GridToolbar;
import com.iyensoft.vaadin.flow.io.engine.BulkExporter;
import com.iyensoft.vaadin.flow.io.engine.BulkImportResult;
import com.iyensoft.vaadin.flow.io.engine.BulkImporter;
import com.iyensoft.vaadin.flow.io.engine.ImportTemplate;
import com.iyensoft.vaadin.flow.io.format.TabularFormat;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * Adds the three bulk data options to a {@link GridToolbar}: import a file, export to a file, and
 * download the import template.
 *
 * <p>
 * The template option is deliberately a peer of import and export rather than buried inside the
 * import dialog, because a customer usually needs to know the expected format before they have any
 * file to upload.
 * </p>
 *
 * <p>
 * Typical use:
 * </p>
 *
 * <pre>{@code
 * BulkIoActions.builder(toolbar, schema)
 *         .importer(() -> BulkImporter.builder(datastore, schema).build())
 *         .exporter(() -> BulkExporter.builder(schema, RowSource.query(datastore, schema, currentFilter(), BY_ID))
 *                 .build())
 *         .onImported(result -> listing.refresh())
 *         .install();
 * }</pre>
 *
 * @since 12.0.1
 */
public final class BulkIoActions {

	private BulkIoActions() {
	}

	/**
	 * Start configuring the bulk options for a toolbar.
	 *
	 * @param toolbar the toolbar to add the options to
	 * @param schema the schema shared by import, export and the template
	 * @return a new builder
	 */
	public static Builder builder(GridToolbar toolbar, ImportSchema schema) {
		return new Builder(toolbar, schema);
	}

	/**
	 * Open the import dialog directly, without going through the toolbar.
	 *
	 * @param schema the schema describing the expected file
	 * @param importerSupplier supplies the importer, once per upload
	 * @param onImported called when an import finishes; may be {@code null}
	 * @return the opened dialog
	 */
	public static BulkImportDialog openImportDialog(ImportSchema schema, Supplier<BulkImporter> importerSupplier,
			Consumer<BulkImportResult> onImported) {
		final BulkImportDialog dialog = new BulkImportDialog(schema, importerSupplier, onImported);
		dialog.open();
		return dialog;
	}

	/**
	 * Open the export dialog directly, without going through the toolbar.
	 *
	 * @param schema the schema defining the exported columns
	 * @param exporterSupplier supplies the exporter, once per download
	 * @return the opened dialog
	 */
	public static BulkExportDialog openExportDialog(ImportSchema schema, Supplier<BulkExporter> exporterSupplier) {
		final BulkExportDialog dialog = new BulkExportDialog(schema, exporterSupplier);
		dialog.open();
		return dialog;
	}

	/**
	 * Trigger a template download immediately, without showing a dialog.
	 *
	 * @param schema the schema to describe
	 * @param format the template format
	 */
	public static void downloadTemplate(ImportSchema schema, TabularFormat format) {
		final UI ui = UI.getCurrent();
		if (ui == null) {
			throw new IllegalStateException("A template download must be triggered from a UI thread");
		}
		final String fileName = ImportTemplate.fileName(schema, format);
		final DownloadHandler handler = DownloadHandler.fromInputStream(event -> {
			final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
			ImportTemplate.write(schema, format, buffer);
			final byte[] bytes = buffer.toByteArray();
			return new DownloadResponse(new ByteArrayInputStream(bytes), fileName, format.getContentType(),
					bytes.length);
		}, fileName);
		// a download handler is only routable once bound to an attached element, so a hidden
		// anchor is added, clicked and then removed
		final Anchor anchor = new Anchor(handler, "");
		anchor.getElement().setAttribute("download", true);
		anchor.getStyle().set("display", "none");
		ui.add(anchor);
		anchor.getElement().executeJs("this.click(); setTimeout(() => this.remove(), 2000);");
	}

	// =========================================================================
	// Builder
	// =========================================================================

	/**
	 * Builder that installs the bulk options on a toolbar.
	 */
	public static final class Builder {

		private final GridToolbar toolbar;
		private final ImportSchema schema;
		private Supplier<BulkImporter> importerSupplier;
		private Supplier<BulkExporter> exporterSupplier;
		private Consumer<BulkImportResult> onImported;
		private String importLabel;
		private String exportLabel;
		private String templateLabel;

		private Builder(GridToolbar toolbar, ImportSchema schema) {
			this.toolbar = Objects.requireNonNull(toolbar, "Toolbar must not be null");
			this.schema = Objects.requireNonNull(schema, "Import schema must not be null");
			this.importLabel = "Import " + schema.getEntityLabel() + "s…";
			this.exportLabel = "Export " + schema.getEntityLabel() + "s…";
			this.templateLabel = "Download import template";
		}

		/**
		 * Supply the importer. Called once per upload, so the supplier can capture a
		 * request-scoped datastore. Omitting this omits the import option.
		 *
		 * @param importerSupplier the importer supplier
		 * @return this builder
		 */
		public Builder importer(Supplier<BulkImporter> importerSupplier) {
			this.importerSupplier = importerSupplier;
			return this;
		}

		/**
		 * Supply the exporter. Called once per download, so the supplier can capture the listing's
		 * current filter and sort. Omitting this omits the export option.
		 *
		 * @param exporterSupplier the exporter supplier
		 * @return this builder
		 */
		public Builder exporter(Supplier<BulkExporter> exporterSupplier) {
			this.exporterSupplier = exporterSupplier;
			return this;
		}

		/**
		 * Set the callback invoked when an import finishes, typically to refresh the listing.
		 *
		 * @param onImported the callback
		 * @return this builder
		 */
		public Builder onImported(Consumer<BulkImportResult> onImported) {
			this.onImported = onImported;
			return this;
		}

		/**
		 * Override the menu labels.
		 *
		 * @param importLabel the import option label
		 * @param exportLabel the export option label
		 * @param templateLabel the template option label
		 * @return this builder
		 */
		public Builder labels(String importLabel, String exportLabel, String templateLabel) {
			this.importLabel = importLabel;
			this.exportLabel = exportLabel;
			this.templateLabel = templateLabel;
			return this;
		}

		/**
		 * Add the configured options to the toolbar's options menu.
		 *
		 * @return the toolbar, for chaining
		 */
		public GridToolbar install() {
			toolbar.enableOptionsMenu();
			if (importerSupplier != null) {
				toolbar.addOptionsMenuAction(VaadinIcon.UPLOAD.create(), importLabel,
						() -> openImportDialog(schema, importerSupplier, onImported));
			}
			if (exporterSupplier != null) {
				toolbar.addOptionsMenuAction(VaadinIcon.DOWNLOAD.create(), exportLabel,
						() -> openExportDialog(schema, exporterSupplier));
			}
			if (importerSupplier != null) {
				toolbar.addOptionsMenuActionWithContent(
						BulkIoDownloads.templateLink(schema, TabularFormat.xlsx(), templateLabel), () -> {
							// the anchor performs the download itself; no further action is needed
						});
			}
			return toolbar;
		}
	}

}
