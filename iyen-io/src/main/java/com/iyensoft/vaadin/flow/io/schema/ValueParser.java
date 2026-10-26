package com.iyensoft.vaadin.flow.io.schema;

import java.io.Serializable;

/**
 * Converts a raw cell value, as read from the file, into a typed property value.
 *
 * @param <T> the target value type
 *
 * @since 12.0.1
 */
@FunctionalInterface
public interface ValueParser<T> extends Serializable {

	/**
	 * Parse a raw cell value. The value is never {@code null} and never blank: blank cells are
	 * handled by the column's required check before the parser is invoked.
	 *
	 * @param rawValue the trimmed cell value
	 * @return the parsed value
	 * @throws ValueParseException if the value is not valid for this column
	 */
	T parse(String rawValue) throws ValueParseException;

}
