package com.iyensoft.loadtest.controlplane.domain;

import java.time.Instant;
import java.util.UUID;

/** A scenario of an application; its executable content lives in immutable {@link ScenarioVersion}s. */
public record Scenario(UUID id, UUID applicationId, String key, String name, String description,
		boolean modifiesData, Instant createdAt, Integer latestVersion) {
}
