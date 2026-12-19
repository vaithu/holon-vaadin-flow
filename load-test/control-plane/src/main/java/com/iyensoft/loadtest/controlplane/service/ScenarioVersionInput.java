package com.iyensoft.loadtest.controlplane.service;

import tools.jackson.databind.JsonNode;

/** A new immutable scenario version: the definition plus optional provenance of the converted recording. */
public record ScenarioVersionInput(JsonNode definition, String converterId, String converterVersion, String harSha256,
		String scriptSha256) {
}
