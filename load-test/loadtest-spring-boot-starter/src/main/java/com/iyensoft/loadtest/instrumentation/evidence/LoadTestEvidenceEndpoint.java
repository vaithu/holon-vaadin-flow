package com.iyensoft.loadtest.instrumentation.evidence;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;

/**
 * {@code /actuator/loadtestevidence}: one section per {@link EvidenceContributor}. A failing
 * contributor yields {@code {"error": "..."}} for its own section instead of failing the endpoint.
 */
@Endpoint(id = "loadtestevidence")
public class LoadTestEvidenceEndpoint {

	private final List<EvidenceContributor> contributors;

	public LoadTestEvidenceEndpoint(List<EvidenceContributor> contributors) {
		this.contributors = List.copyOf(contributors);
	}

	@ReadOperation
	public Map<String, Object> evidence() {
		Map<String, Object> result = new LinkedHashMap<>();
		result.put("capturedAt", Instant.now().toString());
		for (EvidenceContributor contributor : contributors) {
			Object section;
			try {
				section = contributor.evidence();
			} catch (Exception e) {
				section = Map.of("error", e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage()));
			}
			result.put(contributor.name(), section);
		}
		return result;
	}
}
