package com.iyensoft.loadtest.controlplane.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

/** A file to store with a new scenario version. */
public record ArtifactUpload(String name, String mediaType, byte[] content) {

	public ArtifactUpload {
		mediaType = mediaType == null || mediaType.isBlank() ? mediaTypeOf(name) : mediaType;
	}

	public static ArtifactUpload text(String name, String content) {
		return new ArtifactUpload(name, null, content.getBytes(StandardCharsets.UTF_8));
	}

	public String sha256() {
		return sha256(content);
	}

	public static String sha256(byte[] bytes) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	static String mediaTypeOf(String name) {
		String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
		if (lower.endsWith(".js")) {
			return "text/javascript";
		}
		if (lower.endsWith(".csv")) {
			return "text/csv";
		}
		if (lower.endsWith(".json") || lower.endsWith(".har")) {
			return "application/json";
		}
		return "application/octet-stream";
	}
}
