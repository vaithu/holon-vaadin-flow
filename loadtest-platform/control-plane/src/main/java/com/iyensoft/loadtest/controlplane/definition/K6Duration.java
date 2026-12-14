package com.iyensoft.loadtest.controlplane.definition;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** k6 duration strings such as {@code 30s}, {@code 1m30s}, {@code 2h} or {@code 500ms}. */
public final class K6Duration {

	private static final Pattern FULL = Pattern.compile("^(?:\\d+(?:\\.\\d+)?(?:ms|s|m|h))+$");
	private static final Pattern PART = Pattern.compile("(\\d+(?:\\.\\d+)?)(ms|s|m|h)");

	private K6Duration() {
	}

	public static boolean isValid(String value) {
		return value != null && FULL.matcher(value).matches();
	}

	public static double seconds(String value) {
		if (!isValid(value)) {
			throw new IllegalArgumentException("not a k6 duration: " + value);
		}
		double total = 0;
		Matcher m = PART.matcher(value);
		while (m.find()) {
			double n = Double.parseDouble(m.group(1));
			total += switch (m.group(2)) {
				case "ms" -> n / 1000;
				case "s" -> n;
				case "m" -> n * 60;
				case "h" -> n * 3600;
				default -> throw new IllegalStateException(m.group(2));
			};
		}
		return total;
	}
}
