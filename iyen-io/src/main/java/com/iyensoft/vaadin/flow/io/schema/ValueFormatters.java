package com.iyensoft.vaadin.flow.io.schema;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.function.Function;

import com.holonplatform.core.property.Property;

/**
 * Default value renderers used on export.
 *
 * <p>
 * Rendering deliberately mirrors {@link ValueParsers}: temporal values are written in ISO form and
 * numbers without grouping separators, so that a file produced by export is accepted unchanged by
 * import. Locale-sensitive presentation is not used, because a file that looks right on screen but
 * fails to re-import is worse than one that is plainly machine-readable.
 * </p>
 *
 * @since 12.0.1
 */
public final class ValueFormatters {

	private ValueFormatters() {
	}

	/**
	 * Resolve the default renderer for a property.
	 *
	 * @param <T> the value type
	 * @param property the property
	 * @return a renderer producing import-compatible text
	 */
	public static <T> Function<T, String> forProperty(Property<T> property) {
		return ValueFormatters::render;
	}

	private static String render(Object value) {
		if (value == null) {
			return "";
		}
		return switch (value) {
			case LocalDate date -> date.format(DateTimeFormatter.ISO_LOCAL_DATE);
			case LocalDateTime dateTime -> dateTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
			case LocalTime time -> time.format(DateTimeFormatter.ISO_LOCAL_TIME);
			case Date date -> date.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
					.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
			case Enum<?> constant -> constant.name();
			default -> String.valueOf(value);
		};
	}

}
