package com.iyensoft.vaadin.flow.io.format;

import java.io.Closeable;
import java.io.IOException;
import java.util.List;

/**
 * Forward-only writer for a tabular file (CSV or XLSX).
 *
 * <p>
 * Implementations stream their output so that exporting a large result set does not require
 * holding the whole file in memory.
 * </p>
 *
 * @since 12.0.1
 */
public interface TabularWriter extends Closeable {

	/**
	 * Write the header row. Must be called once, before any data row.
	 *
	 * @param headers the header labels
	 * @throws IOException if the output cannot be written
	 */
	void writeHeader(List<String> headers) throws IOException;

	/**
	 * Write a single data row. {@code null} values are written as empty cells.
	 *
	 * @param values the cell values, in header order
	 * @throws IOException if the output cannot be written
	 */
	void writeRow(List<String> values) throws IOException;

	/**
	 * Write a block of human-readable guidance describing the expected file format.
	 *
	 * <p>
	 * XLSX writes this to a separate, clearly named sheet so that the data sheet stays
	 * directly importable. CSV writes it as commented lines above the header, which the CSV
	 * reader ignores on import. Either way the resulting file can be filled in and re-imported
	 * without edits.
	 * </p>
	 *
	 * @param title the block title
	 * @param rows the guidance rows; the first row is treated as the guidance header
	 * @throws IOException if the output cannot be written
	 */
	void writeGuidance(String title, List<List<String>> rows) throws IOException;

	/**
	 * Flush all buffered content to the underlying stream and release temporary resources. The
	 * stream itself is closed by {@link #close()}.
	 *
	 * @throws IOException if the output cannot be written
	 */
	void finish() throws IOException;

}
