package com.iyensoft.loadtest.controlplane.definition;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import tools.jackson.databind.JsonNode;

/**
 * Rejects plaintext credentials in stored JSON (spec section 13). A string under a credential-like key must be
 * a secret reference such as {@code env:CRM_TEST_PASSWORD} or {@code docker-secret:crm_test_password}.
 */
public final class SecretScanner {

	public static final Pattern SECRET_REF = Pattern.compile("^(docker-secret|env|file|vault):[A-Za-z0-9_./-]+$");

	private static final Pattern SENSITIVE_KEY = Pattern.compile(
			"(?i)(password|passwd|pwd|secret|token|api[-_]?key|cookie|authorization|jsessionid|session[-_]?id)");

	private SecretScanner() {
	}

	public static List<String> scan(JsonNode node) {
		List<String> errors = new ArrayList<>();
		walk(node, "$", errors);
		return errors;
	}

	private static void walk(JsonNode node, String path, List<String> errors) {
		if (node == null) {
			return;
		}
		if (node.isObject()) {
			for (Map.Entry<String, JsonNode> e : node.properties()) {
				String childPath = path + "." + e.getKey();
				JsonNode value = e.getValue();
				if (value.isString() && SENSITIVE_KEY.matcher(e.getKey()).find() && !value.stringValue().isBlank()
						&& !SECRET_REF.matcher(value.stringValue()).matches()) {
					errors.add(childPath + " looks like a plaintext credential; store a secret reference "
							+ "(docker-secret:, env:, file: or vault:) instead");
				}
				else {
					walk(value, childPath, errors);
				}
			}
		}
		else if (node.isArray()) {
			for (int i = 0; i < node.size(); i++) {
				walk(node.get(i), path + "[" + i + "]", errors);
			}
		}
	}
}
