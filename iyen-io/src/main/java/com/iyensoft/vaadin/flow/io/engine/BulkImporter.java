package com.iyensoft.vaadin.flow.io.engine;

import java.io.IOException;
import java.io.InputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.property.PropertyBox;
import com.iyensoft.vaadin.flow.io.engine.BulkProgress.Phase;
import com.iyensoft.vaadin.flow.io.format.TabularFormat;
import com.iyensoft.vaadin.flow.io.format.TabularReader;
import com.iyensoft.vaadin.flow.io.schema.ImportRowException;
import com.iyensoft.vaadin.flow.io.schema.ImportSchema;
import com.iyensoft.vaadin.flow.io.schema.ValueParseException;

/**
 * Imports a CSV or XLSX file into a datastore target, in batches, inside a single transaction.
 *
 * <h2>All or nothing</h2>
 * <p>
 * The whole file is imported within one transaction. The first row that cannot be converted or
 * cannot be written stops the import immediately and the transaction is rolled back, so a failed
 * import never leaves partial data behind — not even the batches that had already been written.
 * </p>
 *
 * <h2>Pinpointing the failing row</h2>
 * <p>
 * Batched writes are fast but report failures per batch, not per row. When a batch is rejected by
 * the database, the importer runs a second, diagnostic pass one row at a time in its own
 * transaction, which is always rolled back, purely to identify which row is at fault. The user is
 * then told the exact row rather than a range.
 * </p>
 *
 * <h2>Threading</h2>
 * <p>
 * {@link #importFrom} blocks and is intended to run on a background thread. Progress is published
 * through a {@link BulkProgressListener}, which is invoked on that same thread.
 * </p>
 *
 * @since 12.0.1
 */
public final class BulkImporter implements Serializable {

	private static final long serialVersionUID = 1L;

	private static final Logger LOGGER = LoggerFactory.getLogger(BulkImporter.class);

	/** Rows per batch. Large enough to amortise round trips, small enough to bound memory. */
	public static final int DEFAULT_BATCH_SIZE = 500;

	/** How often, in rows, progress is published while reading. */
	private static final int PROGRESS_INTERVAL = 50;

	private final Datastore datastore;
	private final ImportSchema schema;
	private final int batchSize;
	private final RowValidator rowValidator;
	private final BulkTransaction transaction;

	private BulkImporter(Builder builder) {
		this.datastore = builder.datastore;
		this.schema = builder.schema;
		this.batchSize = builder.batchSize;
		this.rowValidator = builder.rowValidator;
		this.transaction = builder.transaction != null ? builder.transaction
				: BulkTransaction.datastore(builder.datastore);
	}

	/**
	 * Start building an importer.
	 *
	 * @param datastore the datastore to write to; it must support transactions
	 * @param schema the schema describing the file
	 * @return a new builder
	 */
	public static Builder builder(Datastore datastore, ImportSchema schema) {
		return new Builder(datastore, schema);
	}

	/**
	 * Get the schema this importer validates against.
	 *
	 * @return the schema
	 */
	public ImportSchema getSchema() {
		return schema;
	}

	/**
	 * Get the configured batch size.
	 *
	 * @return the number of rows written per batch
	 */
	public int getBatchSize() {
		return batchSize;
	}

	/**
	 * Import a file.
	 *
	 * <p>
	 * This method does not throw for data problems: a rejected row is reported through
	 * {@link BulkImportResult#getFailure()} so that the caller can render it. Only genuinely
	 * unexpected conditions propagate.
	 * </p>
	 *
	 * @param file the uploaded file
	 * @param format the format of the file
	 * @param listener receives progress updates; may be {@code null}
	 * @return the outcome
	 */
	public BulkImportResult importFrom(Path file, TabularFormat format, BulkProgressListener listener) {
		Objects.requireNonNull(file, "File must not be null");
		Objects.requireNonNull(format, "Format must not be null");
		final BulkProgressListener progress = listener != null ? listener : BulkProgressListener.noop();

		final long startedAt = System.nanoTime();
		progress.onProgress(new BulkProgress(Phase.PREPARING, 0, BulkProgress.UNKNOWN_TOTAL, 0,
				"Checking the file…"));
		final long total = format.countDataRows(file);
		progress.onProgress(new BulkProgress(Phase.PREPARING, 0, total, 0,
				total > 0 ? "Found " + total + " row(s) to import." : "Reading the file…"));

		final Tally tally = new Tally();
		try {
			transaction.execute(handle -> {
				runPass(file, format, progress, total, tally, batchSize, handle);
				progress.onProgress(new BulkProgress(Phase.COMMITTING, tally.rowsRead, total, tally.batches,
						"Saving " + tally.rowsRead + " row(s)…"));
				return null;
			});
		} catch (ImportRowException e) {
			return fail(file, format, progress, total, tally, startedAt, e);
		} catch (RuntimeException e) {
			LOGGER.error("Bulk import of {} failed unexpectedly; the transaction was rolled back",
					schema.getEntityLabel(), e);
			return fail(file, format, progress, total, tally, startedAt,
					new ImportRowException(tally.lastRowNumber, "the import could not be completed ("
							+ rootMessage(e) + ")",
							"Nothing was saved. Correct the file and try again, or contact support if the problem "
									+ "persists.",
							e));
		}

		final Duration duration = Duration.ofNanos(System.nanoTime() - startedAt);
		progress.onProgress(new BulkProgress(Phase.DONE, tally.rowsRead, total, tally.batches,
				"Imported " + tally.rowsWritten + " " + schema.getEntityLabel() + " record(s)."));
		return BulkImportResult.success(tally.rowsRead, tally.rowsWritten, tally.batches, duration);
	}

	/**
	 * Report a failure, first trying to narrow a batch-level rejection down to a single row.
	 */
	private BulkImportResult fail(Path file, TabularFormat format, BulkProgressListener progress, long total,
			Tally tally, long startedAt, ImportRowException failure) {
		progress.onProgress(new BulkProgress(Phase.ROLLING_BACK, tally.rowsRead, total, tally.batches,
				"Undoing all changes — nothing will be saved."));
		ImportRowException reported = failure;
		if (failure instanceof BatchWriteException batchFailure && batchSize > 1) {
			progress.onProgress(new BulkProgress(Phase.PINPOINTING, tally.rowsRead, total, tally.batches,
					"Finding the exact row that caused the problem…"));
			reported = pinpoint(file, format, batchFailure).orElse(batchFailure);
		}
		final Duration duration = Duration.ofNanos(System.nanoTime() - startedAt);
		progress.onProgress(new BulkProgress(Phase.FAILED, tally.rowsRead, total, tally.batches,
				reported.getUserMessage()));
		return BulkImportResult.failure(tally.rowsRead, tally.batches, duration, reported);
	}

	/**
	 * Re-run the import one row at a time in a throwaway transaction that is always rolled back,
	 * so the offending row can be named instead of a batch range.
	 */
	private Optional<ImportRowException> pinpoint(Path file, TabularFormat format, BatchWriteException batchFailure) {
		try {
			return transaction.execute(handle -> {
				try {
					runPass(file, format, BulkProgressListener.noop(), BulkProgress.UNKNOWN_TOTAL, new Tally(), 1,
							handle);
					return Optional.<ImportRowException>empty();
				} catch (ImportRowException e) {
					return Optional.of(e);
				} finally {
					// this pass exists only to diagnose; it must never persist anything
					handle.setRollbackOnly();
				}
			});
		} catch (RuntimeException e) {
			LOGGER.debug("Could not pinpoint the failing row; reporting the batch range instead", e);
			return Optional.empty();
		}
	}

	/**
	 * Read the file and write it to the datastore in batches. Any failure marks the supplied
	 * transaction for rollback before propagating.
	 */
	private void runPass(Path file, TabularFormat format, BulkProgressListener progress, long total, Tally tally,
			int passBatchSize, BulkTransaction.Handle transaction) {
		try (InputStream in = Files.newInputStream(file); TabularReader reader = format.createReader(in)) {
			final Map<String, Integer> positions = schema.resolveHeaders(reader.getHeaders());
			final List<PropertyBox> batch = new ArrayList<>(passBatchSize);
			final List<Long> batchRowNumbers = new ArrayList<>(passBatchSize);

			while (reader.next()) {
				final long rowNumber = reader.getRowNumber();
				tally.lastRowNumber = rowNumber;
				final PropertyBox row = schema.toRow(reader.getRow(), positions, rowNumber);
				validate(row, rowNumber);

				batch.add(row);
				batchRowNumbers.add(rowNumber);
				tally.rowsRead++;

				if (tally.rowsRead % PROGRESS_INTERVAL == 0) {
					progress.onProgress(new BulkProgress(Phase.READING, tally.rowsRead, total, tally.batches,
							"Checked " + tally.rowsRead + " row(s)…"));
				}
				if (batch.size() >= passBatchSize) {
					writeBatch(batch, batchRowNumbers, tally);
					progress.onProgress(new BulkProgress(Phase.WRITING, tally.rowsRead, total, tally.batches,
							"Saved batch " + tally.batches + " (" + tally.rowsRead + " row(s) so far)…"));
					batch.clear();
					batchRowNumbers.clear();
				}
			}
			if (!batch.isEmpty()) {
				writeBatch(batch, batchRowNumbers, tally);
				progress.onProgress(new BulkProgress(Phase.WRITING, tally.rowsRead, total, tally.batches,
						"Saved batch " + tally.batches + " (" + tally.rowsRead + " row(s) so far)…"));
			}
			if (tally.rowsRead == 0) {
				throw new ImportRowException(1, "the file contains a header row but no data rows",
						"Add at least one data row below the header, then upload the file again.", null);
			}
		} catch (ImportRowException e) {
			transaction.setRollbackOnly();
			throw e;
		} catch (IOException e) {
			transaction.setRollbackOnly();
			throw new ImportRowException(tally.lastRowNumber, "the file could not be read (" + rootMessage(e) + ")",
					"Make sure the file is a valid " + format.getDisplayName()
							+ " file and is not open in another program, then try again.",
					e);
		} catch (RuntimeException e) {
			transaction.setRollbackOnly();
			throw e;
		}
	}

	private void validate(PropertyBox row, long rowNumber) {
		if (rowValidator == null) {
			return;
		}
		try {
			rowValidator.validate(row);
		} catch (ValueParseException e) {
			throw new ImportRowException(rowNumber, "the row is not valid (" + e.getMessage() + ")",
					"Correct the row and upload the file again.", e);
		}
	}

	private void writeBatch(List<PropertyBox> batch, List<Long> rowNumbers, Tally tally) {
		tally.batches++;
		try {
			tally.rowsWritten += datastore.bulkInsert(schema.getTarget(), schema.getPropertySet()).add(batch).execute()
					.getAffectedCount();
		} catch (RuntimeException e) {
			throw new BatchWriteException(rowNumbers.get(0), rowNumbers.get(rowNumbers.size() - 1), rootMessage(e), e);
		}
	}

	private static String rootMessage(Throwable throwable) {
		Throwable current = throwable;
		while (current.getCause() != null && current.getCause() != current) {
			current = current.getCause();
		}
		final String message = current.getMessage();
		return message == null || message.isBlank() ? current.getClass().getSimpleName() : message;
	}

	// =========================================================================
	// Internals
	// =========================================================================

	/** Mutable counters shared across a pass. */
	private static final class Tally {
		private long rowsRead;
		private long rowsWritten;
		private int batches;
		private long lastRowNumber = 1;
	}

	/**
	 * A database rejection of a whole batch, carrying the row range so the diagnostic pass can
	 * narrow it down and so a range can still be reported if it cannot.
	 */
	private static final class BatchWriteException extends ImportRowException {

		private static final long serialVersionUID = 1L;

		BatchWriteException(long firstRow, long lastRow, String reason, Throwable cause) {
			super(firstRow, "the database rejected the rows " + firstRow + "–" + lastRow + " (" + reason + ")",
					"Check those rows against the 'How to fill this in' guidance in the import template. "
							+ "Duplicate keys and references to records that do not exist are the usual causes.",
					cause);
		}
	}

	// =========================================================================
	// Builder
	// =========================================================================

	/**
	 * Builder for {@link BulkImporter}.
	 */
	public static final class Builder {

		private final Datastore datastore;
		private final ImportSchema schema;
		private int batchSize = DEFAULT_BATCH_SIZE;
		private RowValidator rowValidator;
		private BulkTransaction transaction;

		private Builder(Datastore datastore, ImportSchema schema) {
			this.datastore = Objects.requireNonNull(datastore, "Datastore must not be null");
			this.schema = Objects.requireNonNull(schema, "Import schema must not be null");
		}

		/**
		 * Set how many rows are written per batch.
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
		 * Set a validator for rules that span several columns.
		 *
		 * @param rowValidator the validator
		 * @return this builder
		 */
		public Builder rowValidator(RowValidator rowValidator) {
			this.rowValidator = rowValidator;
			return this;
		}

		/**
		 * Set the transaction boundary the import runs inside.
		 *
		 * <p>
		 * Required whenever the datastore's {@code EntityManager} is container-managed, as it is
		 * in Spring: there the datastore may not begin a transaction itself, and one line
		 * delegating to the container's transaction manager is needed instead. When this is not
		 * set, the datastore manages its own transaction.
		 * </p>
		 *
		 * @param transaction the transaction boundary
		 * @return this builder
		 * @see BulkTransaction
		 */
		public Builder transaction(BulkTransaction transaction) {
			this.transaction = transaction;
			return this;
		}

		/**
		 * Build the importer.
		 *
		 * @return the importer
		 */
		public BulkImporter build() {
			return new BulkImporter(this);
		}
	}

}
