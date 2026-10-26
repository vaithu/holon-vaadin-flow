package com.iyensoft.vaadin.flow.io.format;

import java.io.Closeable;
import java.io.IOException;
import java.util.List;

/**
 * Forward-only reader over a tabular file (CSV or XLSX).
 *
 * <p>
 * The reader is positioned before the first data row. Call {@link #next()} to advance; when it
 * returns {@code true}, {@link #getRow()} and {@link #getRowNumber()} describe the current row.
 * </p>
 *
 * @since 12.0.1
 */
public interface TabularReader extends Closeable {

	/**
	 * Get the header values of the file, trimmed. Reading the headers consumes the header row, so
	 * this must be called before the first {@link #next()}.
	 *
	 * @return the header labels, never {@code null}
	 * @throws IOException if the file cannot be read or has no header row
	 */
	List<String> getHeaders() throws IOException;

	/**
	 * Advance to the next data row, skipping rows that are entirely blank.
	 *
	 * @return {@code true} if a row is now available, {@code false} at end of file
	 * @throws IOException if the file cannot be read
	 */
	boolean next() throws IOException;

	/**
	 * Get the raw cell values of the current row, as displayed to the user in a spreadsheet. The
	 * list is padded to the header width so that index access is always safe.
	 *
	 * @return the current row values, never {@code null}
	 */
	List<String> getRow();

	/**
	 * Get the 1-based line (CSV) or row (XLSX) number of the current row, as the user sees it in
	 * their editor. The header row is number 1, so the first data row is normally number 2.
	 *
	 * @return the current row number
	 */
	long getRowNumber();

}
