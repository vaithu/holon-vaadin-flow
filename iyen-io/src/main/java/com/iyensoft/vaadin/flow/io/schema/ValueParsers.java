package com.iyensoft.vaadin.flow.io.schema;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Built-in {@link ValueParser} implementations, and the matching format hints and examples shown
 * to the user in the import template and in error messages.
 *
 * <p>
 * Every supported type is described here exactly once, so the template, the error message and the
 * actual parsing can never drift apart.
 * </p>
 *
 * @since 12.0.1
 */
public final class ValueParsers {

	private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE;
	private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
	private static final DateTimeFormatter TIME = DateTimeFormatter.ISO_LOCAL_TIME;

	private ValueParsers() {
	}

	/**
	 * Resolve the default parser for a value type.
	 *
	 * @param <T> the value type
	 * @param type the value type
	 * @return a parser for the type
	 * @throws IllegalArgumentException if the type has no built-in parser and no explicit parser
	 *         was configured on the column
	 */
	@SuppressWarnings("unchecked")
	public static <T> ValueParser<T> forType(Class<T> type) {
		final Class<?> boxed = box(type);
		if (String.class.equals(boxed)) {
			return raw -> (T) raw;
		}
		if (Integer.class.equals(boxed)) {
			return raw -> (T) Integer.valueOf(parseInteger(raw).intValueExact());
		}
		if (Long.class.equals(boxed)) {
			return raw -> (T) Long.valueOf(parseInteger(raw).longValueExact());
		}
		if (Short.class.equals(boxed)) {
			return raw -> (T) Short.valueOf(parseInteger(raw).shortValueExact());
		}
		if (BigInteger.class.equals(boxed)) {
			return raw -> (T) parseInteger(raw);
		}
		if (Double.class.equals(boxed)) {
			return raw -> (T) Double.valueOf(parseDecimal(raw).doubleValue());
		}
		if (Float.class.equals(boxed)) {
			return raw -> (T) Float.valueOf(parseDecimal(raw).floatValue());
		}
		if (BigDecimal.class.equals(boxed)) {
			return raw -> (T) parseDecimal(raw);
		}
		if (Boolean.class.equals(boxed)) {
			return raw -> (T) parseBoolean(raw);
		}
		if (LocalDate.class.equals(boxed)) {
			return raw -> (T) parseTemporal(raw, "date", () -> LocalDate.parse(raw, DATE));
		}
		if (LocalDateTime.class.equals(boxed)) {
			return raw -> (T) parseTemporal(raw, "date and time", () -> LocalDateTime.parse(raw, DATE_TIME));
		}
		if (LocalTime.class.equals(boxed)) {
			return raw -> (T) parseTemporal(raw, "time", () -> LocalTime.parse(raw, TIME));
		}
		if (boxed.isEnum()) {
			return raw -> (T) parseEnum(raw, (Class<? extends Enum>) boxed);
		}
		throw new IllegalArgumentException("No built-in import parser for type " + type.getName()
				+ ". Configure one explicitly with ImportColumn.Builder#parser(...).");
	}

	/**
	 * Describe the accepted format of a value type, in the user's terms.
	 *
	 * @param type the value type
	 * @return a short format description
	 */
	public static String formatHint(Class<?> type) {
		final Class<?> boxed = box(type);
		if (String.class.equals(boxed)) {
			return "Any text";
		}
		if (Integer.class.equals(boxed) || Long.class.equals(boxed) || Short.class.equals(boxed)
				|| BigInteger.class.equals(boxed)) {
			return "Whole number, no thousands separators";
		}
		if (Double.class.equals(boxed) || Float.class.equals(boxed) || BigDecimal.class.equals(boxed)) {
			return "Decimal number, '.' as the decimal separator, no thousands separators";
		}
		if (Boolean.class.equals(boxed)) {
			return "true or false (also accepted: yes/no, y/n, 1/0)";
		}
		if (LocalDate.class.equals(boxed)) {
			return "Date as YYYY-MM-DD";
		}
		if (LocalDateTime.class.equals(boxed)) {
			return "Date and time as YYYY-MM-DDTHH:MM:SS";
		}
		if (LocalTime.class.equals(boxed)) {
			return "Time as HH:MM:SS";
		}
		if (boxed.isEnum()) {
			return "One of: " + Arrays.stream(boxed.getEnumConstants()).map(c -> ((Enum<?>) c).name())
					.collect(Collectors.joining(", "));
		}
		return "Any text";
	}

	/**
	 * Provide a valid example value for a type, used in the template's example row and in error
	 * messages.
	 *
	 * @param type the value type
	 * @return an example value
	 */
	public static String example(Class<?> type) {
		final Class<?> boxed = box(type);
		if (Integer.class.equals(boxed) || Long.class.equals(boxed) || Short.class.equals(boxed)
				|| BigInteger.class.equals(boxed)) {
			return "1024";
		}
		if (Double.class.equals(boxed) || Float.class.equals(boxed) || BigDecimal.class.equals(boxed)) {
			return "1234.56";
		}
		if (Boolean.class.equals(boxed)) {
			return "true";
		}
		if (LocalDate.class.equals(boxed)) {
			return "2026-01-31";
		}
		if (LocalDateTime.class.equals(boxed)) {
			return "2026-01-31T14:30:00";
		}
		if (LocalTime.class.equals(boxed)) {
			return "14:30:00";
		}
		if (boxed.isEnum()) {
			final Object[] constants = boxed.getEnumConstants();
			return constants.length > 0 ? ((Enum<?>) constants[0]).name() : "";
		}
		return "Sample text";
	}

	// =========================================================================
	// Parsing primitives
	// =========================================================================

	private static BigInteger parseInteger(String raw) throws ValueParseException {
		try {
			return new BigInteger(strip(raw));
		} catch (ArithmeticException | NumberFormatException e) {
			throw new ValueParseException("'" + raw + "' is not a whole number", e);
		}
	}

	private static BigDecimal parseDecimal(String raw) throws ValueParseException {
		try {
			return new BigDecimal(strip(raw));
		} catch (NumberFormatException e) {
			throw new ValueParseException("'" + raw + "' is not a decimal number", e);
		}
	}

	private static Boolean parseBoolean(String raw) throws ValueParseException {
		final String value = raw.trim().toLowerCase(Locale.ROOT);
		return switch (value) {
			case "true", "yes", "y", "1" -> Boolean.TRUE;
			case "false", "no", "n", "0" -> Boolean.FALSE;
			default -> throw new ValueParseException("'" + raw + "' is not a yes/no value");
		};
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static Enum parseEnum(String raw, Class<? extends Enum> type) throws ValueParseException {
		for (Object constant : type.getEnumConstants()) {
			if (((Enum<?>) constant).name().equalsIgnoreCase(raw.trim())) {
				return (Enum) constant;
			}
		}
		throw new ValueParseException("'" + raw + "' is not one of the allowed values");
	}

	private static <T> T parseTemporal(String raw, String what, TemporalSupplier<T> supplier)
			throws ValueParseException {
		try {
			return supplier.get();
		} catch (DateTimeParseException e) {
			throw new ValueParseException("'" + raw + "' is not a valid " + what, e);
		}
	}

	@FunctionalInterface
	private interface TemporalSupplier<T> {
		T get() throws DateTimeParseException;
	}

	/**
	 * Remove separators that spreadsheets add for display but that no numeric parser accepts, so a
	 * value the user sees as valid is not rejected for a purely cosmetic reason.
	 */
	private static String strip(String raw) {
		return raw.trim().replace(",", "").replace("\u00A0", "").replace(" ", "");
	}

	private static Class<?> box(Class<?> type) {
		if (!type.isPrimitive()) {
			return type;
		}
		if (int.class.equals(type)) {
			return Integer.class;
		}
		if (long.class.equals(type)) {
			return Long.class;
		}
		if (short.class.equals(type)) {
			return Short.class;
		}
		if (double.class.equals(type)) {
			return Double.class;
		}
		if (float.class.equals(type)) {
			return Float.class;
		}
		if (boolean.class.equals(type)) {
			return Boolean.class;
		}
		return type;
	}

}
