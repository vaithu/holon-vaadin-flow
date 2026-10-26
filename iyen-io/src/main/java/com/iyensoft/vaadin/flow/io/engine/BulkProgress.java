package com.iyensoft.vaadin.flow.io.engine;

import java.io.Serializable;

/**
 * A progress snapshot published while a bulk import or export runs.
 *
 * @param phase what the engine is currently doing
 * @param processed the number of rows handled so far
 * @param total the total number of rows, or {@code -1} when it is not known in advance
 * @param batchNumber the 1-based number of the batch being written, or {@code 0} before the first
 *        batch
 * @param message a short description to show to the user
 *
 * @since 12.0.1
 */
public record BulkProgress(Phase phase, long processed, long total, int batchNumber, String message)
		implements Serializable {

	/** Sentinel for a total that cannot be determined up front. */
	public static final long UNKNOWN_TOTAL = -1L;

	/**
	 * The stages a bulk operation moves through.
	 */
	public enum Phase {

		/** Inspecting the file and counting rows, before anything is read or written. */
		PREPARING,

		/** Reading and converting rows from the file. */
		READING,

		/** Writing a batch of rows inside the transaction. */
		WRITING,

		/** Committing the transaction; past this point the import cannot be undone. */
		COMMITTING,

		/** Undoing every row written so far, because one row failed. */
		ROLLING_BACK,

		/** Re-running the failed batch one row at a time to identify the offending row. */
		PINPOINTING,

		/** The operation completed successfully. */
		DONE,

		/** The operation failed and nothing was persisted. */
		FAILED
	}

	/**
	 * Whether the total is known, and therefore whether a determinate progress bar can be shown.
	 *
	 * @return {@code true} if {@link #total()} is a real count
	 */
	public boolean isDeterminate() {
		return total > 0;
	}

	/**
	 * Get the completion ratio.
	 *
	 * @return a value between 0 and 1, or {@code 0} when the total is unknown
	 */
	public double ratio() {
		if (!isDeterminate()) {
			return 0d;
		}
		return Math.min(1d, (double) processed / (double) total);
	}

}
