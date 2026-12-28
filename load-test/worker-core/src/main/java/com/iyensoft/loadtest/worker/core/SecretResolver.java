package com.iyensoft.loadtest.worker.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Resolves credential references from a run's configuration snapshot ({@code env:NAME}, {@code file:/path},
 * {@code docker-secret:name}) into secret values at run time. Values stay in memory; the k6 worker passes them to
 * k6 only through its process environment and the browser worker only to the scenario's session.
 */
public final class SecretResolver {

	private static final Pattern DOCKER_SECRET = Pattern.compile("^[A-Za-z0-9_.-]+$");

	private final Map<String, String> env;
	private final Path secretsDir;

	public SecretResolver(Map<String, String> env, Path secretsDir) {
		this.env = env;
		this.secretsDir = secretsDir;
	}

	public String resolve(String ref) {
		int colon = ref == null ? -1 : ref.indexOf(':');
		if (colon <= 0) {
			throw new IllegalArgumentException("not a secret reference: " + ref);
		}
		String scheme = ref.substring(0, colon);
		String name = ref.substring(colon + 1);
		return switch (scheme) {
			case "env" -> {
				String value = env.get(name);
				if (value == null) {
					throw new IllegalArgumentException("environment variable " + name + " is not set on this worker");
				}
				yield value;
			}
			case "file" -> read(Path.of(name));
			case "docker-secret" -> {
				if (!DOCKER_SECRET.matcher(name).matches() || name.contains("..")) {
					throw new IllegalArgumentException("invalid docker secret name: " + name);
				}
				yield read(secretsDir.resolve(name));
			}
			default -> throw new IllegalArgumentException(
					"secret references of type '" + scheme + ":' are not supported by this worker");
		};
	}

	private static String read(Path file) {
		try {
			return Files.readString(file, StandardCharsets.UTF_8).strip();
		}
		catch (IOException e) {
			throw new IllegalArgumentException("cannot read secret file " + file + ": " + e.getMessage());
		}
	}
}
