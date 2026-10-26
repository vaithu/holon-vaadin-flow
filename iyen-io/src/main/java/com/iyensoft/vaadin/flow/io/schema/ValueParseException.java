package com.iyensoft.vaadin.flow.io.schema;

/**
 * Thrown by a {@link ValueParser} when a raw cell value cannot be converted.
 *
 * <p>
 * The message should describe what is wrong with the value in the user's terms ("not a whole
 * number"), not how the parser failed. The column's expected format and example are added by the
 * import engine, so parsers must not repeat them.
 * </p>
 *
 * @since 12.0.1
 */
public class ValueParseException extends Exception {

	private static final long serialVersionUID = 1L;

	/**
	 * Constructor.
	 *
	 * @param message the user-facing description of the problem
	 */
	public ValueParseException(String message) {
		super(message);
	}

	/**
	 * Constructor.
	 *
	 * @param message the user-facing description of the problem
	 * @param cause the underlying cause
	 */
	public ValueParseException(String message, Throwable cause) {
		super(message, cause);
	}

}
