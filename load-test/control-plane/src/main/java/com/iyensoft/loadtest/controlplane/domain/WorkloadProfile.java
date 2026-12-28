package com.iyensoft.loadtest.controlplane.domain;

import java.time.Instant;
import java.util.UUID;

import tools.jackson.databind.JsonNode;

public record WorkloadProfile(UUID id, String key, String name, ProfileKind kind, int formatVersion,
		JsonNode definition, boolean builtin, Instant createdAt, Instant updatedAt) {
}
