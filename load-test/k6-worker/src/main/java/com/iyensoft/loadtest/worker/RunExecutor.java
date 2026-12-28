package com.iyensoft.loadtest.worker;

import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import com.iyensoft.loadtest.worker.core.ControlPlaneClient;
import com.iyensoft.loadtest.worker.core.Engine;
import com.iyensoft.loadtest.worker.core.MetricAccumulator;
import com.iyensoft.loadtest.worker.core.RunSupport;
import com.iyensoft.loadtest.worker.core.SecretResolver;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * k6 {@link Engine}: downloads the scenario files, writes the wrapper test, resolves secrets into the k6 process
 * environment, runs k6 on this worker's execution segment and reports the outcome and the end-of-test summary.
 */
public class RunExecutor implements Engine {

	private static final Logger LOG = System.getLogger(RunExecutor.class.getName());

	/** k6 exit code when thresholds were crossed. */
	static final int THRESHOLDS_FAILED = 99;
	static final String RECORDING = "recording.har";

	private final WorkerConfig config;
	private final ControlPlaneClient api;
	private final RunSupport support;
	private final JsonMapper json;
	private final Map<String, String> baseEnvironment;
	private final String k6Version;

	public RunExecutor(WorkerConfig config, ControlPlaneClient api, SecretResolver secrets, JsonMapper json,
			Map<String, String> environment) {
		this(config, api, secrets, json, environment, "unknown");
	}

	public RunExecutor(WorkerConfig config, ControlPlaneClient api, SecretResolver secrets, JsonMapper json,
			Map<String, String> environment, String k6Version) {
		this.config = config;
		this.api = api;
		this.support = new RunSupport(config.settings(), api, secrets, json);
		this.json = json;
		this.baseEnvironment = environment;
		this.k6Version = k6Version;
	}

	@Override
	public String kind() {
		return "k6";
	}

	@Override
	public String toolVersion() {
		return k6Version;
	}

	@Override
	public Outcome execute(UUID workerId, JsonNode assignment, AssignmentLookup lookup) throws InterruptedException {
		UUID runId = UUID.fromString(assignment.path("runId").asString());
		int runNumber = assignment.path("runNumber").asInt();
		Instant started = Instant.now();
		ObjectNode health = json.createObjectNode();
		health.put("executionSegment", assignment.path("executionSegment").asString())
				.put("engineVus", assignment.path("engineVus").asInt());
		try {
			JsonNode configuration = assignment.path("configuration");
			WorkloadScheduler.Plan plan = WorkloadScheduler.plan(configuration, runNumber,
					assignment.path("engineVus").asInt(), json);
			Path dir = prepare(runNumber, runId, plan);
			Map<String, String> environment = environment(configuration, plan);

			boolean evidence = assignment.path("captureEvidence").asBoolean(false);
			String evidenceUrl = configuration.path("environment").path("evidenceUrl").asString(null);
			if (evidence) {
				support.captureEvidence(runId, evidenceUrl, "before");
			}
			MetricAccumulator stats = new MetricAccumulator();
			K6SampleStream samples = new K6SampleStream(stats, storedMetrics(), json);
			if (!support.awaitStart(runId, workerId, runNumber, health, lookup)) {
				return Outcome.ABORTED;
			}
			support.startCapacity(stats);

			List<String> command = command(assignment, dir);
			LOG.log(Level.INFO, "run #{0}: starting k6 segment {1} of {2} engine VUs in {3}", runNumber,
					assignment.path("executionSegment").asString(), assignment.path("engineVus").asInt(), dir);
			ProcessBuilder pb = new ProcessBuilder(command).directory(dir.toFile())
					.redirectError(dir.resolve("k6-output.txt").toFile());
			pb.environment().clear();
			pb.environment().putAll(environment);
			Instant loadStarted = Instant.now();
			Process k6 = pb.start();
			samples.start(k6.getInputStream(), dir.resolve("k6-stdout.txt"));
			api.updateRunWorker(runId, workerId, "running", health);
			while (!k6.waitFor(config.poll().toMillis(), TimeUnit.MILLISECONDS)) {
				if (lookup.current() == null) {
					LOG.log(Level.WARNING, "run #{0} is no longer assigned to this worker; stopping k6", runNumber);
					stop(k6);
					return Outcome.ABORTED;
				}
			}
			int exit = k6.exitValue();
			if (!samples.await(30_000)) {
				LOG.log(Level.WARNING, "run #{0}: the k6 sample stream had not ended 30 s after k6", runNumber);
			}
			double loadSeconds = Duration.between(loadStarted, Instant.now()).toMillis() / 1000.0;
			health.put("exitCode", exit).put("durationSeconds", Duration.between(started, Instant.now()).toSeconds())
					.put("samplePoints", samples.points()).put("sampleParseErrors", samples.parseErrors());
			LOG.log(Level.INFO, "run #{0}: k6 exited with {1}", runNumber, exit);

			Path summary = dir.resolve("summary.json");
			if (Files.isRegularFile(summary)) {
				JsonNode imported = api.postK6Summary(runId, "worker:" + config.name(), json.readTree(summary.toFile()));
				health.put("metricsStored", imported.path("stored").asInt());
			}
			support.postPartials(runId, health, stats, loadSeconds);
			support.reportCapacity(runId, health, assignment.path("assignedVus").asInt(), stats);
			if (evidence) {
				health.put("evidenceWaitSeconds", awaitOtherWorkers(runNumber, lookup).toSeconds());
				support.captureEvidence(runId, evidenceUrl, "after");
			}
			if (exit == 0 || exit == THRESHOLDS_FAILED) {
				health.put("thresholdsPassed", exit == 0);
				api.updateRunWorker(runId, workerId, "finished", health);
				return exit == 0 ? Outcome.PASSED : Outcome.THRESHOLDS_FAILED;
			}
			health.put("error", "k6 exited with code " + exit + "; see k6-output.txt on worker " + config.name());
			api.updateRunWorker(runId, workerId, "failed", health);
			return Outcome.FAILED;
		}
		catch (IOException | RuntimeException e) {
			return support.fail(runId, workerId, runNumber, health, e);
		}
		finally {
			support.stopCapacity();
		}
	}

	@Override
	public JsonNode liveStats() {
		return support.liveStats();
	}

	/** Metrics the platform stores; {@code null} (accumulate everything) if the control plane cannot say. */
	private Set<String> storedMetrics() throws InterruptedException {
		if (api == null) {
			return null;
		}
		try {
			Set<String> keys = new HashSet<>(api.metricKeys());
			keys.add(RunSupport.DROPPED_ITERATIONS);
			keys.add(RunSupport.VUS);
			return keys;
		}
		catch (IOException | RuntimeException e) {
			LOG.log(Level.WARNING, "metric definitions unavailable, accumulating every k6 metric: {0}",
					e.getMessage());
			return null;
		}
	}

	Duration awaitOtherWorkers(int runNumber, AssignmentLookup lookup) throws InterruptedException {
		return support.awaitOtherWorkers(runNumber, lookup);
	}

	/** {@code work/run-<n>-<id>/<scenario>/<files>} plus the wrapper; the recording itself is not needed. */
	Path prepare(int runNumber, UUID runId, WorkloadScheduler.Plan plan) throws IOException, InterruptedException {
		Path dir = support.runDirectory(runNumber, runId);
		for (WorkloadScheduler.ScenarioPlan s : plan.scenarios()) {
			List<String> names = support.download(s.versionId(), dir.resolve(s.key()), n -> !n.equals(RECORDING));
			if (!names.contains(s.script())) {
				throw new IOException("scenario " + s.key() + ": script " + s.script() + " was not uploaded with "
						+ "its version; upload the scenario's files (multipart versions or recordings endpoint)");
			}
		}
		Files.writeString(dir.resolve(WorkloadScheduler.WRAPPER), plan.wrapper(), StandardCharsets.UTF_8);
		return dir;
	}

	/** The worker's own WORKER_* settings (including its password) never reach k6. */
	Map<String, String> environment(JsonNode configuration, WorkloadScheduler.Plan plan) {
		Map<String, String> env = new HashMap<>();
		baseEnvironment.forEach((k, v) -> {
			if (!k.startsWith(WorkerConfig.PREFIX)) {
				env.put(k, v);
			}
		});
		env.putAll(plan.environment());
		env.put("K6_NO_USAGE_REPORT", "true");
		for (RunSupport.SecretNeed need : plan.secrets()) {
			env.put(need.env(), support.resolve(configuration, need));
		}
		return env;
	}

	List<String> command(JsonNode assignment, Path dir) {
		// --quiet: without a TTY k6 prints progress lines to stdout, which would split the JSON sample stream
		List<String> command = new ArrayList<>(List.of(config.k6Binary(), "run", "--no-usage-report", "--quiet",
				"--execution-segment", assignment.path("executionSegment").asString(),
				"--execution-segment-sequence", assignment.path("executionSegmentSequence").asString(),
				"--summary-export", dir.resolve("summary.json").toString(),
				"--tag", "run_id=" + assignment.path("runId").asString(),
				"--tag", "worker=" + config.name(),
				"--out", "json=-"));
		if (config.k6Out() != null) {
			command.addAll(List.of("-o", config.k6Out()));
		}
		command.add(WorkloadScheduler.WRAPPER);
		return command;
	}

	/** k6 stops gracefully on an interrupt; it is killed if it has not ended after 30 seconds. */
	private static void stop(Process k6) throws InterruptedException {
		k6.destroy();
		if (!k6.waitFor(30, TimeUnit.SECONDS)) {
			k6.destroyForcibly();
		}
	}
}