package com.iyensoft.loadtest.worker.core;

import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Steps every engine performs around its test: files, secrets, evidence and state reports. */
public class RunSupport {

	private static final Logger LOG = System.getLogger(RunSupport.class.getName());

	/** Environment-style name a scenario reads a secret under. */
	public static final Pattern ENV_NAME = Pattern.compile("^[A-Z][A-Z0-9_]{0,63}$");
	/** A plain file name: scenario artifacts and script references. */
	public static final Pattern FILE_NAME = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$");

	/** A secret a scenario declares: read under {@code env}, taken from the run environment's credential. */
	public record SecretNeed(String env, String credential) {
	}

	private final WorkerSettings settings;
	private final ControlPlaneClient api;
	private final SecretResolver secrets;
	private final JsonMapper json;
	private volatile CapacityMonitor capacity;
	private volatile MetricAccumulator live;

	/** k6 metric names read from the sample stream for capacity reporting. */
	public static final String DROPPED_ITERATIONS = "dropped_iterations";
	public static final String VUS = "vus";
	/** Assignment poll interval while waiting for the coordinated start. */
	static final long START_POLL_MILLIS = 500;

	public RunSupport(WorkerSettings settings, ControlPlaneClient api, SecretResolver secrets, JsonMapper json) {
		this.settings = settings;
		this.api = api;
		this.secrets = secrets;
		this.json = json;
	}

	public WorkerSettings settings() {
		return settings;
	}

	public ControlPlaneClient api() {
		return api;
	}

	public JsonMapper json() {
		return json;
	}

	/** {@code definition.secrets[{env, credential}]} of one scenario, validated. */
	public static List<SecretNeed> secretNeeds(String scenarioKey, JsonNode definition) {
		List<SecretNeed> needs = new ArrayList<>();
		for (JsonNode s : definition.path("secrets")) {
			String env = s.path("env").asString("");
			if (!ENV_NAME.matcher(env).matches() || env.startsWith(WorkerSettings.PREFIX)) {
				throw new IllegalArgumentException("scenario " + scenarioKey + ": invalid secret env '" + env + "'");
			}
			needs.add(new SecretNeed(env, s.path("credential").asString()));
		}
		return needs;
	}

	/** Resolves a secret need through the credential of that purpose in the run's environment snapshot. */
	public String resolve(JsonNode configuration, SecretNeed need) {
		JsonNode credential = null;
		for (JsonNode c : configuration.path("environment").path("credentials")) {
			if (need.credential().equals(c.path("purpose").asString())) {
				credential = c;
			}
		}
		if (credential == null) {
			throw new IllegalArgumentException("the run environment has no '" + need.credential()
					+ "' credential for " + need.env());
		}
		return secrets.resolve(credential.path("secretRef").asString());
	}

	/** An empty {@code work/run-<n>-<id>} directory. */
	public Path runDirectory(int runNumber, UUID runId) throws IOException {
		Path dir = settings.workDir().toAbsolutePath().resolve("run-" + runNumber + "-" + runId);
		deleteRecursively(dir);
		Files.createDirectories(dir);
		return dir;
	}

	/**
	 * Downloads the artifacts of a scenario version into {@code target}, verifying their checksums. Names that are
	 * not plain file names are skipped, and so are those {@code accept} rejects.
	 *
	 * @return the names downloaded
	 */
	public List<String> download(String versionId, Path target, Predicate<String> accept)
			throws IOException, InterruptedException {
		List<String> names = new ArrayList<>();
		for (JsonNode artifact : api.artifacts(versionId)) {
			String name = artifact.path("name").asString();
			if (!FILE_NAME.matcher(name).matches() || !accept.test(name)) {
				continue;
			}
			api.download(versionId, name, artifact.path("sha256").asString(null), target.resolve(name));
			names.add(name);
		}
		return names;
	}

	/**
	 * The "after" snapshot must include the work of every worker, so the evidence worker (which keeps the run open
	 * by not yet reporting its own final state) waits until the others have finished or failed.
	 */
	public Duration awaitOtherWorkers(int runNumber, Engine.AssignmentLookup lookup) throws InterruptedException {
		Instant start = Instant.now();
		Instant deadline = start.plus(settings.evidenceWait());
		while (true) {
			JsonNode current = lookup.current();
			int active = current == null ? 0 : current.path("otherWorkersActive").asInt(0);
			if (active == 0) {
				break;
			}
			if (Instant.now().isAfter(deadline)) {
				LOG.log(Level.WARNING, "run #{0}: {1} other worker(s) still active after {2}; capturing evidence anyway",
						runNumber, active, settings.evidenceWait());
				break;
			}
			Thread.sleep(settings.poll().toMillis());
		}
		// let the application finish requests that were in flight when the last load generator stopped
		Thread.sleep(2000);
		return Duration.between(start, Instant.now());
	}

	/**
	 * Coordinated start: reports {@code ready} and waits until the control plane has set the run's start time (once
	 * every worker of the run is ready), then sleeps until that moment. The wait uses the relative
	 * {@code startsInMillis} of the assignment, so clocks of different hosts need not agree.
	 *
	 * @return {@code false} if the run is no longer assigned to this worker (aborted, or not every worker became
	 *         ready in time)
	 */
	public boolean awaitStart(UUID runId, UUID workerId, int runNumber, ObjectNode health,
			Engine.AssignmentLookup lookup) throws IOException, InterruptedException {
		api.updateRunWorker(runId, workerId, "ready", health);
		Instant readyAt = Instant.now();
		long check = Math.min(START_POLL_MILLIS, settings.poll().toMillis());
		while (true) {
			JsonNode current = lookup.current();
			if (current == null) {
				LOG.log(Level.WARNING, "run #{0} was withdrawn while this worker waited for the coordinated start",
						runNumber);
				return false;
			}
			JsonNode startsIn = current.path("startsInMillis");
			if (startsIn.isNumber()) {
				long millis = startsIn.asLong();
				if (millis > 0) {
					Thread.sleep(millis);
				}
				health.put("readyWaitMillis", Duration.between(readyAt, Instant.now()).toMillis())
						.put("startLateMillis", Math.max(0, -millis));
				LOG.log(Level.INFO, "run #{0}: coordinated start (waited {1} ms for the other workers)", runNumber,
						health.path("readyWaitMillis").asLong());
				return true;
			}
			Thread.sleep(check);
		}
	}

	/** Starts measuring this generator's capacity for the run; {@code live} feeds engine statistics to heartbeats. */
	public CapacityMonitor startCapacity(MetricAccumulator live) {
		stopCapacity();
		CapacityMonitor monitor = new CapacityMonitor(settings.cpuSaturation(), 1000);
		this.capacity = monitor;
		this.live = live;
		return monitor;
	}

	public void stopCapacity() {
		CapacityMonitor monitor = capacity;
		capacity = null;
		live = null;
		if (monitor != null) {
			monitor.close();
		}
	}

	/**
	 * Current generator load for heartbeats while a run is in progress: CPU, memory, and from the engine's sample
	 * stream the dropped iterations and active VUs so far; {@code null} between runs.
	 */
	public ObjectNode liveStats() {
		CapacityMonitor monitor = capacity;
		if (monitor == null) {
			return null;
		}
		ObjectNode out = CapacityMonitor.current(json, monitor.latest());
		MetricAccumulator stats = live;
		if (stats != null) {
			if (stats.kind(DROPPED_ITERATIONS) != null) {
				out.put("droppedIterations", (long) stats.total(DROPPED_ITERATIONS));
			}
			if (stats.kind(VUS) != null) {
				out.put("vus", (long) stats.total(VUS));
			}
		}
		return out;
	}

	/**
	 * Adds {@code health.capacity} (see {@link CapacityMonitor#summary}) and stores the generator's CPU and memory as
	 * {@code worker_cpu_usage} and {@code worker_memory_usage} in scope {@code worker:<name>}. Dropped iterations are
	 * a warning rather than a saturation verdict: a slow system under test causes them as well.
	 */
	public ObjectNode reportCapacity(UUID runId, ObjectNode health, int assignedVus, MetricAccumulator stats) {
		CapacityMonitor monitor = capacity;
		if (monitor == null) {
			return null;
		}
		monitor.sample();
		ObjectNode summary = monitor.summary(json, assignedVus);
		long dropped = stats == null ? 0 : (long) stats.total(DROPPED_ITERATIONS);
		summary.put("droppedIterations", dropped);
		if (dropped > 0) {
			summary.putArray("warnings").add(dropped + " dropped iterations: the generator or the system under test"
					+ " could not keep up with the arrival rate");
		}
		health.set("capacity", summary);
		ArrayNode metrics = json.createArrayNode();
		String scope = "worker:" + settings.name();
		for (String[] stat : new String[][] { { "cpuAvg", "avg" }, { "cpuP90", "p90" }, { "cpuMax", "max" } }) {
			if (summary.has(stat[0])) {
				metrics.addObject().put("metricKey", "worker_cpu_usage").put("scope", scope).put("stat", stat[1])
						.put("value", summary.path(stat[0]).asDouble());
			}
		}
		if (summary.has("memMaxBytes")) {
			metrics.addObject().put("metricKey", "worker_memory_usage").put("scope", scope).put("stat", "max")
					.put("value", summary.path("memMaxBytes").asDouble());
		}
		if (!metrics.isEmpty()) {
			try {
				api.postMetrics(runId, metrics);
			}
			catch (IOException | RuntimeException e) {
				LOG.log(Level.WARNING, "could not store the generator capacity metrics: {0}", e.getMessage());
			}
			catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
		return summary;
	}

	/** Uploads this worker's mergeable results; the control plane merges all workers into scope {@code run}. */
	public void postPartials(UUID runId, ObjectNode health, MetricAccumulator stats, double durationSeconds) {
		if (stats == null || stats.isEmpty()) {
			return;
		}
		try {
			JsonNode merged = api.postPartials(runId, "worker:" + settings.name(), stats.toPartial(json,
					durationSeconds));
			health.put("runMetricsMerged", merged.path("stored").asInt());
		}
		catch (IOException | RuntimeException e) {
			LOG.log(Level.WARNING, "could not upload mergeable results: {0}", e.getMessage());
			health.put("partialsError", String.valueOf(e.getMessage()));
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/** Copies server-side evidence of the system under test to the run; failures are logged, not fatal. */
	public void captureEvidence(UUID runId, String url, String phase) {
		if (url == null || url.isBlank()) {
			return;
		}
		try {
			api.putEvidence(runId, phase, api.fetchEvidence(url));
		}
		catch (IOException | RuntimeException e) {
			LOG.log(Level.WARNING, "evidence ''{0}'' could not be captured: {1}", phase, e.getMessage());
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/** Reports this worker's share as failed; a failing report is only logged. */
	public Engine.Outcome fail(UUID runId, UUID workerId, int runNumber, ObjectNode health, Exception cause) {
		LOG.log(Level.ERROR, "run #" + runNumber + " failed on this worker: " + cause.getMessage(), cause);
		health.put("error", String.valueOf(cause.getMessage()));
		try {
			api.updateRunWorker(runId, workerId, "failed", health);
		}
		catch (IOException | RuntimeException report) {
			LOG.log(Level.WARNING, "could not report the failure of run #{0}: {1}", runNumber, report.getMessage());
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		return Engine.Outcome.FAILED;
	}

	public static void deleteRecursively(Path dir) throws IOException {
		if (!Files.exists(dir)) {
			return;
		}
		try (Stream<Path> paths = Files.walk(dir)) {
			for (Path p : paths.sorted(Comparator.reverseOrder()).toList()) {
				Files.delete(p);
			}
		}
	}
}
