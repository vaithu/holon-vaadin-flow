package com.iyensoft.loadtest.browser;

import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import com.iyensoft.loadtest.playwright.BrowserScenario;
import com.iyensoft.loadtest.playwright.DataSet;
import com.iyensoft.loadtest.playwright.PageProbe;
import com.iyensoft.loadtest.playwright.ScenarioSession;
import com.iyensoft.loadtest.worker.core.ControlPlaneClient;
import com.iyensoft.loadtest.worker.core.Engine;
import com.iyensoft.loadtest.worker.core.RunSupport;
import com.iyensoft.loadtest.worker.core.SecretResolver;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Playwright {@link Engine}: downloads each scenario's JAR and data, loads its {@link BrowserScenario}, and runs this
 * worker's browser users for the workload's duration. Playwright is not thread-safe, so every browser user is a
 * thread with its own Playwright connection and browser; every iteration gets a fresh browser context (cookies,
 * storage and cache), so each iteration is a new visitor.
 * <p>
 * Uploaded scenario JARs run inside this process with its permissions: only trusted people may upload them.
 * </p>
 */
public class BrowserEngine implements Engine {

	private static final Logger LOG = System.getLogger(BrowserEngine.class.getName());
	static final int MAX_ERROR_SAMPLES = 10;
	static final int MAX_ERROR_LENGTH = 400;
	/** How long an aborted or finished run waits for iterations in flight before reporting anyway. */
	static final Duration DRAIN = Duration.ofSeconds(90);

	private final BrowserWorkerConfig config;
	private final ControlPlaneClient api;
	private final RunSupport support;
	private final JsonMapper json;
	private final String playwrightVersion;

	public BrowserEngine(BrowserWorkerConfig config, ControlPlaneClient api, SecretResolver secrets, JsonMapper json,
			String playwrightVersion) {
		this.config = config;
		this.api = api;
		this.support = new RunSupport(config.settings(), api, secrets, json);
		this.json = json;
		this.playwrightVersion = playwrightVersion;
	}

	@Override
	public String kind() {
		return BrowserPlan.ENGINE;
	}

	@Override
	public String toolVersion() {
		return playwrightVersion;
	}

	/** A scenario ready to run: its implementation, data and resolved secrets. */
	record Loaded(BrowserPlan.ScenarioPlan plan, BrowserScenario scenario, Map<String, ScenarioSession.Data> data,
			Map<String, String> secrets) {
	}

	@Override
	public JsonNode liveStats() {
		return support.liveStats();
	}

	@Override
	public Outcome execute(UUID workerId, JsonNode assignment, AssignmentLookup lookup) throws InterruptedException {
		UUID runId = UUID.fromString(assignment.path("runId").asString());
		int runNumber = assignment.path("runNumber").asInt();
		Instant started = Instant.now();
		ObjectNode health = json.createObjectNode();
		health.put("browserUsers", assignment.path("assignedVus").asInt())
				.put("engineVus", assignment.path("engineVus").asInt());
		List<URLClassLoader> loaders = new ArrayList<>();
		try {
			JsonNode configuration = assignment.path("configuration");
			BrowserPlan plan = BrowserPlan.of(assignment).withMaxRamp(config.maxRampSeconds());
			Path dir = support.runDirectory(runNumber, runId);
			Map<String, Loaded> loaded = new LinkedHashMap<>();
			Set<String> secretValues = ConcurrentHashMap.newKeySet();
			for (BrowserPlan.ScenarioPlan s : plan.scenarios()) {
				loaded.put(s.key(), load(s, dir.resolve(s.key()), configuration, loaders, secretValues));
			}
			health.put("firstUserIndex", plan.firstUserIndex()).put("rampSeconds", plan.rampSeconds());

			boolean evidence = assignment.path("captureEvidence").asBoolean(false);
			String evidenceUrl = configuration.path("environment").path("evidenceUrl").asString(null);
			if (evidence) {
				support.captureEvidence(runId, evidenceUrl, "before");
			}
			if (!support.awaitStart(runId, workerId, runNumber, health, lookup)) {
				return Outcome.ABORTED;
			}
			support.startCapacity(null);
			api.updateRunWorker(runId, workerId, "running", health);
			Instant loadStarted = Instant.now();

			LOG.log(Level.INFO, "run #{0}: starting {1} browser users (global {2}..{3}) for {4}s, ramp {5}s",
					runNumber, plan.users(), plan.firstUserIndex(), plan.firstUserIndex() + plan.users() - 1,
					plan.durationSeconds(), plan.rampSeconds());
			Metrics metrics = new Metrics("worker:" + config.name());
			metrics.gauge(Metrics.USERS, metrics.scope(), plan.users());
			RunState state = new RunState(plan.users(), secretValues);
			Instant deadline = Instant.now().plusSeconds(plan.durationSeconds());
			for (int i = 0; i < plan.users(); i++) {
				int local = i;
				Thread t = new Thread(() -> user(local, plan, loaded, metrics, state, deadline),
						"browser-user-" + (plan.firstUserIndex() + i));
				t.setDaemon(true);
				t.start();
			}
			while (!state.done.await(config.settings().poll().toMillis(), TimeUnit.MILLISECONDS)) {
				if (lookup.current() == null) {
					LOG.log(Level.WARNING, "run #{0} is no longer assigned to this worker; stopping browsers",
							runNumber);
					state.stop.countDown();
					state.done.await(DRAIN.toMillis(), TimeUnit.MILLISECONDS);
					return Outcome.ABORTED;
				}
				// a browser that cannot start before any iteration finished is a setup problem, not load
				if (state.fatal.get() != null && state.iterations.get() == 0) {
					state.stop.countDown();
				}
				if (Instant.now().isAfter(deadline.plus(DRAIN))) {
					LOG.log(Level.WARNING, "run #{0}: iterations still running {1} after the end; reporting anyway",
							runNumber, DRAIN);
					state.stop.countDown();
					break;
				}
			}

			long iterations = state.iterations.get();
			health.put("durationSeconds", Duration.between(started, Instant.now()).toSeconds())
					.put("iterations", iterations);
			OptionalDouble ok = metrics.stat(Metrics.WORKFLOW_OK, metrics.scope(), "rate");
			if (ok.isPresent()) {
				health.put("workflowOkRate", ok.getAsDouble());
			}
			ArrayNode samples = health.putArray("errorSamples");
			state.errorSamples().forEach(samples::add);
			ObjectNode failedSteps = health.putObject("failedSteps");
			state.failedSteps.forEach((k, v) -> failedSteps.put(k, v.get()));

			Throwable fatal = state.fatal.get();
			if (fatal != null && iterations == 0) {
				throw new IllegalStateException("browser users could not start: " + state.redact(fatal.toString()),
						fatal);
			}
			ArrayNode out = metrics.toJson(json);
			if (!out.isEmpty()) {
				health.put("metricsStored", api.postMetrics(runId, out).path("stored").asInt());
			}
			support.postPartials(runId, health, metrics.toAccumulator(),
					Duration.between(loadStarted, Instant.now()).toMillis() / 1000.0);
			support.reportCapacity(runId, health, plan.users(), null);
			List<String> crossed = crossed(plan, metrics);
			health.put("thresholdsPassed", crossed.isEmpty());
			if (!crossed.isEmpty()) {
				ArrayNode list = health.putArray("thresholdsCrossed");
				crossed.forEach(list::add);
			}
			if (evidence) {
				health.put("evidenceWaitSeconds", support.awaitOtherWorkers(runNumber, lookup).toSeconds());
				support.captureEvidence(runId, evidenceUrl, "after");
			}
			api.updateRunWorker(runId, workerId, "finished", health);
			LOG.log(Level.INFO, "run #{0}: {1} browser iterations, workflow ok {2}, thresholds {3}", runNumber,
					iterations, ok.isPresent() ? ok.getAsDouble() : "n/a", crossed.isEmpty() ? "passed" : crossed);
			return crossed.isEmpty() ? Outcome.PASSED : Outcome.THRESHOLDS_FAILED;
		}
		catch (IOException | RuntimeException | ReflectiveOperationException e) {
			return support.fail(runId, workerId, runNumber, health, e);
		}
		finally {
			support.stopCapacity();
			for (URLClassLoader l : loaders) {
				try {
					l.close();
				}
				catch (IOException e) {
					LOG.log(Level.DEBUG, "closing scenario class loader: {0}", e.getMessage());
				}
			}
		}
	}

	/** Downloads the scenario's files, loads its class from the JAR and reads its data sets. */
	Loaded load(BrowserPlan.ScenarioPlan s, Path dir, JsonNode configuration, List<URLClassLoader> loaders,
			Set<String> secretValues) throws IOException, InterruptedException, ReflectiveOperationException {
		List<String> names = support.download(s.versionId(), dir, n -> true);
		if (!names.contains(s.jar())) {
			throw new IOException("scenario " + s.key() + ": " + s.jar() + " was not uploaded with its version");
		}
		Map<String, ScenarioSession.Data> data = new LinkedHashMap<>();
		for (Map.Entry<String, BrowserPlan.DataRef> d : s.data().entrySet()) {
			Path csv = dir.resolve(d.getValue().source());
			if (!Files.isRegularFile(csv)) {
				throw new IOException("scenario " + s.key() + ": data file " + d.getValue().source()
						+ " was not uploaded with its version");
			}
			data.put(d.getKey(), new ScenarioSession.Data(DataSet.read(csv), d.getValue().partition()));
		}
		Map<String, String> secrets = new HashMap<>();
		for (RunSupport.SecretNeed need : s.secrets()) {
			String value = support.resolve(configuration, need);
			secrets.put(need.env(), value);
			if (value != null && value.length() >= 4) {
				secretValues.add(value);
			}
		}
		URLClassLoader loader = new URLClassLoader("scenario-" + s.key(),
				new URL[] { dir.resolve(s.jar()).toUri().toURL() }, BrowserEngine.class.getClassLoader());
		loaders.add(loader);
		Class<?> type = Class.forName(s.className(), true, loader);
		if (!BrowserScenario.class.isAssignableFrom(type)) {
			throw new IllegalArgumentException("scenario " + s.key() + ": " + s.className() + " does not implement "
					+ BrowserScenario.class.getName());
		}
		BrowserScenario scenario = (BrowserScenario) type.getDeclaredConstructor().newInstance();
		return new Loaded(s, scenario, data, Map.copyOf(secrets));
	}

	/** One browser user: its own Playwright and browser, a fresh context per iteration, until the deadline. */
	void user(int local, BrowserPlan plan, Map<String, Loaded> loaded, Metrics metrics, RunState state,
			Instant deadline) {
		int userIndex = plan.firstUserIndex() + local;
		try {
			if (state.stop.await(plan.startDelayMs(local), TimeUnit.MILLISECONDS)) {
				return;
			}
			try (Playwright playwright = Playwright.create()) {
				Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
						.setHeadless(config.headless()).setChannel(config.browserChannel()));
				while (state.stop.getCount() > 0 && Instant.now().isBefore(deadline)) {
					long iteration = plan.globalIteration(state.localIterations.getAndIncrement());
					Loaded scenario = loaded.get(plan.pick(iteration).key());
					iterate(browser, scenario, plan.baseUrl(), userIndex, iteration, metrics, state);
					state.iterations.incrementAndGet();
					if (state.stop.await(scenario.plan().pauseMs(), TimeUnit.MILLISECONDS)) {
						break;
					}
				}
				browser.close();
			}
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		catch (RuntimeException e) {
			// the browser could not be launched or died; that is fatal only if no user gets going
			LOG.log(Level.ERROR, "browser user " + userIndex + " stopped: " + state.redact(e.getMessage()), e);
			state.fatal.compareAndSet(null, e);
			state.error("user " + userIndex + ": " + e.getMessage());
		}
		finally {
			state.done.countDown();
		}
	}

	private void iterate(Browser browser, Loaded scenario, String baseUrl, int userIndex, long iteration,
			Metrics metrics, RunState state) {
		long start = System.nanoTime();
		boolean ok = false;
		PageProbe probe = null;
		String[] currentStep = { null };
		try (BrowserContext context = browser.newContext(new Browser.NewContextOptions().setViewportSize(1366, 768))) {
			context.setDefaultTimeout(config.actionTimeoutMs());
			context.setDefaultNavigationTimeout(config.actionTimeoutMs());
			probe = PageProbe.attach(context);
			Page page = context.newPage();
			ScenarioSession session = ScenarioSession.builder(page).baseUrl(baseUrl).userIndex(userIndex)
					.iteration(iteration).data(scenario.data()).secrets(scenario.secrets()::get)
					.vaadinTimeoutMs(config.actionTimeoutMs()).steps((name, nanos, stepOk) -> {
						metrics.step(name, nanos);
						if (!stepOk) {
							currentStep[0] = name;
							state.failedSteps.computeIfAbsent(name, k -> new AtomicLong()).incrementAndGet();
						}
					}).build();
			try {
				scenario.scenario().run(session);
				ok = true;
			}
			catch (Exception | AssertionError e) {
				state.error(scenario.plan().key() + (currentStep[0] == null ? "" : " / " + currentStep[0]) + ": "
						+ e.getMessage());
			}
			try {
				probe.sampleHeap(page);
			}
			catch (RuntimeException e) {
				LOG.log(Level.DEBUG, "heap sample failed: {0}", e.getMessage());
			}
		}
		metrics.iteration(System.nanoTime() - start, ok, probe == null ? null : probe.snapshot());
	}

	static List<String> crossed(BrowserPlan plan, Metrics metrics) {
		List<String> crossed = new ArrayList<>();
		for (BrowserPlan.Assertion a : plan.assertions()) {
			OptionalDouble value = metrics.stat(a.metric(), metrics.scope(), a.stat());
			if (value.isEmpty()) {
				if (a.metric().equals(Metrics.WORKFLOW_OK)) {
					crossed.add(a + " (no iteration finished)");
				}
			}
			else if (!a.passes(value.getAsDouble())) {
				crossed.add(a + " (was " + value.getAsDouble() + ")");
			}
		}
		return crossed;
	}

	/** State the browser users share. */
	static final class RunState {
		final CountDownLatch stop = new CountDownLatch(1);
		final CountDownLatch done;
		final AtomicLong localIterations = new AtomicLong();
		final AtomicLong iterations = new AtomicLong();
		final AtomicReference<Throwable> fatal = new AtomicReference<>();
		final Map<String, AtomicLong> failedSteps = new ConcurrentHashMap<>();
		private final List<String> errors = new ArrayList<>();
		private final Set<String> secretValues;

		RunState(int users, Set<String> secretValues) {
			this.done = new CountDownLatch(users);
			this.secretValues = secretValues;
		}

		/** Keeps the first few distinct errors, without secrets and without Playwright's call log. */
		synchronized void error(String message) {
			String m = redact(String.valueOf(message));
			int log = m.indexOf("Call log:");
			if (log > 0) {
				m = m.substring(0, log).strip();
			}
			if (m.length() > MAX_ERROR_LENGTH) {
				m = m.substring(0, MAX_ERROR_LENGTH) + "...";
			}
			if (errors.size() < MAX_ERROR_SAMPLES && !errors.contains(m)) {
				errors.add(m);
			}
		}

		synchronized List<String> errorSamples() {
			return List.copyOf(errors);
		}

		String redact(String message) {
			String m = message == null ? "" : message;
			for (String secret : secretValues) {
				m = m.replace(secret, "***");
			}
			return m;
		}
	}
}
