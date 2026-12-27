package com.iyensoft.loadtest.instrumentation;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/**
 * Settings for the load-test instrumentation ({@code loadtest.instrumentation.*}). Every feature can
 * be switched off independently; the expensive ones (service timing, session memory sampling) are
 * off by default.
 */
@ConfigurationProperties("loadtest.instrumentation")
public class InstrumentationProperties {

	/** Master switch for all load-test instrumentation. */
	private boolean enabled = true;

	private final Vaadin vaadin = new Vaadin();
	private final Jdbc jdbc = new Jdbc();
	private final Services services = new Services();
	private final Database database = new Database();
	private final SessionMemory sessionMemory = new SessionMemory();
	private final Evidence evidence = new Evidence();

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public Vaadin getVaadin() {
		return vaadin;
	}

	public Jdbc getJdbc() {
		return jdbc;
	}

	public Services getServices() {
		return services;
	}

	public Database getDatabase() {
		return database;
	}

	public SessionMemory getSessionMemory() {
		return sessionMemory;
	}

	public Evidence getEvidence() {
		return evidence;
	}

	public static class Vaadin {

		/** Session and UI lifecycle metrics. */
		private boolean enabled = true;

		/** Observe every Vaadin request (timer per request type, span when tracing is enabled). */
		private boolean requests = true;

		public boolean isEnabled() {
			return enabled;
		}

		public void setEnabled(boolean enabled) {
			this.enabled = enabled;
		}

		public boolean isRequests() {
			return requests;
		}

		public void setRequests(boolean requests) {
			this.requests = requests;
		}
	}

	public static class Jdbc {

		/** Time JDBC statement execution by SQL operation (select, insert, update, delete, ...). */
		private boolean enabled = true;

		public boolean isEnabled() {
			return enabled;
		}

		public void setEnabled(boolean enabled) {
			this.enabled = enabled;
		}
	}

	public static class Services {

		/**
		 * Base packages whose Spring beans annotated with one of {@link #annotations} get every public
		 * method timed. Empty (default) disables service timing.
		 */
		private List<String> packages = new ArrayList<>();

		/** Stereotype annotations (fully qualified names) that select beans for service timing. */
		private List<String> annotations = new ArrayList<>(List.of("org.springframework.stereotype.Service",
				"org.springframework.stereotype.Repository"));

		public List<String> getPackages() {
			return packages;
		}

		public void setPackages(List<String> packages) {
			this.packages = packages;
		}

		public List<String> getAnnotations() {
			return annotations;
		}

		public void setAnnotations(List<String> annotations) {
			this.annotations = annotations;
		}
	}

	public static class Database {

		/** Poll database server statistics (connections, locks, deadlocks, cache hits, statements). */
		private boolean enabled = true;

		/** How often server statistics are polled for the gauges. */
		private Duration pollInterval = Duration.ofSeconds(15);

		/** Number of most expensive statements (by total time) reported in the evidence. */
		private int topStatements = 10;

		/** Longest statement text (characters) reported in the evidence. */
		private int maxStatementLength = 300;

		public boolean isEnabled() {
			return enabled;
		}

		public void setEnabled(boolean enabled) {
			this.enabled = enabled;
		}

		public Duration getPollInterval() {
			return pollInterval;
		}

		public void setPollInterval(Duration pollInterval) {
			this.pollInterval = pollInterval;
		}

		public int getTopStatements() {
			return topStatements;
		}

		public void setTopStatements(int topStatements) {
			this.topStatements = topStatements;
		}

		public int getMaxStatementLength() {
			return maxStatementLength;
		}

		public void setMaxStatementLength(int maxStatementLength) {
			this.maxStatementLength = maxStatementLength;
		}
	}

	public static class SessionMemory {

		/**
		 * Estimate per-session memory. Off by default: sampling briefly holds the sampled session's
		 * lock while its state is measured.
		 */
		private boolean enabled = false;

		/** How often a sample of sessions is measured. */
		private Duration interval = Duration.ofSeconds(60);

		/** Sessions measured per interval. */
		private int sampleSize = 5;

		/** A session whose lock is not acquired within this time is skipped (never blocks users long). */
		private Duration lockTimeout = Duration.ofMillis(50);

		/** Measurement of a single session stops once it exceeds this size. */
		private DataSize maxSessionSize = DataSize.ofMegabytes(64);

		/** Record sampled Vaadin component counts alongside serialized session sizes. */
		private boolean componentCountsEnabled = false;

		/**
		 * Class-name prefixes never counted as session state (shared infrastructure reachable from
		 * the session). Spring singleton beans are always excluded.
		 */
		private List<String> excludedClassPrefixes = new ArrayList<>(List.of("org.springframework.context.",
				"org.springframework.beans.factory.", "org.springframework.aop.", "java.lang.Thread",
				"java.lang.ClassLoader", "com.zaxxer.hikari."));

		public boolean isEnabled() {
			return enabled;
		}

		public void setEnabled(boolean enabled) {
			this.enabled = enabled;
		}

		public Duration getInterval() {
			return interval;
		}

		public void setInterval(Duration interval) {
			this.interval = interval;
		}

		public int getSampleSize() {
			return sampleSize;
		}

		public void setSampleSize(int sampleSize) {
			this.sampleSize = sampleSize;
		}

		public Duration getLockTimeout() {
			return lockTimeout;
		}

		public void setLockTimeout(Duration lockTimeout) {
			this.lockTimeout = lockTimeout;
		}

		public DataSize getMaxSessionSize() {
			return maxSessionSize;
		}

		public void setMaxSessionSize(DataSize maxSessionSize) {
			this.maxSessionSize = maxSessionSize;
		}

		public boolean isComponentCountsEnabled() {
			return componentCountsEnabled;
		}

		public void setComponentCountsEnabled(boolean componentCountsEnabled) {
			this.componentCountsEnabled = componentCountsEnabled;
		}

		public List<String> getExcludedClassPrefixes() {
			return excludedClassPrefixes;
		}

		public void setExcludedClassPrefixes(List<String> excludedClassPrefixes) {
			this.excludedClassPrefixes = excludedClassPrefixes;
		}
	}

	public static class Evidence {

		/** Expose {@code /actuator/loadtestevidence} (must also be included in the web exposure). */
		private boolean enabled = true;

		public boolean isEnabled() {
			return enabled;
		}

		public void setEnabled(boolean enabled) {
			this.enabled = enabled;
		}
	}
}
