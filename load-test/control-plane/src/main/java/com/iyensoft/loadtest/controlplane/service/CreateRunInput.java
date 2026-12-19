package com.iyensoft.loadtest.controlplane.service;

import java.util.List;

/**
 * {@code confirmProduction} must be true to create any run against a production environment.
 * {@code browserUsers} overrides the profile's {@code browserUsers}: real browsers that run the Playwright
 * scenarios of the run (required when there are any); the profile's virtual users run the k6 scenarios.
 */
public record CreateRunInput(String applicationKey, String environmentKey, String profileKey, String label,
		List<RunScenarioInput> scenarios, Boolean confirmProduction, Integer browserUsers) {

	public CreateRunInput(String applicationKey, String environmentKey, String profileKey, String label,
			List<RunScenarioInput> scenarios, Boolean confirmProduction) {
		this(applicationKey, environmentKey, profileKey, label, scenarios, confirmProduction, null);
	}
}
