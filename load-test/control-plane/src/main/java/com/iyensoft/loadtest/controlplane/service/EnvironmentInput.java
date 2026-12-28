package com.iyensoft.loadtest.controlplane.service;

import com.iyensoft.loadtest.controlplane.domain.EnvironmentKind;

/** Create or update an environment; data-modifying scenarios need {@code allowDestructive} and never run in production. */
public record EnvironmentInput(String key, String name, EnvironmentKind kind, String baseUrl, String evidenceUrl,
		String metricsUrl, boolean allowDestructive) {
}
