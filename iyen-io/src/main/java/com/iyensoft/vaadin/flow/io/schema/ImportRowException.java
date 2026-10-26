package com.iyensoft.vaadin.flow.io.schema;

import java.util.Optional;

/**
 * Reports the single row that stopped an import.
 *
 * <p>
 * Because imports are all-or-nothing, exactly one of these is produced per failed import: the
 * first row that could not be accepted. It carries enough detail for the user to locate the row,
 * understand what is wrong with it, and see a valid value to copy.
 * </p>
 *
 * @since 12.0.1
 */
public class ImportRowException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final long rowNumber;
	private final String columnHeader;
	private final String rawValue;
	private final String problem;
	private final String expectedFormat;
	private final String example;

	/**
	 * Constructor for a failure attributable to a specific cell.
	 *
	 * @param rowNumber the 1-based row number as shown in the user's editor
	 * @param columnHeader the column header, or {@code null} if the failure is row-wide
	 * @param rawValue the offending raw value, or {@code null}
	 * @param problem what is wrong, in the user's terms
	 * @param expectedFormat the accepted format, or {@code null}
	 * @param example a valid example value, or {@code null}
	 * @param cause the underlying cause, or {@code null}
	 */
	public ImportRowException(long rowNumber, String columnHeader, String rawValue, String problem,
			String expectedFormat, String example, Throwable cause) {
		super(buildMessage(rowNumber, columnHeader, problem), cause);
		this.rowNumber = rowNumber;
		this.columnHeader = columnHeader;
		this.rawValue = rawValue;
		this.problem = problem;
		this.expectedFormat = expectedFormat;
		this.example = example;
	}

	/**
	 * Constructor for a failure that concerns the whole file or row rather than one cell, such as
	 * a missing header or a rejected database write.
	 *
	 * @param rowNumber the 1-based row number, or {@code 1} for the header row
	 * @param problem what is wrong, in the user's terms
	 * @param howToFix how to correct it
	 * @param cause the underlying cause, or {@code null}
	 */
	public ImportRowException(long rowNumber, String problem, String howToFix, Throwable cause) {
		this(rowNumber, null, null, problem, howToFix, null, cause);
	}

	private static String buildMessage(long rowNumber, String columnHeader, String problem) {
		return columnHeader == null ? "Row " + rowNumber + ": " + problem
				: "Row " + rowNumber + ", column '" + columnHeader + "': " + problem;
	}

	/**
	 * Get the 1-based row number as shown in the user's spreadsheet or text editor.
	 *
	 * @return the row number
	 */
	public long getRowNumber() {
		return rowNumber;
	}

	/**
	 * Get the header of the offending column.
	 *
	 * @return the column header, or empty for a row-wide failure
	 */
	public Optional<String> getColumnHeader() {
		return Optional.ofNullable(columnHeader);
	}

	/**
	 * Get the raw value that was rejected.
	 *
	 * @return the raw value, or empty if not applicable
	 */
	public Optional<String> getRawValue() {
		return Optional.ofNullable(rawValue);
	}

	/**
	 * Get the description of what is wrong.
	 *
	 * @return the problem description
	 */
	public String getProblem() {
		return problem;
	}

	/**
	 * Get the accepted format for the offending column, or the general instruction for a row-wide
	 * failure.
	 *
	 * @return the expected format, or empty if not applicable
	 */
	public Optional<String> getExpectedFormat() {
		return Optional.ofNullable(expectedFormat);
	}

	/**
	 * Get a valid example value for the offending column.
	 *
	 * @return the example, or empty if not applicable
	 */
	public Optional<String> getExample() {
		return Optional.ofNullable(example);
	}

	/**
	 * Build the correction guidance shown to the user: what to change and what a correct value
	 * looks like.
	 *
	 * @return the guidance text, never {@code null}
	 */
	public String getHowToFix() {
		final StringBuilder sb = new StringBuilder();
		getExpectedFormat().ifPresent(format -> sb.append("Expected: ").append(format).append('.'));
		getExample().ifPresent(sample -> {
			if (sb.length() > 0) {
				sb.append(' ');
			}
			sb.append("For example: ").append(sample);
			getColumnHeader().ifPresent(header -> sb.append(" (in column '").append(header).append("')"));
			sb.append('.');
		});
		return sb.toString();
	}

	/**
	 * Build the full message shown to the user, combining where the problem is, what it is, and
	 * how to correct it.
	 *
	 * @return the user-facing message
	 */
	public String getUserMessage() {
		final StringBuilder sb = new StringBuilder(getMessage());
		final String howToFix = getHowToFix();
		if (!howToFix.isEmpty()) {
			sb.append(' ').append(howToFix);
		}
		return sb.toString();
	}

}
