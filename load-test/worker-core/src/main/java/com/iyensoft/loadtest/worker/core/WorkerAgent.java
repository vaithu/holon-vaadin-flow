package com.iyensoft.loadtest.worker.core;

import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Load generator agent: registers with the control plane, sends heartbeats, polls for assignments and runs each one
 * with its {@link Engine}.
 */
public final class WorkerAgent {

	private static final Logger LOG = System.getLogger(WorkerAgent.class.getName());

	/** File in the work directory touched after every accepted heartbeat; container health checks read it. */
	public static final String HEARTBEAT_FILE = ".heartbeat";

	private final WorkerSettings settings;
	private final ControlPlaneClient api;
	private final Engine engine;
	private final JsonMapper json;
	private final AtomicReference<UUID> workerId = new AtomicReference<>();
	private final AtomicReference<UUID> currentRun = new AtomicReference<>();
	/** Runs this process has handled, so a finished share is never started twice. */
	private final Set<UUID> handled = ConcurrentHashMap.newKeySet();

	public WorkerAgent(WorkerSettings settings, ControlPlaneClient api, Engine engine, JsonMapper json) {
		this.settings = settings;
		this.api = api;
		this.engine = engine;
		this.json = json;
	}

	public void run() throws InterruptedException {
		register();
		ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread t = new Thread(r, "heartbeat");
			t.setDaemon(true);
			return t;
		});
		heartbeat.scheduleWithFixedDelay(this::heartbeat, 0, settings.heartbeat().toMillis(), TimeUnit.MILLISECONDS);
		while (!Thread.currentThread().isInterrupted()) {
			try {
				for (JsonNode assignment : api.assignments(workerId.get())) {
					handle(assignment);
				}
			}
			catch (ControlPlaneClient.ApiException e) {
				if (e.status() == 404) {
					register();
				}
				else {
					LOG.log(Level.WARNING, "polling assignments failed: {0}", e.getMessage());
				}
			}
			catch (IOException | RuntimeException e) {
				LOG.log(Level.WARNING, "polling assignments failed: {0}", e.getMessage());
			}
			Thread.sleep(settings.poll().toMillis());
		}
	}

	private void handle(JsonNode assignment) throws InterruptedException {
		UUID runId = UUID.fromString(assignment.path("runId").asString());
		if (!handled.add(runId)) {
			return;
		}
		UUID id = workerId.get();
		String status = assignment.path("status").asString();
		if ("running".equals(status) || "ready".equals(status)) {
			// This share was prepared or started by an earlier process of this worker; its test is gone.
			LOG.log(Level.WARNING, "run #{0} was already {1} on this worker before a restart; reporting it failed",
					assignment.path("runNumber").asInt(), status);
			try {
				api.updateRunWorker(runId, id, "failed",
						json.createObjectNode().put("error", "worker restarted while the run was in progress"));
			}
			catch (IOException | RuntimeException e) {
				LOG.log(Level.WARNING, "could not report run #{0}: {1}", assignment.path("runNumber").asInt(),
						e.getMessage());
			}
			return;
		}
		currentRun.set(runId);
		try {
			JsonNode[] lastKnown = { assignment };
			Engine.Outcome outcome = engine.execute(id, assignment, () -> {
				lastKnown[0] = currentAssignment(id, runId, lastKnown[0]);
				return lastKnown[0];
			});
			LOG.log(Level.INFO, "run #{0} ended on this worker: {1}", assignment.path("runNumber").asInt(), outcome);
		}
		finally {
			currentRun.set(null);
		}
	}

	/** Transient control plane errors do not stop a running test; the last known assignment is kept. */
	private JsonNode currentAssignment(UUID id, UUID runId, JsonNode lastKnown) {
		try {
			for (JsonNode a : api.assignments(id)) {
				if (runId.toString().equals(a.path("runId").asString())) {
					return a;
				}
			}
			return null;
		}
		catch (IOException | RuntimeException e) {
			LOG.log(Level.WARNING, "could not check the assignment: {0}", e.getMessage());
			return lastKnown;
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return lastKnown;
		}
	}

	private void register() throws InterruptedException {
		long backoff = 1000;
		while (true) {
			try {
				JsonNode worker = api.register(settings.name(), engine.kind(), settings.host(), engine.toolVersion(),
						settings.maxVus());
				workerId.set(UUID.fromString(worker.path("id").asString()));
				LOG.log(Level.INFO, "registered as {0} ({1}), {2} {3}, maxVus {4}", settings.name(), workerId.get(),
						engine.kind(), engine.toolVersion(), settings.maxVus());
				return;
			}
			catch (IOException | RuntimeException e) {
				LOG.log(Level.WARNING, "registration failed, retrying in {0} ms: {1}", backoff, e.getMessage());
				Thread.sleep(backoff);
				backoff = Math.min(backoff * 2, 30_000);
			}
		}
	}

	private void heartbeat() {
		UUID id = workerId.get();
		if (id == null) {
			return;
		}
		try {
			ObjectNode health = json.createObjectNode();
			health.put(engine.kind(), engine.toolVersion()).put("busy", currentRun.get() != null)
					.put("systemLoadAverage", ManagementFactory.getOperatingSystemMXBean().getSystemLoadAverage())
					.put("availableProcessors", Runtime.getRuntime().availableProcessors());
			if (currentRun.get() != null) {
				health.put("runId", currentRun.get().toString());
				JsonNode live = engine.liveStats();
				if (live != null) {
					health.set("live", live);
				}
			}
			api.heartbeat(id, health);
			touchHeartbeatFile();
		}
		catch (IOException | RuntimeException e) {
			LOG.log(Level.WARNING, "heartbeat failed: {0}", e.getMessage());
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void touchHeartbeatFile() throws IOException {
		Path file = settings.workDir().resolve(HEARTBEAT_FILE);
		Files.createDirectories(settings.workDir());
		if (Files.exists(file)) {
			Files.setLastModifiedTime(file, FileTime.from(Instant.now()));
		}
		else {
			Files.writeString(file, "");
		}
	}
}
