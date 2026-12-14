package com.iyensoft.loadtest.controlplane.domain;

public record MetricDefinition(String key, String source, String kind, String unit, boolean higherIsBetter,
		String description) {
}
