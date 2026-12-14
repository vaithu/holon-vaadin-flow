package com.iyensoft.loadtest.controlplane.report;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import com.iyensoft.loadtest.controlplane.domain.RunMetric;

/** Lookup of stored metrics by key, scope and statistic. */
public final class MetricIndex {

	public static final String RUN = "run";
	public static final String WORKER_PREFIX = "worker:";
	public static final String TENANT_PREFIX = RUN + "/tenant:";

	private final Map<String, Double> values = new LinkedHashMap<>();
	private final Set<String> scopes = new TreeSet<>();

	public MetricIndex(List<RunMetric> metrics) {
		for (RunMetric m : metrics) {
			values.put(id(m.metricKey(), m.scope(), m.stat()), m.value());
			scopes.add(m.scope());
		}
	}

	/** The value, or {@code null} if it was not measured. */
	public Double get(String key, String scope, String stat) {
		return values.get(id(key, scope, stat));
	}

	/** The run-scope value, or {@code null}. */
	public Double run(String key, String stat) {
		return get(key, RUN, stat);
	}

	public Set<String> scopes() {
		return scopes;
	}

	/** Scopes of the form {@code <prefix><name>} with no further {@code /} segment, e.g. one per worker. */
	public List<String> topLevelScopes(String prefix) {
		return scopes.stream().filter(s -> s.startsWith(prefix) && s.indexOf('/') < 0).toList();
	}

	/** Step scopes below {@code parent}, i.e. {@code <parent>/step:<name>}. */
	public List<String> stepScopes(String parent) {
		String prefix = parent + "/step:";
		return scopes.stream().filter(s -> s.startsWith(prefix)).toList();
	}

	/** Tenants with run-level results (scopes {@code run/tenant:<key>}), sorted by key. */
	public List<String> tenants() {
		return scopes.stream().filter(s -> s.startsWith(TENANT_PREFIX) && s.indexOf('/', TENANT_PREFIX.length()) < 0)
				.map(s -> s.substring(TENANT_PREFIX.length())).toList();
	}

	public static String tenantScope(String tenant) {
		return TENANT_PREFIX + tenant;
	}

	private static String id(String key, String scope, String stat) {
		return key + '\u0000' + scope + '\u0000' + stat;
	}
}
