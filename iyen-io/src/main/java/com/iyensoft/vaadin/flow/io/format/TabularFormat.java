package com.iyensoft.vaadin.flow.io.format;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Serializable;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A tabular file format that can be both read (import) and written (export).
 *
 * <p>
 * Two formats ship with this module: {@link #csv()} and {@link #xlsx()}. Both are offered to the
 * user for import and export, and both can produce the import template.
 * </p>
 *
 * @since 12.0.1
 */
public interface TabularFormat extends Serializable {

	/**
	 * Get the stable identifier of this format, used in preferences and tests.
	 *
	 * @return the format id, e.g. {@code "csv"}
	 */
	String getId();

	/**
	 * Get the label shown to the user in format pickers.
	 *
	 * @return the display name, e.g. {@code "Excel (.xlsx)"}
	 */
	String getDisplayName();

	/**
	 * Get a one-line, plain-language description of this format, shown next to the format choice
	 * so the user can tell which one to pick without knowing the file formats themselves.
	 *
	 * @return the description, e.g. "Opens in Excel, keeps column widths and the guidance sheet."
	 */
	String getDescription();

	/**
	 * Get the file extension, without a leading dot.
	 *
	 * @return the file extension, e.g. {@code "xlsx"}
	 */
	String getFileExtension();

	/**
	 * Get the MIME type to serve downloads with.
	 *
	 * @return the content type
	 */
	String getContentType();

	/**
	 * Open a reader over the given stream. The reader takes ownership of the stream and closes it.
	 *
	 * @param in the stream to read
	 * @return a reader positioned before the header row
	 * @throws IOException if the stream cannot be opened as this format
	 */
	TabularReader createReader(InputStream in) throws IOException;

	/**
	 * Open a writer over the given stream. The writer takes ownership of the stream and closes it.
	 *
	 * @param out the stream to write
	 * @return a writer positioned before the header row
	 * @throws IOException if the stream cannot be opened as this format
	 */
	TabularWriter createWriter(OutputStream out) throws IOException;

	/**
	 * Count the data rows in the given file, excluding the header.
	 *
	 * <p>
	 * This is a cheap pre-pass that exists purely so the import progress bar can be determinate.
	 * It performs no validation. If the count cannot be established, {@code -1} is returned and
	 * callers fall back to indeterminate progress.
	 * </p>
	 *
	 * @param file the file to inspect
	 * @return the number of data rows, or {@code -1} if unknown
	 */
	long countDataRows(Path file);

	/**
	 * Get the CSV format singleton.
	 *
	 * @return the CSV format
	 */
	static TabularFormat csv() {
		return CsvFormat.INSTANCE;
	}

	/**
	 * Get the XLSX format singleton.
	 *
	 * @return the XLSX format
	 */
	static TabularFormat xlsx() {
		return XlsxFormat.INSTANCE;
	}

	/**
	 * Get all formats supported by this module, in the order they should be offered to the user.
	 *
	 * @return the supported formats
	 */
	static List<TabularFormat> supported() {
		return List.of(xlsx(), csv());
	}

	/**
	 * Resolve the format to use for a file, based on its extension.
	 *
	 * @param fileName the file name, may be {@code null}
	 * @return the matching format, or empty if the extension is not recognised
	 */
	static Optional<TabularFormat> forFileName(String fileName) {
		if (fileName == null) {
			return Optional.empty();
		}
		final int dot = fileName.lastIndexOf('.');
		if (dot < 0 || dot == fileName.length() - 1) {
			return Optional.empty();
		}
		final String extension = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
		return supported().stream().filter(f -> f.getFileExtension().equals(extension)).findFirst();
	}

	/**
	 * Get a comma-separated list of accepted file extensions, suitable for an
	 * {@code Upload} accept filter.
	 *
	 * @return the accepted extensions, e.g. {@code ".xlsx,.csv"}
	 */
	static String acceptedFileTypes() {
		return supported().stream().map(f -> "." + f.getFileExtension())
				.reduce((a, b) -> a + "," + b).orElse("");
	}

}
