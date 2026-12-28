package com.iyensoft.loadtest.playwright;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * The {@link BrowserSession} implementation. The browser worker builds one per iteration; JUnit tests use
 * {@link #local(Page)}, which reads secrets from environment variables and the base URL from
 * {@link LoadTestRecording#baseUrl()}.
 */
public final class ScenarioSession implements BrowserSession {

	/** Receives the time of every step, including failed ones. */
	@FunctionalInterface
	public interface StepListener {
		void stepFinished(String name, long nanos, boolean ok);
	}

	/** A data set and how its rows are spread. */
	public record Data(DataSet set, DataPartition partition) {
		public Data {
			Objects.requireNonNull(set, "set");
			Objects.requireNonNull(partition, "partition");
		}
	}

	/** Every Vaadin Flow client on the page is idle (or Vaadin has not started yet). */
	static final String VAADIN_IDLE = """
			() => {
			  const flow = window.Vaadin && window.Vaadin.Flow;
			  if (!flow || !flow.clients) { return true; }
			  return Object.values(flow.clients).every(c => typeof c.isActive !== 'function' || !c.isActive());
			}""";
	static final String SYSTEM_ERROR = ".v-system-error";

	private final Page page;
	private final String baseUrl;
	private final int userIndex;
	private final long iteration;
	private final Map<String, Data> data;
	private final Function<String, String> secrets;
	private final StepListener steps;
	private final double vaadinTimeoutMs;

	private ScenarioSession(Builder b) {
		this.page = Objects.requireNonNull(b.page, "page");
		this.baseUrl = stripSlash(Objects.requireNonNull(b.baseUrl, "baseUrl"));
		this.userIndex = b.userIndex;
		this.iteration = b.iteration;
		this.data = Map.copyOf(b.data);
		this.secrets = b.secrets;
		this.steps = b.steps;
		this.vaadinTimeoutMs = b.vaadinTimeoutMs;
	}

	public static Builder builder(Page page) {
		return new Builder(page);
	}

	/** A session for a JUnit test: base URL from {@code loadtest.baseUrl}, secrets from the environment. */
	public static Builder local(Page page) {
		return builder(page).baseUrl(LoadTestRecording.baseUrl()).secrets(System::getenv);
	}

	@Override
	public Page page() {
		return page;
	}

	@Override
	public String baseUrl() {
		return baseUrl;
	}

	@Override
	public int userIndex() {
		return userIndex;
	}

	@Override
	public long iteration() {
		return iteration;
	}

	@Override
	public Map<String, String> row(String name) {
		Data d = data.get(name);
		if (d == null) {
			throw new IllegalArgumentException("the scenario has no data set '" + name + "'; known: " + data.keySet());
		}
		return d.set().row(d.partition().index(userIndex, iteration));
	}

	@Override
	public boolean hasData(String name) {
		return data.containsKey(name);
	}

	@Override
	public String secret(String env) {
		String value = secrets.apply(env);
		if (value == null) {
			throw new IllegalStateException("secret " + env + " is not available; declare it in the scenario's "
					+ "secrets (or set the environment variable when running locally)");
		}
		return value;
	}

	@Override
	public <T> T step(String name, Supplier<T> action) {
		Objects.requireNonNull(name, "name");
		long start = System.nanoTime();
		boolean ok = false;
		try {
			T result = action.get();
			ok = true;
			return result;
		}
		finally {
			steps.stepFinished(name, System.nanoTime() - start, ok);
		}
	}

	@Override
	public void waitForVaadin() {
		page.waitForFunction(VAADIN_IDLE, null, new Page.WaitForFunctionOptions().setTimeout(vaadinTimeoutMs));
		Locator error = page.locator(SYSTEM_ERROR);
		if (error.count() > 0) {
			throw new IllegalStateException("Vaadin system error: " + error.first().innerText().strip());
		}
	}

	private static String stripSlash(String url) {
		return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
	}

	public static final class Builder {

		private final Page page;
		private String baseUrl;
		private int userIndex;
		private long iteration;
		private final Map<String, Data> data = new LinkedHashMap<>();
		private Function<String, String> secrets = env -> null;
		private StepListener steps = (name, nanos, ok) -> {
		};
		private double vaadinTimeoutMs = 30_000;

		private Builder(Page page) {
			this.page = page;
		}

		public Builder baseUrl(String baseUrl) {
			this.baseUrl = baseUrl;
			return this;
		}

		public Builder userIndex(int userIndex) {
			this.userIndex = userIndex;
			return this;
		}

		public Builder iteration(long iteration) {
			this.iteration = iteration;
			return this;
		}

		public Builder data(String name, DataSet set, DataPartition partition) {
			data.put(name, new Data(set, partition));
			return this;
		}

		public Builder data(Map<String, Data> sets) {
			data.putAll(sets);
			return this;
		}

		public Builder secrets(Function<String, String> secrets) {
			this.secrets = Objects.requireNonNull(secrets);
			return this;
		}

		public Builder steps(StepListener steps) {
			this.steps = Objects.requireNonNull(steps);
			return this;
		}

		public Builder vaadinTimeoutMs(double timeoutMs) {
			this.vaadinTimeoutMs = timeoutMs;
			return this;
		}

		public ScenarioSession build() {
			return new ScenarioSession(this);
		}
	}
}
