package com.iyensoft.loadtest.controlplane.domain;

import java.time.Instant;
import java.util.UUID;

public record Application(UUID id, String key, String name, String description, String vaadinVersion,
		String springBootVersion, String javaVersion, Instant createdAt, Instant updatedAt) {
}
