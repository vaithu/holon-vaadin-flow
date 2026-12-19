package com.iyensoft.loadtest.controlplane.service;

import java.util.List;

import com.iyensoft.loadtest.controlplane.domain.ScenarioArtifact;
import com.iyensoft.loadtest.controlplane.domain.ScenarioVersion;

/** Outcome of a recording upload: the new version plus what a reviewer must know about the conversion. */
public record RecordingImport(ScenarioVersion version, List<ScenarioArtifact> artifacts, int replayedRequests,
		int skippedRequests, List<String> warnings, int headersRemoved, int cookiesRemoved, int valuesRedacted) {
}
