package com.iyensoft.vaadin.flow.io.engine;

import java.io.IOException;
import java.io.OutputStream;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;

import com.iyensoft.vaadin.flow.io.engine.BulkProgress.Phase;
import com.iyensoft.vaadin.flow.io.format.TabularFormat;
import com.iyensoft.vaadin.flow.io.format.TabularWriter;
import com.iyensoft.vaadin.flow.io.schema.ImportColumn;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;

/**
 * Exports rows to a CSV or XLSX file, fetched and written a batch at a time.
 *
 * <p>
 * The exporter shares its {@link ImportSchema} with {@link BulkImporter}, and renders values with
 * the same formats the importer parses, so an exported file can be edited and imported back
 * without any manual conversion. By default the guidance block is written alongside the data,
 * which makes every export usable as a filled-in import template.
 * </p>
 *
 * @since 12.0.1
 */
public final class BulkExporter implements Serializable {

	private static final long serialVersionUID = 1L;

	/** Rows fetched and written per batch. */
	public static final int DEFAULT_BATCH_SIZE = 1000;

	private final ImportSchema schema;
	private final RowSource source;
	private final int batchSize;
	private final boolean includeGuidance;

	private BulkExporter(Builder builder) {
		this.schema = builder.schema;
		this.source = builder.source;
		this.batchSize = builder.batchSize;
		this.includeGuidance = builder.includeGuidance;
	}

	/**
	 * Start building an exporter.
	 *
	 * @param schema the schema defining the columns to export
	 * @param source the source of the rows
	 * @return a new builder
	 */
	public static Builder builder(ImportSchema schema, RowSource source) {
		return new Builder(schema, source);
	}

	/**
	 * Build the file name an export should be offered under.
	 *
	 * @param schema the schema being exported
	 * @param format the export format
	 * @return the suggested file name
	 */
	public static String fileName(ImportSchema schema, TabularFormat format) {
		return schema.getEntityLabel().toLowerCase(java.util.Locale.ROOT).replace(' ', '-') + "-export."
				+ format.getFileExtension();
	}

	/**
	 * Write the export to a stream. The stream is closed by this method.
	 *
	 * @param out the stream to write to
	 * @param format the output format
	 * @param listener receives progress updates; may be {@code null}
	 * @return the number of rows written
	 * @throws IOException if the output cannot be written
	 */
	public long exportTo(OutputStream out, TabularFormat format, BulkProgressListener listener) throws IOException {
		Objects.requireNonNull(out, "Output stream must not be null");
		Objects.requireNonNull(format, "Format must not be null");
		final BulkProgressListener progress = listener != null ? listener : BulkProgressListener.noop();

		progress.onProgress(new BulkProgress(Phase.PREPARING, 0, BulkProgress.UNKNOWN_TOTAL, 0,
				"Preparing the export…"));
		final long total = source.count();
		progress.onProgress(new BulkProgress(Phase.PREPARING, 0, total, 0,
				total > 0 ? "Exporting " + total + " row(s)…" : "Exporting…"));

		long written = 0;
		int batchNumber = 0;
		try (TabularWriter writer = format.createWriter(out)) {
			if (includeGuidance) {
				// written before the header so that the CSV guidance comments land at the top of the file
				writer.writeGuidance(ImportTemplate.guidanceTitle(schema), ImportTemplate.guidanceRows(schema));
			}
			writer.writeHeader(schema.getHeaders());

			int offset = 0;
			while (true) {
				final List<com.holonplatform.core.property.PropertyBox> page = source.fetch(offset, batchSize);
				if (page.isEmpty()) {
					break;
				}
				batchNumber++;
				for (com.holonplatform.core.property.PropertyBox row : page) {
					writer.writeRow(render(row));
					written++;
				}
				progress.onProgress(new BulkProgress(Phase.WRITING, written, total, batchNumber,
						"Written " + written + " row(s)…"));
				offset += page.size();
				if (page.size() < batchSize) {
					break;
				}
			}
			writer.finish();
		}
		progress.onProgress(new BulkProgress(Phase.DONE, written, total, batchNumber,
				"Exported " + written + " " + schema.getEntityLabel() + " record(s)."));
		return written;
	}

	private List<String> render(com.holonplatform.core.property.PropertyBox row) {
		return schema.getColumns().stream().map(column -> ((ImportColumn<?>) column).render(row)).toList();
	}

	// =========================================================================
	// Builder
	// =========================================================================

	/**
	 * Builder for {@link BulkExporter}.
	 */
	public static final class Builder {

		private final ImportSchema schema;
		private final RowSource source;
		private int batchSize = DEFAULT_BATCH_SIZE;
		private boolean includeGuidance = true;

		private Builder(ImportSchema schema, RowSource source) {
			this.schema = Objects.requireNonNull(schema, "Import schema must not be null");
			this.source = Objects.requireNonNull(source, "Row source must not be null");
		}

		/**
		 * Set how many rows are fetched and written per batch.
		 *
		 * @param batchSize the batch size, at least 1
		 * @return this builder
		 */
		public Builder batchSize(int batchSize) {
			if (batchSize < 1) {
				throw new IllegalArgumentException("Batch size must be at least 1");
			}
			this.batchSize = batchSize;
			return this;
		}

		/**
		 * Set whether the format guidance is written alongside the data. Leaving it on is what
		 * lets an exported file be edited and re-imported.
		 *
		 * @param includeGuidance {@code true} to include the guidance block
		 * @return this builder
		 */
		public Builder includeGuidance(boolean includeGuidance) {
			this.includeGuidance = includeGuidance;
			return this;
		}

		/**
		 * Build the exporter.
		 *
		 * @return the exporter
		 */
		public BulkExporter build() {
			return new BulkExporter(this);
		}
	}

}
