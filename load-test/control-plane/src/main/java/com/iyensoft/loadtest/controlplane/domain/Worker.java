package com.iyensoft.loadtest.controlplane.domain;

import java.time.Instant;
import java.util.UUID;

import tools.jackson.databind.JsonNode;

/** A registered load worker; {@code lastHealth} is the payload of its most recent heartbeat. */
public record Worker(UUID id, String name, WorkerKind kind, String host, String toolVersion, Integer maxVus,
		JsonNode labels, WorkerStatus status, JsonNode lastHealth, Instant registeredAt, Instant lastHeartbeatAt) {
}
