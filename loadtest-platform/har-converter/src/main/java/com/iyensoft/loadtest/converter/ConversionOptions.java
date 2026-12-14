package com.iyensoft.loadtest.converter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * @param parameters             recorded literal value to data-column name. Every occurrence of the literal in
 *                               a user-entered value (Vaadin {@code mSync}) or form field is replaced with the
 *                               column of the current data row.
 * @param includeStaticResources replay static resources (bundles, themes, images); browsers usually cache them
 * @param usernameField          login form field holding the user name
 * @param passwordField          login form field holding the password
 * @param passwordEnv            environment variable that supplies the password at run time; the recorded
 *                               password is never written to the generated script
 * @param expectedTexts          business confirmations (e.g. {@code Customer saved}); every UIDL response that
 *                               contained one in the recording must contain it again at run time
 */
public record ConversionOptions(Map<String, String> parameters, boolean includeStaticResources, String usernameField,
		String passwordField, String passwordEnv, List<String> expectedTexts) {

	public ConversionOptions {
		parameters = Map.copyOf(new LinkedHashMap<>(Objects.requireNonNull(parameters, "parameters")));
		Objects.requireNonNull(usernameField, "usernameField");
		Objects.requireNonNull(passwordField, "passwordField");
		Objects.requireNonNull(passwordEnv, "passwordEnv");
		expectedTexts = List.copyOf(expectedTexts);
	}

	public static ConversionOptions defaults() {
		return new ConversionOptions(Map.of(), false, "username", "password", "LOADTEST_PASSWORD", List.of());
	}

	public ConversionOptions withParameters(Map<String, String> newParameters) {
		return new ConversionOptions(newParameters, includeStaticResources, usernameField, passwordField, passwordEnv,
				expectedTexts);
	}

	public ConversionOptions withPasswordEnv(String newPasswordEnv) {
		return new ConversionOptions(parameters, includeStaticResources, usernameField, passwordField, newPasswordEnv,
				expectedTexts);
	}

	public ConversionOptions withIncludeStaticResources(boolean include) {
		return new ConversionOptions(parameters, include, usernameField, passwordField, passwordEnv, expectedTexts);
	}

	public ConversionOptions withExpectedTexts(List<String> texts) {
		return new ConversionOptions(parameters, includeStaticResources, usernameField, passwordField, passwordEnv,
				texts);
	}
}
