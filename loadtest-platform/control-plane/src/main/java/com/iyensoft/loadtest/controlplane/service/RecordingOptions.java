package com.iyensoft.loadtest.controlplane.service;

import java.util.List;
import java.util.Map;

import tools.jackson.databind.JsonNode;

/**
 * How to turn an uploaded HAR into a scenario version.
 *
 * @param converterId    converter to use (default {@code open-vaadin})
 * @param parameters     recorded literal to data column, e.g. {@code "Customer 00042": "search"}
 * @param expectTexts    business confirmations every replay must see again, e.g. {@code Customer saved}
 * @param passwordEnv    environment variable the script reads the test-user password from; the worker fills it
 *                       from the environment's {@code test-users} credential reference
 * @param usernameField  login form field holding the user name (default {@code username})
 * @param passwordField  login form field holding the password (default {@code password})
 * @param includeStatic  replay static resources too (browsers usually cache them)
 * @param thinkTime      {@code {actionMs, pageMs}} stored in the definition
 */
public record RecordingOptions(String converterId, Map<String, String> parameters, List<String> expectTexts,
		String passwordEnv, String usernameField, String passwordField, Boolean includeStatic, JsonNode thinkTime) {

	public static RecordingOptions defaults() {
		return new RecordingOptions(null, null, null, null, null, null, null, null);
	}
}
