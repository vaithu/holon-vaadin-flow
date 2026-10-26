package com.iyensoft.vaadin.flow.io.engine;

import java.io.Serializable;

/**
 * Receives {@link BulkProgress} updates while a bulk operation runs.
 *
 * <p>
 * The engine calls this from the thread running the operation, which is normally a background
 * thread. UI implementations must therefore marshal onto the UI thread themselves, as
 * {@code BulkImportDialog} does.
 * </p>
 *
 * @since 12.0.1
 */
@FunctionalInterface
public interface BulkProgressListener extends Serializable {

	/**
	 * Called when progress is made.
	 *
	 * @param progress the current progress snapshot
	 */
	void onProgress(BulkProgress progress);

	/**
	 * A listener that discards every update.
	 *
	 * @return a no-op listener
	 */
	static BulkProgressListener noop() {
		return progress -> {
			// discard
		};
	}

}
