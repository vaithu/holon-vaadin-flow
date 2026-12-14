package com.iyensoft.loadtest.controlplane.report;

import java.util.Map;

/**
 * One bottleneck or data-quality observation. Every finding cites the measured values that triggered it and the
 * threshold it was compared against, so the reasoning can be checked; nothing is reported without a measurement.
 *
 * @param id stable rule identifier, e.g. {@code gc-overhead}
 * @param category {@code load-generator}, {@code errors}, {@code latency}, {@code jvm}, {@code vaadin},
 *        {@code database}, {@code browser}
 * @param evidence the measured values, by name
 * @param threshold the rule's condition in words, e.g. {@code > 5% of wall-clock time}
 */
public record Finding(String id, Severity severity, String category, String title, Map<String, Object> evidence,
		String threshold, String recommendation) {

	public enum Severity {
		CRITICAL, WARNING, INFO;

		public String value() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}
}
