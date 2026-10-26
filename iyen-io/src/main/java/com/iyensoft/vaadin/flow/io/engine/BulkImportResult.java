package com.iyensoft.vaadin.flow.io.engine;

import java.io.Serializable;
import java.time.Duration;
import java.util.Optional;

import com.iyensoft.vaadin.flow.io.schema.ImportRowException;

/**
 * The outcome of a bulk import.
 *
 * <p>
 * Because an import is all-or-nothing, {@link #succeeded()} being {@code false} always means that
 * nothing was persisted, however many rows had already been written when the failure occurred.
 * </p>
 *
 * @since 12.0.1
 */
public final class BulkImportResult implements Serializable {

	private static final long serialVersionUID = 1L;

	private final boolean succeeded;
	private final long rowsRead;
	private final long rowsWritten;
	private final int batches;
	private final Duration duration;
	private final ImportRowException failure;

	private BulkImportResult(boolean succeeded, long rowsRead, long rowsWritten, int batches, Duration duration,
			ImportRowException failure) {
		this.succeeded = succeeded;
		this.rowsRead = rowsRead;
		this.rowsWritten = rowsWritten;
		this.batches = batches;
		this.duration = duration;
		this.failure = failure;
	}

	/**
	 * Create a successful result.
	 *
	 * @param rowsRead the number of data rows read from the file
	 * @param rowsWritten the number of rows reported written by the datastore
	 * @param batches the number of batches used
	 * @param duration how long the import took
	 * @return the result
	 */
	public static BulkImportResult success(long rowsRead, long rowsWritten, int batches, Duration duration) {
		return new BulkImportResult(true, rowsRead, rowsWritten, batches, duration, null);
	}

	/**
	 * Create a failed result. Nothing was persisted.
	 *
	 * @param rowsRead the number of data rows read before the failure
	 * @param batches the number of batches written before the rollback
	 * @param duration how long the attempt took
	 * @param failure the row that stopped the import
	 * @return the result
	 */
	public static BulkImportResult failure(long rowsRead, int batches, Duration duration, ImportRowException failure) {
		return new BulkImportResult(false, rowsRead, 0, batches, duration, failure);
	}

	/**
	 * Whether the import was committed.
	 *
	 * @return {@code true} if every row was persisted
	 */
	public boolean succeeded() {
		return succeeded;
	}

	/**
	 * Get the number of data rows read from the file.
	 *
	 * @return the rows read
	 */
	public long getRowsRead() {
		return rowsRead;
	}

	/**
	 * Get the number of rows persisted. Always {@code 0} for a failed import.
	 *
	 * @return the rows written
	 */
	public long getRowsWritten() {
		return rowsWritten;
	}

	/**
	 * Get the number of batches the rows were written in.
	 *
	 * @return the batch count
	 */
	public int getBatches() {
		return batches;
	}

	/**
	 * Get how long the import took.
	 *
	 * @return the duration
	 */
	public Duration getDuration() {
		return duration;
	}

	/**
	 * Get the row that stopped the import.
	 *
	 * @return the failure, or empty if the import succeeded
	 */
	public Optional<ImportRowException> getFailure() {
		return Optional.ofNullable(failure);
	}

	@Override
	public String toString() {
		return succeeded ? "BulkImportResult[committed " + rowsWritten + " rows in " + batches + " batches]"
				: "BulkImportResult[rolled back after " + rowsRead + " rows: " + failure.getMessage() + "]";
	}

}
