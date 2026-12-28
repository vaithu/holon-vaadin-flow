package com.holonplatform.vaadin.flow.demo.loadtest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.testcontainers.containers.BindMode;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.startupcheck.IsRunningStartupCheckStrategy;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Load test of the CRM Customers, Quotations and Invoices screens against a production-like stack: PostgreSQL and the
 * demo image (built from {@code docker/Dockerfile}) as Testcontainers, driven by k6 containers that replay recorded
 * Vaadin UIDL RPCs (see {@code load-test/record-scenarios.mjs}).
 * <p>
 * Needs the jar first and is opt-in: {@code mvn -pl demo package -DskipTests}, then
 * {@code mvn -pl demo test-compile surefire:test -Dtest=DemoLoadTest -Dloadtest=true}. Keep {@code test-compile}: it
 * copies the k6 script and recorded RPCs from {@code src/test/resources} to the classpath the test mounts.
 * For component counts and session-memory estimates, first run
 * {@code mvn -f load-test/pom.xml -pl loadtest-spring-boot-starter -am install -DskipTests -DskipScenarios=true},
 * then build the demo with {@code -Ploadtest-observability}; normal demo builds do not include the starter.
 * <p>
 * Each virtual user holds <b>one session and one UI</b> for the whole run (see {@code k6/vaadin.js}). A load generator
 * that opens a new session or UI per iteration leaves them in server memory until the session timeout, which inflates
 * memory many times over. The test therefore reads the live {@code UI} and {@code VaadinSession} counts from the heap
 * histogram and fails when there are far more sessions than users. Re-record the RPCs with
 * {@code load-test/record-scenarios.mjs} when a screen changes.
 * <p>
 * Properties: {@code loadtest.users} (default 10,100,1000), {@code loadtest.scenarios}
 * (customers,quotations,invoices), {@code loadtest.rows} (rows per table, 5000), {@code loadtest.hold} (seconds at full
 * load, 90; {@code loadtest.hold.large}, 240, from 1000 users), {@code loadtest.think} (seconds, 5),
 * {@code loadtest.repeats} (runs per row, 1; the report shows medians), {@code loadtest.app.cpus} (4),
 * {@code loadtest.app.memory.gb} (4).
 * Results go to {@code target/loadtest/}; the report lists warnings when the live UI or session count is far from the
 * number of users.
 */
@Tag("load")
@EnabledIfSystemProperty(named = "loadtest", matches = "true")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DemoLoadTest {

	private static final ObjectMapper JSON = new ObjectMapper();
	private static final Path OUT = Paths.get("target", "loadtest");
	// keep in step with the WARMUP default in k6/vaadin.js: each pass leaves one UI and one session behind
	private static final int WARMUP_PASSES = 3;

	private final List<Map<String, Object>> results = new ArrayList<>();
	private final List<String> warnings = new ArrayList<>();
	private int otherContainers;
	private Network network;
	private PostgreSQLContainer postgres;
	private GenericContainer<?> app;

	@BeforeAll
	void start() throws Exception {
		Files.createDirectories(OUT);
		// other containers compete for the same CPU and memory and make runs hard to compare
		otherContainers = (int) org.testcontainers.DockerClientFactory.lazyClient().listContainersCmd().exec().stream()
				.filter(c -> c.getImage() == null || !c.getImage().contains("testcontainers/ryuk")).count();
		if (otherContainers > 0) {
			System.out.println("LOADTEST-WARNING: " + otherContainers + " other container(s) are running on this Docker host");
		}
		Path jar;
		try (Stream<Path> files = Files.list(Paths.get("target"))) {
			jar = files.filter(p -> p.getFileName().toString().matches("holon-vaadin-flow-demo-.*\\.jar")).findFirst()
					.orElseThrow(() -> new IllegalStateException("Build the jar first: mvn -pl demo package -DskipTests"));
		}
		network = Network.newNetwork();
		postgres = new PostgreSQLContainer(DockerImageName.parse("postgres:16")).withNetwork(network)
				.withNetworkAliases("db").withDatabaseName("demo").withUsername("demo").withPassword("demo")
				.withCommand("postgres", "-c", "max_connections=200", "-c", "shared_buffers=512MB");
		postgres.start();

		ImageFromDockerfile image = new ImageFromDockerfile("crm-demo-loadtest", false)
				.withFileFromPath("Dockerfile", Paths.get("docker", "Dockerfile"))
				.withFileFromPath("target/" + jar.getFileName(), jar);
		long cpus = Long.getLong("loadtest.app.cpus", 4);
		long memory = Long.getLong("loadtest.app.memory.gb", 4) * 1024 * 1024 * 1024;
		app = new GenericContainer<>(image).withNetwork(network).withNetworkAliases("app").withExposedPorts(8080)
				.withEnv("SPRING_DATASOURCE_URL", "jdbc:postgresql://db:5432/demo")
				.withEnv("SPRING_DATASOURCE_USERNAME", "demo").withEnv("SPRING_DATASOURCE_PASSWORD", "demo")
				.withEnv("SPRING_DATASOURCE_DRIVER_CLASS_NAME", "org.postgresql.Driver")
				.withEnv("SPRING_DATASOURCE_HIKARI_AUTO_COMMIT", "false")
				.withEnv("SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE", "50")
				.withEnv("SPRING_JPA_DATABASE_PLATFORM", "org.hibernate.dialect.PostgreSQLDialect")
				.withEnv("SPRING_JPA_HIBERNATE_DDL_AUTO", "update").withEnv("SPRING_SQL_INIT_MODE", "never")
				.withEnv("DEMO_SEED_CUSTOMERS", "0").withEnv("DECORATOR_DATASOURCE_P6SPY_ENABLE_LOGGING", "false")
				.withEnv("VAADIN_HEARTBEATINTERVAL", "120").withEnv("SERVER_SERVLET_SESSION_TIMEOUT", "30m")
				.withEnv("VAADIN_CLOSEIDLESESSIONS", "true").withEnv("SERVER_TOMCAT_MBEANREGISTRY_ENABLED", "true")
				.withEnv("MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE", "health,prometheus,loadtestevidence")
				.withEnv("LOADTEST_INSTRUMENTATION_SESSION_MEMORY_ENABLED", "true")
				.withEnv("LOADTEST_INSTRUMENTATION_SESSION_MEMORY_COMPONENT_COUNTS_ENABLED", "true")
				.withEnv("LOADTEST_INSTRUMENTATION_SESSION_MEMORY_INTERVAL", "5s")
				.withEnv("LOADTEST_INSTRUMENTATION_SESSION_MEMORY_SAMPLE_SIZE", "10")
				.withCreateContainerCmdModifier(cmd -> cmd.getHostConfig().withMemory(memory)
						.withNanoCPUs(cpus * 1_000_000_000L))
				.waitingFor(Wait.forHttp("/actuator/health").forPort(8080).withStartupTimeout(Duration.ofMinutes(5)));
		app.setPortBindings(List.of("18090:8080"));
		app.start();

		// the app creates the schema on start; the volume data goes in afterwards (lists are lazy queries)
		postgres.copyFileToContainer(MountableFile.forClasspathResource("loadtest/seed.sql"), "/tmp/seed.sql");
		String rows = System.getProperty("loadtest.rows", "5000");
		var seed = postgres.execInContainer("psql", "-U", "demo", "-d", "demo", "-v", "ON_ERROR_STOP=1", "-v",
				"customers=" + rows, "-v", "quotations=" + rows, "-v", "invoices=" + rows, "-f", "/tmp/seed.sql");
		if (seed.getExitCode() != 0) {
			throw new IllegalStateException("Seeding failed: " + seed.getStderr());
		}
	}

	static Stream<Arguments> matrix() {
		List<String> scenarios = Arrays
				.asList(System.getProperty("loadtest.scenarios", "customers,quotations,invoices").split(","));
		List<Integer> users = Arrays.stream(System.getProperty("loadtest.users", "10,100,1000").split(","))
				.map(String::trim).map(Integer::valueOf).toList();
		return scenarios.stream().flatMap(s -> users.stream().flatMap(u -> java.util.stream.IntStream
				.rangeClosed(1, Math.max(1, Integer.getInteger("loadtest.repeats", 1)))
				.mapToObj(r -> Arguments.of(s.trim(), u, r))));
	}

	@ParameterizedTest(name = "{0} with {1} users, run {2}")
	@MethodSource("matrix")
	void run(String scenario, int users, int repeat) throws Exception {
		int hold = users >= 1000 ? Integer.getInteger("loadtest.hold.large", 240) : Integer.getInteger("loadtest.hold", 90);
		int ramp = Math.max(15, users / 10);
		String think = System.getProperty("loadtest.think", "5");
		Path dir = OUT.resolve(scenario + "-" + users + "-r" + repeat).toAbsolutePath();
		Files.createDirectories(dir);
		Files.deleteIfExists(dir.resolve("summary.json"));

		restartApp();
		Peaks peaks = new Peaks();
		AtomicBoolean running = new AtomicBoolean(true);
		Thread sampler = new Thread(() -> {
			while (running.get()) {
				peaks.sample(app);
				try {
					Thread.sleep(3000);
				} catch (InterruptedException e) {
					return;
				}
			}
		}, "loadtest-sampler");
		sampler.setDaemon(true);
		sampler.start();

		long timeout = ramp + hold + 120;
		int exit;
		// two readings during the hold: the later one is reported, the earlier one shows whether UIs are being lost
		double[] histogram = null;
		double[] earlyHistogram = null;
		try (GenericContainer<?> k6 = new GenericContainer<>(DockerImageName.parse("grafana/k6"))
				.withNetwork(network)
				.withClasspathResourceMapping("loadtest/k6", "/k6", BindMode.READ_ONLY)
				.withFileSystemBind(dir.toString(), "/results", BindMode.READ_WRITE)
				.withEnv("BASE", "http://app:8080").withEnv("SCENARIO", scenario).withEnv("VUS", String.valueOf(users))
				.withEnv("RAMP", ramp + "s").withEnv("HOLD", hold + "s").withEnv("THINK", think)
				.withCommand("run", "--quiet", "--summary-export", "/results/summary.json", "/k6/vaadin.js")
				.withStartupCheckStrategy(new IsRunningStartupCheckStrategy())) {
			k6.start();
			long begin = System.currentTimeMillis();
			long deadline = begin + timeout * 1000;
			long earlyAt = begin + (ramp + (long) (hold * 0.4)) * 1000;
			long histogramAt = begin + (ramp + (long) (hold * 0.8)) * 1000;
			if (users >= 1000) {
				long browseAt = begin + (ramp + 20) * 1000L;
				long browseUntil = begin + (ramp + hold) * 1000L;
				while (k6.isRunning() && System.currentTimeMillis() < browseAt) {
					Thread.sleep(1000);
				}
				System.out.println("LOADTEST-LIVE: " + scenario + " at " + users + " users, open http://localhost:18090/"
						+ " for the next " + (browseUntil - System.currentTimeMillis()) / 1000 + " s");
			}
			while (k6.isRunning() && System.currentTimeMillis() < deadline) {
				if (earlyHistogram == null && System.currentTimeMillis() >= earlyAt) {
					earlyHistogram = liveHistogram(dir, "histogram-early.txt");
				}
				if (histogram == null && earlyHistogram != null && System.currentTimeMillis() >= histogramAt) {
					histogram = liveHistogram(dir, "histogram.txt");
				}
				Thread.sleep(2000);
			}
			Files.writeString(dir.resolve("k6.log"), k6.getLogs(), StandardCharsets.UTF_8);
			var state = k6.getDockerClient().inspectContainerCmd(k6.getContainerId()).exec().getState();
			exit = state.getExitCodeLong() == null ? -1 : state.getExitCodeLong().intValue();
		} finally {
			running.set(false);
			sampler.join(5000);
		}

		Path summary = dir.resolve("summary.json");
		if (!Files.exists(summary)) {
			throw new IllegalStateException("k6 produced no summary (exit " + exit + "); see " + dir.resolve("k6.log"));
		}
		JsonNode sessionMemory = sessionMemoryEvidence();
		JsonNode m = JSON.readTree(summary.toFile()).get("metrics");
		Map<String, Object> row = new LinkedHashMap<>();
		row.put("scenario", scenario);
		row.put("users", users);
		row.put("requests", m.get("http_reqs").get("count").asLong());
		row.put("req/s", round(m.get("http_reqs").get("rate").asDouble()));
		row.put("iterations", m.get("iterations").get("count").asLong());
		row.put("failed %", round(m.get("http_req_failed").get("value").asDouble() * 100));
		row.put("checks %", round(m.get("checks").get("value").asDouble() * 100));
		row.put("http p95 ms", round(m.get("http_req_duration").get("p(95)").asDouble()));
		row.put("page load p95 ms", trend(m, "page_load"));
		row.put("search p95 ms", trend(m, "search"));
		row.put("peak heap MB", round(peaks.heapBytes / 1048576.0));
		row.put("peak process CPU %", optionalRound(peaks.processCpuUsage * 100));
		row.put("peak system CPU %", optionalRound(peaks.systemCpuUsage * 100));
		row.put("live heap MB", histogram == null ? Double.NaN : round(histogram[0] / 1048576.0));
		row.put("live UIs", histogram == null ? Double.NaN : histogram[1]);
		row.put("live sessions", histogram == null ? Double.NaN : histogram[2]);
		row.put("live KB/session", histogram == null || histogram[2] == 0 ? Double.NaN
				: round(histogram[0] / 1024.0 / histogram[2]));
		row.put("component samples", sessionMemory.path("componentCountSamples").asLong());
		row.put("components mean/UI", optionalRound(metric(sessionMemory, "componentCountMean")));
		row.put("components max/UI", sessionMemory.path("componentCountMax").asLong());
		row.put("serialized mean KB/session",
				optionalRound(metric(sessionMemory, "serializedMeanBytes") / 1024.0));
		row.put("heap estimate KB/session",
				optionalRound(metric(sessionMemory, "heapPerSessionEstimateBytes") / 1024.0));
		row.put("early UIs", earlyHistogram == null ? Double.NaN : earlyHistogram[1]);
		row.put("ramp s", (double) ramp);
		row.put("hold s", (double) hold);
		row.put("peak db conns", (double) peaks.hikariActive);
		row.put("k6 exit", (double) exit);
		results.add(row);
		// Every user keeps one UI. A report whose UI or session count is far from the users cannot be compared.
		if (histogram != null) {
			double expected = users + WARMUP_PASSES;
			if (histogram[1] < users * 0.9 || histogram[2] < users * 0.9 || histogram[2] > expected * 1.05 + 2) {
				warnings.add(scenario + " " + users + " r" + repeat + ": " + (long) histogram[1] + " UIs and "
						+ (long) histogram[2] + " sessions at the late reading, " + (earlyHistogram == null ? "?"
								: String.valueOf((long) earlyHistogram[1])) + " UIs at the early one (expected about "
						+ (long) expected + ")");
			}
		}
		// A real user holds one session. Many more sessions than users means the test, not the app, is piling them up
		// (for example k6 resetting cookies), and every memory figure of the run would be wrong.
		if (histogram != null && histogram[2] > users * 1.5 + 5) {
			throw new IllegalStateException(scenario + " with " + users + " users left " + (long) histogram[2]
					+ " live sessions: the load generator is not reusing sessions, so the results are invalid");
		}
	}

	private JsonNode sessionMemoryEvidence() throws Exception {
		var response = app.execInContainer("curl", "-fsS", "http://localhost:8080/actuator/loadtestevidence");
		if (response.getExitCode() != 0) {
			throw new IllegalStateException("Could not read load-test evidence: " + response.getStderr());
		}
		JsonNode sessionMemory = JSON.readTree(response.getStdout()).path("sessionMemory");
		if (sessionMemory.path("componentCountSamples").asLong() == 0) {
			throw new IllegalStateException("The load-test starter produced no component-count samples");
		}
		return sessionMemory;
	}

	private static double metric(JsonNode node, String name) {
		JsonNode value = node.path(name);
		return value.isNumber() ? value.asDouble() : Double.NaN;
	}

	private static double optionalRound(double value) {
		return Double.isNaN(value) ? Double.NaN : round(value);
	}

	/**
	 * Class histogram of the live objects while the users are still connected. The JRE image has no jcmd, so a JDK
	 * container joins the app's process namespace; the histogram forces a full GC first. Returns {live bytes, UI count, session count}.
	 */
	private double[] liveHistogram(Path dir, String file) {
		try (GenericContainer<?> jdk = new GenericContainer<>(DockerImageName.parse("eclipse-temurin:25-jdk"))
				.withCreateContainerCmdModifier(cmd -> {
					cmd.withUser("10001:10001");
					cmd.getHostConfig().withPidMode("container:" + app.getContainerId());
				})
				.withCommand("jcmd", "1", "GC.class_histogram")
				.withStartupCheckStrategy(new IsRunningStartupCheckStrategy())) {
			jdk.start();
			for (int i = 0; i < 90 && jdk.isRunning(); i++) {
				Thread.sleep(2000);
			}
			String out = jdk.getLogs();
			Files.writeString(dir.resolve(file), out, StandardCharsets.UTF_8);
			Matcher m = Pattern.compile("^Total\\s+\\d+\\s+(\\d+)", Pattern.MULTILINE).matcher(out);
			if (!m.find()) {
				return null;
			}
			return new double[] { Double.parseDouble(m.group(1)), instances(out, "com.vaadin.flow.component.UI"),
					instances(out, "com.vaadin.flow.server.VaadinSession") };
		} catch (Exception e) {
			return null;
		}
	}

	private static double instances(String histogram, String type) {
		Matcher m = Pattern.compile("^\\s*\\d+:\\s+(\\d+)\\s+\\d+\\s+" + Pattern.quote(type) + "\\s*$", Pattern.MULTILINE)
				.matcher(histogram);
		return m.find() ? Double.parseDouble(m.group(1)) : 0;
	}

	/** A fresh JVM per run, so one saturated run cannot spoil the next. */
	private void restartApp() throws Exception {
		app.getDockerClient().restartContainerCmd(app.getContainerId()).withTimeout(30).exec();
		for (int i = 0; i < 90; i++) {
			if (app.execInContainer("curl", "-fsS", "http://localhost:8080/actuator/health").getExitCode() == 0) {
				return;
			}
			Thread.sleep(2000);
		}
		throw new IllegalStateException("The app did not become healthy after a restart");
	}

	@AfterAll
	void stop() throws IOException {
		try {
			if (!results.isEmpty()) {
				StringBuilder md = new StringBuilder("# Demo load test\n\n");
				md.append("App container: ").append(Long.getLong("loadtest.app.cpus", 4)).append(" CPU, ")
						.append(Long.getLong("loadtest.app.memory.gb", 4)).append(" GB, Hikari pool 50; PostgreSQL 16; ")
						.append(System.getProperty("loadtest.rows", "5000")).append(" rows per table; think time ")
						.append(System.getProperty("loadtest.think", "5")).append(" s; ")
						.append(Math.max(1, Integer.getInteger("loadtest.repeats", 1)))
						.append(" run(s) per row (median shown, min-max for the latencies); ").append(WARMUP_PASSES)
						.append(" warm-up passes. Ramp and hold seconds are in each row. CPU peaks are sampled from Prometheus; ")
						.append("component counts and session sizes sample 10 sessions every 5 s. k6 exit 99 = threshold crossed.\n")
						.append("Other containers running on the Docker host at start: ").append(otherContainers)
						.append(otherContainers > 0 ? " (they share CPU and memory; compare with care)" : "")
						.append("\n\n");
				if (!warnings.isEmpty()) {
					md.append("**Warnings (UI or session counts far from the users, results suspect):**\n\n");
					warnings.forEach(w -> md.append("- ").append(w).append('\n'));
					md.append('\n');
				}
				Map<String, List<Map<String, Object>>> groups = new LinkedHashMap<>();
				for (Map<String, Object> r : results) {
					groups.computeIfAbsent(r.get("scenario") + "|" + r.get("users"), k -> new ArrayList<>()).add(r);
				}
				List<Map<String, Object>> rows = new ArrayList<>();
				for (List<Map<String, Object>> g : groups.values()) {
					rows.add(aggregate(g));
				}
				List<String> cols = new ArrayList<>(rows.get(0).keySet());
				md.append("| ").append(String.join(" | ", cols)).append(" |\n|")
						.append("---|".repeat(cols.size())).append('\n');
				for (Map<String, Object> r : rows) {
					md.append("| ");
					for (String c : cols) {
						md.append(r.get(c)).append(" | ");
					}
					md.append('\n');
				}
				Files.writeString(OUT.resolve("report.md"), md.toString(), StandardCharsets.UTF_8);
				System.out.println(md);
			}
		} finally {
			if (app != null) {
				Files.writeString(OUT.resolve("app.log"), app.getLogs(), StandardCharsets.UTF_8);
				app.stop();
			}
			if (postgres != null) {
				postgres.stop();
			}
			if (network != null) {
				network.close();
			}
		}
	}

	/** One row per scenario and user count: the median of every figure, the worst k6 exit, and the latency range. */
	private static Map<String, Object> aggregate(List<Map<String, Object>> runs) {
		Map<String, Object> out = new LinkedHashMap<>();
		for (String key : runs.get(0).keySet()) {
			if (key.equals("scenario")) {
				out.put(key, runs.get(0).get(key));
				continue;
			}
			double[] v = runs.stream().mapToDouble(r -> ((Number) r.get(key)).doubleValue()).sorted().toArray();
			double value = key.equals("k6 exit") ? v[v.length - 1]
					: key.equals("users") ? v[0] : (v[(v.length - 1) / 2] + v[v.length / 2]) / 2;
			boolean whole = key.equals("users") || key.equals("k6 exit") || key.equals("live UIs")
					|| key.equals("live sessions") || key.equals("early UIs") || key.equals("peak db conns")
					|| key.equals("component samples") || key.equals("components max/UI");
			Object shown = Double.isNaN(value) ? "n/a" : whole ? (Object) (long) value : (Object) round(value);
			if (runs.size() > 1 && (key.equals("page load p95 ms") || key.equals("search p95 ms"))) {
				shown = shown + " (" + round(v[0]) + "-" + round(v[v.length - 1]) + ")";
			}
			out.put(key, shown);
			if (key.equals("users")) {
				out.put("runs", (long) runs.size());
			}
		}
		return out;
	}

	private static double trend(JsonNode metrics, String name) {
		JsonNode n = metrics.get(name);
		return n == null ? Double.NaN : round(n.get("p(95)").asDouble());
	}

	private static double round(double v) {
		return Math.round(v * 100.0) / 100.0;
	}

	/** Highest values seen on the app's Prometheus endpoint while a run is in progress. */
	private static final class Peaks {
		private static final Pattern HEAP = Pattern.compile("^jvm_memory_used_bytes\\{[^}]*area=\"heap\"[^}]*\\} (\\S+)",
				Pattern.MULTILINE);
		private static final Pattern HIKARI = Pattern.compile("^hikaricp_connections_active\\{[^}]*\\} (\\S+)",
				Pattern.MULTILINE);
		private static final Pattern PROCESS_CPU = Pattern.compile("^process_cpu_usage\\s+(\\S+)", Pattern.MULTILINE);
		private static final Pattern SYSTEM_CPU = Pattern.compile("^system_cpu_usage\\s+(\\S+)", Pattern.MULTILINE);
		volatile double heapBytes;
		volatile double hikariActive;
		volatile double processCpuUsage = Double.NaN;
		volatile double systemCpuUsage = Double.NaN;

		void sample(GenericContainer<?> app) {
			try {
				// through the container, because a restart changes the published port
				String body = app.execInContainer("curl", "-fsS", "--max-time", "5",
						"http://localhost:8080/actuator/prometheus").getStdout();
				heapBytes = Math.max(heapBytes, sum(HEAP, body));
				hikariActive = Math.max(hikariActive, sum(HIKARI, body));
				processCpuUsage = maxAvailable(processCpuUsage, value(PROCESS_CPU, body));
				systemCpuUsage = maxAvailable(systemCpuUsage, value(SYSTEM_CPU, body));
			} catch (Exception e) {
				// the app may be too busy to answer; the next sample tries again
			}
		}

		private static double sum(Pattern p, String body) {
			double total = 0;
			Matcher m = p.matcher(body);
			while (m.find()) {
				total += Double.parseDouble(m.group(1));
			}
			return total;
		}

		private static double value(Pattern p, String body) {
			Matcher m = p.matcher(body);
			return m.find() ? Double.parseDouble(m.group(1)) : Double.NaN;
		}

		private static double maxAvailable(double current, double sample) {
			if (Double.isNaN(sample)) {
				return current;
			}
			return Double.isNaN(current) ? sample : Math.max(current, sample);
		}
	}
}
