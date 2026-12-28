package com.iyensoft.loadtest.controlplane.service;

import tools.jackson.databind.JsonNode;

/**
 * Periodic worker liveness signal. {@code healthy=false} marks the worker unhealthy (e.g. CPU saturated);
 * {@code health} carries measurements such as cpu, memoryBytes, networkBytes and droppedIterations.
 */
public record Heartbeat(Boolean healthy, JsonNode health) {
}
