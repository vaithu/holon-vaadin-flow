package com.iyensoft.loadtest.controlplane.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.iyensoft.loadtest.controlplane.definition.ExecutionSegments;
import com.iyensoft.loadtest.controlplane.definition.ScenarioDefinitionValidator;
import com.iyensoft.loadtest.controlplane.definition.WorkerAllocator;
import com.iyensoft.loadtest.controlplane.definition.WorkloadDefinitionValidator;
import com.iyensoft.loadtest.controlplane.definition.WorkloadShape;
import com.iyensoft.loadtest.controlplane.domain.Application;
import com.iyensoft.loadtest.controlplane.domain.ConflictException;
import com.iyensoft.loadtest.controlplane.domain.CredentialRef;
import com.iyensoft.loadtest.controlplane.domain.Environment;
import com.iyensoft.loadtest.controlplane.domain.EnvironmentKind;
import com.iyensoft.loadtest.controlplane.domain.NotFoundException;
import com.iyensoft.loadtest.controlplane.domain.RunStatus;
import com.iyensoft.loadtest.controlplane.domain.RunSummary;
import com.iyensoft.loadtest.controlplane.domain.RunWorker;
import com.iyensoft.loadtest.controlplane.domain.RunWorkerStatus;
import com.iyensoft.loadtest.controlplane.domain.Scenario;
import com.iyensoft.loadtest.controlplane.domain.ScenarioVersion;
import com.iyensoft.loadtest.controlplane.domain.Tenant;
import com.iyensoft.loadtest.controlplane.domain.TestRun;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;
import com.iyensoft.loadtest.controlplane.domain.Worker;
import com.iyensoft.loadtest.controlplane.domain.WorkerKind;
import com.iyensoft.loadtest.controlplane.domain.WorkerStatus;
import com.iyensoft.loadtest.controlplane.domain.WorkloadProfile;
import com.iyensoft.loadtest.controlplane.store.ApplicationStore;
import com.iyensoft.loadtest.controlplane.store.ResultStore;
import com.iyensoft.loadtest.controlplane.store.RunStore;
import com.iyensoft.loadtest.controlplane.store.WorkerStore;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Test execution management: creates runs with an immutable configuration snapshot, allocates workers, and
 * drives the pending, running, terminal lifecycle.
 */
@Service
@Transactional
public class RunService {

	public static final int CONFIGURATION_FORMAT_VERSION = 1;
	private static final Logger LOG = LoggerFactory.getLogger(RunService.class);
	private static final int MAX_LIST = 500;

	private final ApplicationService applications;
	private final ApplicationStore applicationStore;
	private final ScenarioService scenarios;
	private final ProfileService profiles;
	private final RunStore runs;
	private final WorkerStore workers;
	private final ResultStore results;
	private final WorkerProperties workerProperties;
	private final JsonMapper json;

	public RunService(ApplicationService applications, ApplicationStore applicationStore, ScenarioService scenarios,
			ProfileService profiles, RunStore runs, WorkerStore workers, ResultStore results,
			WorkerProperties workerProperties, JsonMapper json) {
		this.applications = applications;
		this.applicationStore = applicationStore;
		this.scenarios = scenarios;
		this.profiles = profiles;
		this.runs = runs;
		this.workers = workers;
		this.results = results;
		this.workerProperties = workerProperties;
		this.json = json;
	}

	@Transactional(readOnly = true)
	public List<RunSummary> list(String applicationKey, RunStatus status, Integer limit) {
		int max = limit == null ? 100 : Math.max(1, Math.min(limit, MAX_LIST));
		return runs.search(applicationKey, status, max);
	}

	@Transactional(readOnly = true)
	public TestRun get(UUID id) {
		return runs.findById(id).orElseThrow(() -> new NotFoundException("run " + id + " not found"));
	}

	@Transactional(readOnly = true)
	public TestRun getByNumber(long runNumber) {
		return runs.findByNumber(runNumber).orElseThrow(() -> new NotFoundException("run #" + runNumber + " not found"));
	}

	@Transactional(readOnly = true)
	public RunDetail detail(UUID id) {
		TestRun run = get(id);
		return new RunDetail(runs.findSummary(id).orElseThrow(), run.configuration(), runs.findWorkers(id),
				results.findEvidence(id), run.startAt());
	}

	// ------------------------------------------------------------------ create

	public RunSummary create(CreateRunInput in) {
		if (in == null) {
			throw new ValidationException("request body is required");
		}
		List<String> errors = new ArrayList<>();
		Inputs.text("applicationKey", in.applicationKey(), 64, errors);
		Inputs.text("environmentKey", in.environmentKey(), 64, errors);
		Inputs.text("profileKey", in.profileKey(), 64, errors);
		Inputs.optText("label", in.label(), 200, errors);
		if (in.scenarios() == null || in.scenarios().isEmpty()) {
			errors.add("scenarios must contain at least one scenario");
		} else {
			Set<String> seen = new HashSet<>();
			for (int i = 0; i < in.scenarios().size(); i++) {
				RunScenarioInput s = in.scenarios().get(i);
				if (s == null || s.scenarioKey() == null) {
					errors.add("scenarios[" + i + "].scenarioKey is required");
				} else if (!seen.add(s.scenarioKey())) {
					errors.add("scenarios[" + i + "]: scenario '" + s.scenarioKey() + "' is listed twice");
				}
				if (s != null && s.weight() != null && s.weight() <= 0) {
					errors.add("scenarios[" + i + "].weight must be positive");
				}
			}
		}
		if (in.browserUsers() != null && (in.browserUsers() < 0
				|| in.browserUsers() > WorkloadDefinitionValidator.MAX_BROWSER_USERS)) {
			errors.add("browserUsers must be between 0 and " + WorkloadDefinitionValidator.MAX_BROWSER_USERS);
		}
		ValidationException.throwIfAny(errors);

		Application app = applications.get(in.applicationKey());
		Environment env = applications.environment(app.key(), in.environmentKey());
		WorkloadProfile profile = profiles.get(in.profileKey());
		WorkloadShape shape = WorkloadDefinitionValidator.validate(profile.definition());

		if (env.kind() == EnvironmentKind.PRODUCTION && !Boolean.TRUE.equals(in.confirmProduction())) {
			throw new ConflictException("environment '" + env.key()
					+ "' is production; set confirmProduction=true to run read-only scenarios against it");
		}

		List<ResolvedScenario> resolved = new ArrayList<>();
		for (RunScenarioInput s : in.scenarios()) {
			Scenario scenario = scenarios.get(app.key(), s.scenarioKey());
			if (scenario.latestVersion() == null) {
				throw new ConflictException("scenario '" + scenario.key() + "' has no version yet");
			}
			int number = s.version() == null ? scenario.latestVersion() : s.version();
			ScenarioVersion version = scenarios.version(app.key(), scenario.key(), number);
			if (scenario.modifiesData() && !env.allowDestructive()) {
				throw new ConflictException("scenario '" + scenario.key() + "' modifies data but environment '"
						+ env.key() + "' does not allow destructive tests");
			}
			WorkerKind engine = ScenarioDefinitionValidator.validate(version.definition(), scenario.modifiesData());
			resolved.add(new ResolvedScenario(scenario, version, s.weight() == null ? 1 : s.weight(), engine));
		}
		int browserUsers = in.browserUsers() != null ? in.browserUsers() : shape.browserUsers();
		boolean anyBrowser = resolved.stream().anyMatch(r -> r.engine() == WorkerKind.PLAYWRIGHT);
		if (anyBrowser && browserUsers == 0) {
			throw new ValidationException("the run has Playwright scenarios but browserUsers is 0; "
					+ "set browserUsers on the run or in profile '" + profile.key() + "'");
		}
		if (!anyBrowser) {
			browserUsers = 0;
		}
		JsonNode distribution = profile.definition().path("tenantDistribution");
		if (distribution.isObject() && !distribution.isEmpty()) {
			Set<String> known = new HashSet<>();
			applicationStore.findTenants(env.id()).forEach(t -> known.add(t.key()));
			List<String> unknown = distribution.propertyNames().stream().filter(k -> !known.contains(k)).toList();
			if (!unknown.isEmpty()) {
				throw new ValidationException("profile '" + profile.key() + "' distributes load to tenants " + unknown
						+ " that environment '" + env.key() + "' does not define");
			}
		}

		ObjectNode config = snapshot(app, env, profile, shape, browserUsers, resolved);
		TestRun run = runs.insert(env.id(), profile.id(), blankToNull(in.label()), config, Inputs.currentUser());
		for (ResolvedScenario r : resolved) {
			runs.addScenario(run.id(), r.version().id(), r.weight());
		}
		LOG.info("run created run={} app={} env={} profile={} peakVus={} browserUsers={} by={}", run.runNumber(),
				app.key(), env.key(), profile.key(), shape.peakVus(), browserUsers, run.requestedBy());
		return runs.findSummary(run.id()).orElseThrow();
	}

	private record ResolvedScenario(Scenario scenario, ScenarioVersion version, int weight, WorkerKind engine) {
	}

	/** Everything a worker needs, frozen at creation so later edits never change what a run measured. */
	private ObjectNode snapshot(Application app, Environment env, WorkloadProfile profile, WorkloadShape shape,
			int browserUsers, List<ResolvedScenario> resolved) {
		ObjectNode root = json.createObjectNode();
		root.put("formatVersion", CONFIGURATION_FORMAT_VERSION);
		root.putObject("application").put("key", app.key()).put("name", app.name());

		ObjectNode e = root.putObject("environment");
		e.put("key", env.key()).put("name", env.name()).put("kind", env.kind().value()).put("baseUrl", env.baseUrl())
				.put("evidenceUrl", env.evidenceUrl()).put("metricsUrl", env.metricsUrl())
				.put("allowDestructive", env.allowDestructive());
		ArrayNode credentials = e.putArray("credentials");
		for (CredentialRef c : applicationStore.findCredentials(env.id())) {
			credentials.addObject().put("purpose", c.purpose().value()).put("username", c.username())
					.put("secretRef", c.secretRef());
		}
		ArrayNode tenants = e.putArray("tenants");
		for (Tenant t : applicationStore.findTenants(env.id())) {
			tenants.addObject().put("key", t.key()).put("name", t.name()).put("userCount", t.userCount());
		}

		ObjectNode w = root.putObject("workload");
		w.put("profileKey", profile.key()).put("kind", profile.kind().value())
				.put("executor", shape.executor()).put("peakVus", shape.peakVus())
				.put("durationSeconds", shape.durationSeconds()).put("browserUsers", browserUsers);
		w.set("definition", profile.definition());

		ArrayNode list = root.putArray("scenarios");
		for (ResolvedScenario r : resolved) {
			ObjectNode s = list.addObject();
			s.put("key", r.scenario().key()).put("version", r.version().version())
					.put("versionId", r.version().id().toString()).put("weight", r.weight())
					.put("engine", r.engine().value()).put("modifiesData", r.scenario().modifiesData());
			s.set("definition", r.version().definition());
		}
		return root;
	}

	// ------------------------------------------------------------------ lifecycle

	/**
	 * Allocates healthy workers per engine (k6 gets the profile's virtual users, Playwright the run's browser
	 * users), then marks the run running.
	 */
	public RunDetail start(UUID id) {
		TestRun run = runs.lock(id).orElseThrow(() -> new NotFoundException("run " + id + " not found"));
		if (run.status() != RunStatus.PENDING) {
			throw new ConflictException("run #" + run.runNumber() + " is " + run.status().value()
					+ "; only pending runs can be started");
		}
		JsonNode config = run.configuration();
		int peakVus = config.path("workload").path("peakVus").asInt(0);
		Map<WorkerKind, Integer> vusByEngine = vusByEngine(config);

		List<UUID> busy = new ArrayList<>();
		for (Map.Entry<WorkerKind, Integer> entry : vusByEngine.entrySet()) {
			if (entry.getValue() == 0) {
				continue;
			}
			List<Worker> available = workers.lockAvailable(entry.getKey(), workerProperties.heartbeatTimeoutSeconds());
			if (available.isEmpty()) {
				throw new ConflictException("no healthy " + entry.getKey().value() + " worker is online");
			}
			List<WorkerAllocator.Capacity> capacities = available.stream()
					.map(w -> new WorkerAllocator.Capacity(w.id(), w.name(),
							w.maxVus() == null ? workerProperties.defaultMaxVus() : w.maxVus()))
					.toList();
			for (Map.Entry<UUID, Integer> share : WorkerAllocator.allocate(entry.getValue(), capacities).entrySet()) {
				runs.assignWorker(id, share.getKey(), share.getValue());
				busy.add(share.getKey());
			}
		}
		workers.setStatus(busy, WorkerStatus.ONLINE, WorkerStatus.BUSY);
		if (!runs.transition(id, List.of(RunStatus.PENDING), RunStatus.RUNNING, null)) {
			throw new ConflictException("run #" + run.runNumber() + " changed state concurrently");
		}
		LOG.info("run started run={} peakVus={} allocation={}", run.runNumber(), peakVus, vusByEngine);
		return detail(id);
	}

	/**
	 * Virtual users per engine: the profile's peak VUs drive the k6 scenarios (weights split them between those
	 * scenarios inside k6) and {@code workload.browserUsers} drives the Playwright scenarios. Real browsers cost
	 * two to three orders of magnitude more than protocol VUs, so the two are sized independently instead of
	 * splitting one number.
	 */
	static Map<WorkerKind, Integer> vusByEngine(JsonNode config) {
		Map<WorkerKind, Integer> result = new EnumMap<>(WorkerKind.class);
		for (JsonNode s : config.path("scenarios")) {
			WorkerKind kind = WorkerKind.of(s.path("engine").asString());
			int vus = kind == WorkerKind.PLAYWRIGHT ? config.path("workload").path("browserUsers").asInt(0)
					: config.path("workload").path("peakVus").asInt(0);
			result.put(kind, vus);
		}
		return result;
	}

	public RunSummary complete(UUID id, CompleteRunInput in) {
		if (in == null || in.status() == null) {
			throw new ValidationException("status is required");
		}
		if (in.status() != RunStatus.PASSED && in.status() != RunStatus.FAILED && in.status() != RunStatus.ERROR) {
			throw new ValidationException("status must be passed, failed or error; use abort to stop a run");
		}
		List<String> errors = new ArrayList<>();
		Inputs.optText("reason", in.reason(), 2000, errors);
		ValidationException.throwIfAny(errors);
		return finish(id, List.of(RunStatus.RUNNING), in.status(), in.reason(), RunWorkerStatus.FINISHED);
	}

	public RunSummary abort(UUID id, String reason) {
		String why = reason == null || reason.isBlank() ? "aborted by " + Inputs.currentUser() : reason;
		return finish(id, List.of(RunStatus.PENDING, RunStatus.RUNNING), RunStatus.ABORTED, why,
				RunWorkerStatus.FAILED);
	}

	private RunSummary finish(UUID id, List<RunStatus> from, RunStatus to, String reason,
			RunWorkerStatus workerEnd) {
		TestRun run = runs.lock(id).orElseThrow(() -> new NotFoundException("run " + id + " not found"));
		if (!from.contains(run.status())) {
			throw new ConflictException("run #" + run.runNumber() + " is " + run.status().value() + "; cannot move to "
					+ to.value());
		}
		runs.transition(id, from, to, reason);
		runs.finishActiveWorkers(id, workerEnd);
		workers.setStatus(runs.findWorkerIds(id), WorkerStatus.BUSY, WorkerStatus.ONLINE);
		LOG.info("run finished run={} status={} reason={}", run.runNumber(), to.value(), reason);
		return runs.findSummary(id).orElseThrow();
	}

	// ------------------------------------------------------------------ worker side

	@Transactional(readOnly = true)
	public List<Assignment> assignments(UUID workerId) {
		List<Assignment> result = new ArrayList<>();
		for (TestRun r : runs.findAssignments(workerId)) {
			result.add(assignment(r, workerId, runs.findWorkers(r.id())));
		}
		return result;
	}

	/**
	 * Slices are fixed by the allocation at start (ordered by worker name), so every worker of an engine computes
	 * the same sequence even if a peer has failed since.
	 */
	static Assignment assignment(TestRun run, UUID workerId, List<RunWorker> all) {
		RunWorker me = all.stream().filter(w -> w.workerId().equals(workerId)).findFirst()
				.orElseThrow(() -> new NotFoundException("worker " + workerId + " is not assigned to run #"
						+ run.runNumber()));
		List<RunWorker> peers = all.stream().filter(w -> w.kind() == me.kind())
				.sorted(Comparator.comparing(RunWorker::workerName).thenComparing(RunWorker::workerId)).toList();
		int index = peers.indexOf(me);
		ExecutionSegments.Slice slice = ExecutionSegments.of(peers.stream().map(RunWorker::assignedVus).toList())
				.get(index);
		RunWorker evidence = all.stream()
				.min(Comparator.comparing((RunWorker w) -> w.kind() != WorkerKind.K6)
						.thenComparing(RunWorker::workerName).thenComparing(RunWorker::workerId))
				.orElseThrow();
		int otherWorkersActive = (int) all.stream()
				.filter(w -> !w.workerId().equals(workerId) && !w.status().terminal()).count();
		Long startsInMillis = run.startAt() == null ? null
				: Duration.between(Instant.now(), run.startAt()).toMillis();
		return new Assignment(run.id(), run.runNumber(), me.assignedVus(), run.configuration(), me.kind(),
				peers.stream().mapToInt(RunWorker::assignedVus).sum(), slice.segment(), slice.sequence(), index,
				peers.size(), evidence.workerId().equals(workerId), me.status(), otherWorkersActive, run.startAt(),
				startsInMillis);
	}

	public void updateWorker(UUID runId, UUID workerId, RunWorkerUpdate in) {
		if (in == null || in.status() == null) {
			throw new ValidationException("status is required");
		}
		if (in.status() == RunWorkerStatus.ASSIGNED) {
			throw new ValidationException("status must be ready, running, finished or failed");
		}
		if (in.health() != null && !in.health().isObject()) {
			throw new ValidationException("health must be an object");
		}
		// Lock the run so concurrent final reports of the last two workers cannot both miss completion.
		TestRun run = runs.lock(runId).orElseThrow(() -> new NotFoundException("run " + runId + " not found"));
		if (run.status() != RunStatus.RUNNING) {
			throw new ConflictException("run #" + run.runNumber() + " is " + run.status().value());
		}
		if (!runs.updateWorker(runId, workerId, in.status(), in.health())) {
			throw new NotFoundException("worker " + workerId + " is not assigned to run #" + run.runNumber());
		}
		if (in.status() == RunWorkerStatus.FAILED) {
			LOG.warn("worker failed during run run={} worker={} health={}", run.runNumber(), workerId, in.health());
		}
		if (in.status() == RunWorkerStatus.READY) {
			scheduleStartIfAllReady(run);
		}
		completeIfAllWorkersDone(runId);
	}

	/**
	 * Sets the coordinated start once every worker of the run is ready. The delay lets each waiting worker learn
	 * the start time (they poll every second while ready) before it arrives.
	 */
	private void scheduleStartIfAllReady(TestRun run) {
		if (run.startAt() != null) {
			return;
		}
		List<RunWorker> all = runs.findWorkers(run.id());
		if (all.stream().allMatch(w -> w.status() == RunWorkerStatus.READY)) {
			Instant startAt = Instant.now().plusSeconds(workerProperties.startDelaySeconds());
			if (runs.setStartAt(run.id(), startAt)) {
				LOG.info("run workers ready run={} workers={} startAt={}", run.runNumber(), all.size(), startAt);
			}
		}
	}

	/**
	 * Ends runs whose workers did not all become ready in time; a partial start would apply less load than
	 * requested. Returns the number of runs ended.
	 */
	public int failRunsNotReadyInTime() {
		int ended = 0;
		for (UUID id : runs.findStartTimedOut(workerProperties.readyTimeoutSeconds())) {
			TestRun run = runs.lock(id).orElse(null);
			if (run == null || run.status() != RunStatus.RUNNING || run.startAt() != null) {
				continue;
			}
			List<String> notReady = runs.findWorkers(id).stream()
					.filter(w -> w.status() != RunWorkerStatus.READY).map(RunWorker::workerName).toList();
			finish(id, List.of(RunStatus.RUNNING), RunStatus.ERROR, "worker(s) not ready within "
					+ workerProperties.readyTimeoutSeconds() + "s: " + notReady, RunWorkerStatus.FAILED);
			ended++;
		}
		return ended;
	}

	/**
	 * Ends a running run once every assigned worker has reported a final state: error if any worker failed,
	 * failed if any worker's thresholds were crossed ({@code health.thresholdsPassed = false}), passed otherwise.
	 * Returns true if the run was completed.
	 */
	public boolean completeIfAllWorkersDone(UUID runId) {
		TestRun run = runs.lock(runId).orElse(null);
		if (run == null || run.status() != RunStatus.RUNNING) {
			return false;
		}
		List<RunWorker> all = runs.findWorkers(runId);
		List<String> failed = all.stream().filter(w -> w.status() == RunWorkerStatus.FAILED)
				.map(RunWorker::workerName).toList();
		boolean loadStarted = run.startAt() != null || all.stream()
				.anyMatch(w -> w.status() == RunWorkerStatus.RUNNING || w.status() == RunWorkerStatus.FINISHED);
		if (!failed.isEmpty() && !loadStarted) {
			// the others would wait at the start barrier for a worker that will never be ready
			finish(runId, List.of(RunStatus.RUNNING), RunStatus.ERROR,
					"worker(s) failed before the coordinated start: " + failed, RunWorkerStatus.FAILED);
			return true;
		}
		if (all.isEmpty() || all.stream().anyMatch(w -> !w.status().terminal())) {
			return false;
		}
		List<String> crossed = all.stream()
				.filter(w -> w.health() != null && w.health().path("thresholdsPassed").isBoolean()
						&& !w.health().path("thresholdsPassed").booleanValue())
				.map(RunWorker::workerName).toList();
		String saturation = saturationNote(all);
		if (!failed.isEmpty()) {
			finish(runId, List.of(RunStatus.RUNNING), RunStatus.ERROR, "worker(s) failed: " + failed + saturation,
					RunWorkerStatus.FAILED);
		}
		else if (!crossed.isEmpty()) {
			finish(runId, List.of(RunStatus.RUNNING), RunStatus.FAILED, "thresholds crossed on " + crossed + saturation,
					RunWorkerStatus.FINISHED);
		}
		else {
			finish(runId, List.of(RunStatus.RUNNING), RunStatus.PASSED, "all workers finished" + saturation,
					RunWorkerStatus.FINISHED);
		}
		return true;
	}

	/**
	 * A saturated load generator applies less load than requested and adds its own latency, so the run's results
	 * understate what the application can do (spec section 9). Workers report it in {@code health.capacity}.
	 */
	static String saturationNote(List<RunWorker> all) {
		List<String> saturated = all.stream()
				.filter(w -> w.health() != null && w.health().path("capacity").path("saturated").asBoolean(false))
				.map(RunWorker::workerName).toList();
		return saturated.isEmpty() ? ""
				: "; WARNING load generator saturated on " + saturated + ", results may understate the application";
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s;
	}
}
