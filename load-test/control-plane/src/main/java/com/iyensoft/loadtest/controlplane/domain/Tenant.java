package com.iyensoft.loadtest.controlplane.domain;

import java.util.UUID;

public record Tenant(UUID id, String key, String name, int userCount) {
}
