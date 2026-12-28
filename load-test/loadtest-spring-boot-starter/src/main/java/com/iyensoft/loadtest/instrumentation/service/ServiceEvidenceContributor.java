package com.iyensoft.loadtest.instrumentation.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;

import com.iyensoft.loadtest.instrumentation.evidence.EvidenceContributor;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * The {@code services} evidence section: calls, failures and time per business operation, totalled since startup
 * from the {@value ServiceTimingPostProcessor#OBSERVATION} timers. The difference between two snapshots proves
 * which business logic a load test executed and whether it completed, without application-specific code.
 */
public class ServiceEvidenceContributor implements EvidenceContributor {

	private final MeterRegistry registry;

	public ServiceEvidenceContributor(MeterRegistry registry) {
		this.registry = registry;
	}

	@Override
	public String name() {
		return "services";
	}

	@Override
	public Object evidence() {
		Map<String, long[]> calls = new TreeMap<>();
		Map<String, Double> millis = new TreeMap<>();
		for (Timer timer : registry.find(ServiceTimingPostProcessor.OBSERVATION).timers()) {
			String operation = timer.getId().getTag("class") + "." + timer.getId().getTag("method");
			String error = timer.getId().getTag("error");
			long count = timer.count();
			long[] c = calls.computeIfAbsent(operation, o -> new long[2]);
			c[0] += count;
			if (error != null && !"none".equals(error)) {
				c[1] += count;
			}
			millis.merge(operation, timer.totalTime(TimeUnit.MILLISECONDS), Double::sum);
		}
		List<Map<String, Object>> operations = new ArrayList<>();
		long total = 0;
		long errors = 0;
		for (Map.Entry<String, long[]> e : calls.entrySet()) {
			Map<String, Object> o = new LinkedHashMap<>();
			o.put("operation", e.getKey());
			o.put("calls", e.getValue()[0]);
			o.put("errors", e.getValue()[1]);
			o.put("totalMillis", millis.get(e.getKey()));
			operations.add(o);
			total += e.getValue()[0];
			errors += e.getValue()[1];
		}
		operations.sort(Comparator.comparing((Map<String, Object> o) -> (Long) o.get("calls")).reversed());
		Map<String, Object> result = new LinkedHashMap<>();
		result.put("calls", total);
		result.put("errors", errors);
		result.put("operations", operations);
		return result;
	}
}
