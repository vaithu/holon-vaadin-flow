package com.iyensoft.loadtest.controlplane.domain;

import java.time.Instant;
import java.util.UUID;

import tools.jackson.databind.JsonNode;

public record ScenarioVersion(UUID id, UUID scenarioId, int version, int formatVersion, JsonNode definition,
		String converterId, String converterVersion, String harSha256, String scriptSha256, Instant createdAt,
		String createdBy) {
}
