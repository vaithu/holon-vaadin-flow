package com.iyensoft.loadtest.controlplane.domain;

import java.time.Instant;
import java.util.UUID;

public record Environment(UUID id, UUID applicationId, String key, String name, EnvironmentKind kind,
		String baseUrl, String evidenceUrl, String metricsUrl, boolean allowDestructive, Instant createdAt,
		Instant updatedAt) {
}
