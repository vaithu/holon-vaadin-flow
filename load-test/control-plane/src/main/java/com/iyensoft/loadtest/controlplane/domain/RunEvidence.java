package com.iyensoft.loadtest.controlplane.domain;

import java.time.Instant;

import tools.jackson.databind.JsonNode;

public record RunEvidence(EvidencePhase phase, Instant capturedAt, JsonNode payload) {
}
