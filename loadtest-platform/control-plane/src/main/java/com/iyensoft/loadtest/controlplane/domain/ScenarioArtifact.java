package com.iyensoft.loadtest.controlplane.domain;

import java.time.Instant;
import java.util.UUID;

/** A file of an immutable scenario version (script, runtime library, data set or scrubbed recording). */
public record ScenarioArtifact(UUID id, UUID scenarioVersionId, String name, String mediaType, long sizeBytes,
		String sha256, Instant createdAt) {
}
