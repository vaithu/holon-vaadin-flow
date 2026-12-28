package com.iyensoft.loadtest.worker;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

import com.iyensoft.loadtest.worker.core.MetricAccumulator;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the {@code k6 run --out json=-} stream on k6's stdout: metric declarations give each metric's type, points
 * feed the {@link MetricAccumulator}. Lines that are not JSON (banner, end-of-test summary) are written to a text
 * file. The reader must keep up with k6, or k6 blocks on its stdout, so points of metrics the platform does not
 * store are skipped without parsing and the common point layout is parsed by hand.
 */
final class K6SampleStream {

	private static final Logger LOG = System.getLogger(K6SampleStream.class.getName());

	private static final String POINT_PREFIX = "{\"metric\":\"";
	private static final String POINT_MIDDLE = "\",\"type\":\"Point\",\"data\":{\"time\":\"";
	private static final String VALUE = ",\"value\":";
	private static final String TENANT_TAG = "\"tenant\":\"";
	private static final Pattern TENANT = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_.-]{0,63}$");
	/** Partial scope of the samples tagged with a tenant; the control plane stores it as {@code run/tenant:<key>}. */
	static final String TENANT_SCOPE = "tenant:";

	private final MetricAccumulator stats;
	private final Set<String> wanted;
	private final JsonMapper json;
	private final AtomicLong points = new AtomicLong();
	private final AtomicLong parseErrors = new AtomicLong();
	private Thread reader;

	/** @param wanted metric names to accumulate, or {@code null} for all */
	K6SampleStream(MetricAccumulator stats, Set<String> wanted, JsonMapper json) {
		this.stats = stats;
		this.wanted = wanted;
		this.json = json;
	}

	/** Reads {@code in} on a daemon thread until it ends. */
	K6SampleStream start(InputStream in, Path textOut) {
		reader = new Thread(() -> {
			try (BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8), 1 << 16);
					BufferedWriter text = Files.newBufferedWriter(textOut, StandardCharsets.UTF_8)) {
				String line;
				while ((line = lines.readLine()) != null) {
					if (!accept(line)) {
						text.write(line);
						text.newLine();
					}
				}
			}
			catch (IOException e) {
				LOG.log(Level.WARNING, "reading the k6 sample stream failed: {0}", e.getMessage());
			}
		}, "k6-samples");
		reader.setDaemon(true);
		reader.start();
		return this;
	}

	boolean await(long millis) throws InterruptedException {
		if (reader == null) {
			return true;
		}
		reader.join(millis);
		return !reader.isAlive();
	}

	long points() {
		return points.get();
	}

	long parseErrors() {
		return parseErrors.get();
	}

	/** @return {@code false} if the line is not part of the JSON stream */
	boolean accept(String line) {
		if (line.isEmpty() || line.charAt(0) != '{') {
			return false;
		}
		if (line.startsWith(POINT_PREFIX)) {
			int end = line.indexOf('"', POINT_PREFIX.length());
			if (end < 0) {
				parseErrors.incrementAndGet();
				return true;
			}
			String metric = line.substring(POINT_PREFIX.length(), end);
			if ((wanted != null && !wanted.contains(metric)) || stats.kind(metric) == null) {
				return true;
			}
			double value = fastValue(line, end);
			if (Double.isNaN(value)) {
				value = slowValue(line);
			}
			if (!Double.isNaN(value) && stats.add(metric, null, value)) {
				points.incrementAndGet();
				String tenant = tenant(line, end);
				if (tenant != null) {
					stats.add(metric, TENANT_SCOPE + tenant, value);
				}
			}
			return true;
		}
		try {
			JsonNode node = json.readTree(line);
			if ("Metric".equals(node.path("type").asString())) {
				JsonNode data = node.path("data");
				stats.declare(data.path("name").asString(), MetricAccumulator.Kind.of(data.path("type").asString()));
			}
			else if ("Point".equals(node.path("type").asString())) {
				String metric = node.path("metric").asString();
				JsonNode v = node.path("data").path("value");
				if ((wanted == null || wanted.contains(metric)) && v.isNumber()
						&& stats.add(metric, null, v.asDouble())) {
					points.incrementAndGet();
					String tenant = node.path("data").path("tags").path("tenant").asString(null);
					if (tenant != null && TENANT.matcher(tenant).matches()) {
						stats.add(metric, TENANT_SCOPE + tenant, v.asDouble());
					}
				}
			}
		}
		catch (RuntimeException e) {
			parseErrors.incrementAndGet();
		}
		return true;
	}

	/**
	 * The {@code tenant} tag of a point ({@code "tenant":"<key>"} inside its tags), or {@code null}. JSON escapes
	 * quotes inside values, so the unescaped pattern can only be the tag's own key.
	 */
	static String tenant(String line, int from) {
		int at = line.indexOf(TENANT_TAG, from);
		if (at < 0) {
			return null;
		}
		int start = at + TENANT_TAG.length();
		int end = line.indexOf('"', start);
		if (end < 0) {
			return null;
		}
		String tenant = line.substring(start, end);
		return TENANT.matcher(tenant).matches() ? tenant : null;
	}

	/** {@code ...","type":"Point","data":{"time":"<t>","value":<number>,...}; NaN if the layout differs. */
	private static double fastValue(String line, int nameEnd) {
		if (!line.startsWith(POINT_MIDDLE, nameEnd)) {
			return Double.NaN;
		}
		int timeEnd = line.indexOf('"', nameEnd + POINT_MIDDLE.length());
		if (timeEnd < 0 || !line.startsWith(VALUE, timeEnd + 1)) {
			return Double.NaN;
		}
		int from = timeEnd + 1 + VALUE.length();
		int to = from;
		while (to < line.length() && line.charAt(to) != ',' && line.charAt(to) != '}') {
			to++;
		}
		try {
			return Double.parseDouble(line.substring(from, to));
		}
		catch (NumberFormatException e) {
			return Double.NaN;
		}
	}

	private double slowValue(String line) {
		try {
			JsonNode v = json.readTree(line).path("data").path("value");
			return v.isNumber() ? v.asDouble() : Double.NaN;
		}
		catch (RuntimeException e) {
			parseErrors.incrementAndGet();
			return Double.NaN;
		}
	}
}
