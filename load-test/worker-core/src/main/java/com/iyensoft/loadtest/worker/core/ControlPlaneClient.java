package com.iyensoft.loadtest.worker.core;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The worker side of the control plane REST API (docs/control-plane.md). */
public class ControlPlaneClient {

	/** A non-2xx answer from the control plane. */
	public static final class ApiException extends IOException {

		private final int status;

		ApiException(String method, String path, int status, String body) {
			super(method + " " + path + " -> " + status + (body == null || body.isBlank() ? "" : ": " + body));
			this.status = status;
		}

		public int status() {
			return status;
		}
	}

	private final URI base;
	private final String authorization;
	private final HttpClient http;
	private final JsonMapper json;

	public ControlPlaneClient(URI base, String user, String password, JsonMapper json) {
		this.base = base;
		this.authorization = "Basic "
				+ Base64.getEncoder().encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8));
		this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
		this.json = json;
	}

	/** @param kind {@code k6} or {@code playwright} */
	public JsonNode register(String name, String kind, String host, String toolVersion, int maxVus)
			throws IOException, InterruptedException {
		var body = json.createObjectNode().put("name", name).put("kind", kind).put("host", host)
				.put("toolVersion", toolVersion).put("maxVus", maxVus);
		return send("POST", "/api/v1/workers/register", body);
	}

	public void heartbeat(UUID workerId, JsonNode health) throws IOException, InterruptedException {
		send("POST", "/api/v1/workers/" + workerId + "/heartbeat",
				json.createObjectNode().put("healthy", true).set("health", health));
	}

	public JsonNode assignments(UUID workerId) throws IOException, InterruptedException {
		return send("GET", "/api/v1/workers/" + workerId + "/assignments", null);
	}

	public JsonNode artifacts(String versionId) throws IOException, InterruptedException {
		return send("GET", "/api/v1/scenario-versions/" + versionId + "/artifacts", null);
	}

	/** Downloads one artifact and verifies its SHA-256 against the value the control plane recorded. */
	public void download(String versionId, String name, String sha256, Path target)
			throws IOException, InterruptedException {
		String path = "/api/v1/scenario-versions/" + versionId + "/artifacts/"
				+ URLEncoder.encode(name, StandardCharsets.UTF_8);
		HttpResponse<byte[]> response = http.send(request(path).GET().build(), BodyHandlers.ofByteArray());
		if (response.statusCode() / 100 != 2) {
			throw new ApiException("GET", path, response.statusCode(),
					new String(response.body(), StandardCharsets.UTF_8));
		}
		String actual = sha256(response.body());
		if (sha256 != null && !sha256.equals(actual)) {
			throw new IOException("checksum mismatch for " + name + ": expected " + sha256 + " got " + actual);
		}
		Files.createDirectories(target.getParent());
		Files.write(target, response.body());
	}

	public void updateRunWorker(UUID runId, UUID workerId, String status, JsonNode health)
			throws IOException, InterruptedException {
		var body = json.createObjectNode().put("status", status);
		if (health != null) {
			body.set("health", health);
		}
		send("PUT", "/api/v1/runs/" + runId + "/workers/" + workerId, body);
	}

	public JsonNode postK6Summary(UUID runId, String scope, JsonNode summary) throws IOException, InterruptedException {
		return send("POST", "/api/v1/runs/" + runId + "/results/k6-summary?scope="
				+ URLEncoder.encode(scope, StandardCharsets.UTF_8), summary);
	}

	/** @param metrics {@code [{metricKey, scope, stat, value}]}; every metric key must be defined */
	public JsonNode postMetrics(UUID runId, JsonNode metrics) throws IOException, InterruptedException {
		return send("POST", "/api/v1/runs/" + runId + "/metrics", metrics);
	}

	/** Keys of every metric the platform stores ({@code GET /api/v1/metric-definitions}). */
	public java.util.Set<String> metricKeys() throws IOException, InterruptedException {
		java.util.Set<String> keys = new java.util.HashSet<>();
		for (JsonNode d : send("GET", "/api/v1/metric-definitions", null)) {
			keys.add(d.path("key").asString());
		}
		return keys;
	}

	/** Mergeable results of one worker (see {@link MetricAccumulator}); answers the run-level metrics stored. */
	public JsonNode postPartials(UUID runId, String scope, JsonNode partial) throws IOException, InterruptedException {
		return send("POST", "/api/v1/runs/" + runId + "/results/partials?scope="
				+ URLEncoder.encode(scope, StandardCharsets.UTF_8), partial);
	}

	public void putEvidence(UUID runId, String phase, JsonNode payload) throws IOException, InterruptedException {
		send("PUT", "/api/v1/runs/" + runId + "/evidence/" + phase, payload);
	}

	/** Reads server-side evidence from the system under test; no control plane credentials are sent there. */
	public JsonNode fetchEvidence(String url) throws IOException, InterruptedException {
		HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(url))
				.timeout(Duration.ofSeconds(30)).header("Accept", "application/json").GET().build(),
				BodyHandlers.ofString());
		if (response.statusCode() / 100 != 2) {
			throw new ApiException("GET", url, response.statusCode(), null);
		}
		return json.readTree(response.body());
	}

	private JsonNode send(String method, String path, JsonNode body) throws IOException, InterruptedException {
		HttpRequest.Builder request = request(path);
		if (body == null) {
			request.method(method, BodyPublishers.noBody());
		}
		else {
			request.header("Content-Type", "application/json")
					.method(method, BodyPublishers.ofString(json.writeValueAsString(body)));
		}
		HttpResponse<String> response = http.send(request.build(), BodyHandlers.ofString());
		if (response.statusCode() / 100 != 2) {
			throw new ApiException(method, path, response.statusCode(), response.body());
		}
		String text = response.body();
		return text == null || text.isBlank() ? json.missingNode() : json.readTree(text);
	}

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(60))
				.header("Authorization", authorization).header("Accept", "application/json, */*");
	}

	public static String sha256(byte[] bytes) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
