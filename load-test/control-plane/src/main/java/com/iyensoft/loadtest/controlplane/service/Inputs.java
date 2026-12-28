package com.iyensoft.loadtest.controlplane.service;

import java.net.URI;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Shared input checks; collect errors so a caller sees every problem at once. */
final class Inputs {

	private static final Pattern KEY = Pattern.compile("^[a-z][a-z0-9-]*$");
	private static final Pattern SHA256 = Pattern.compile("^[0-9a-f]{64}$");

	private Inputs() {
	}

	static void key(String field, String value, List<String> errors) {
		if (value == null || value.isBlank()) {
			errors.add(field + " is required");
		} else if (value.length() > 64 || !KEY.matcher(value).matches()) {
			errors.add(field + " must match ^[a-z][a-z0-9-]*$ (max 64 characters)");
		}
	}

	static void text(String field, String value, int max, List<String> errors) {
		if (value == null || value.isBlank()) {
			errors.add(field + " is required");
		} else if (value.length() > max) {
			errors.add(field + " must be at most " + max + " characters");
		}
	}

	static void optText(String field, String value, int max, List<String> errors) {
		if (value != null && value.length() > max) {
			errors.add(field + " must be at most " + max + " characters");
		}
	}

	static void required(String field, Object value, List<String> errors) {
		if (value == null) {
			errors.add(field + " is required");
		}
	}

	static void httpUrl(String field, String value, boolean required, List<String> errors) {
		if (value == null || value.isBlank()) {
			if (required) {
				errors.add(field + " is required");
			}
			return;
		}
		try {
			URI uri = URI.create(value);
			if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getHost() == null) {
				errors.add(field + " must be an absolute http(s) URL");
			} else if (uri.getUserInfo() != null) {
				errors.add(field + " must not embed credentials");
			} else if (value.length() > 500) {
				errors.add(field + " must be at most 500 characters");
			}
		} catch (IllegalArgumentException e) {
			errors.add(field + " must be an absolute http(s) URL");
		}
	}

	static void sha256(String field, String value, List<String> errors) {
		if (value != null && !SHA256.matcher(value).matches()) {
			errors.add(field + " must be 64 lowercase hex characters");
		}
	}

	static String currentUser() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		return auth == null ? null : auth.getName();
	}
}
