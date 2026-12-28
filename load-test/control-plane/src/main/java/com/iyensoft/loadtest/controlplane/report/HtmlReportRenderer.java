package com.iyensoft.loadtest.controlplane.report;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import tools.jackson.databind.JsonNode;

/**
 * Renders the JSON run report as one self-contained HTML document: inline CSS and SVG only, no scripts and no
 * external resources, every value HTML-escaped. A Content-Security-Policy meta element forbids scripts even if the
 * file is opened from disk.
 */
public final class HtmlReportRenderer {

	public static final String CONTENT_SECURITY_POLICY = "default-src 'none'; style-src 'unsafe-inline'; img-src data:";

	static final String CSS = """
			:root{--fg:#1d2733;--muted:#5d6b7a;--line:#dde3ea;--bg:#f6f8fa;--accent:#1565c0;--crit:#b3261e;\
			--warn:#a15c00;--info:#1565c0;--ok:#1b7f3b}
			*{box-sizing:border-box}body{font:14px/1.5 system-ui,-apple-system,Segoe UI,Roboto,sans-serif;\
			color:var(--fg);margin:0;background:#fff}
			header{background:var(--fg);color:#fff;padding:24px 32px}header h1{margin:0 0 4px;font-size:22px}
			header .sub{color:#c9d3de}main{padding:8px 32px 48px;max-width:1280px}
			h2{font-size:18px;margin:32px 0 8px;padding-bottom:4px;border-bottom:2px solid var(--line)}
			h3{font-size:15px;margin:20px 0 6px}
			table{border-collapse:collapse;width:100%;margin:6px 0 12px;font-variant-numeric:tabular-nums}
			th,td{text-align:left;padding:5px 8px;border-bottom:1px solid var(--line);vertical-align:top}
			th{background:var(--bg);font-weight:600}td.n,th.n{text-align:right;white-space:nowrap}
			.kv{display:grid;grid-template-columns:repeat(auto-fill,minmax(220px,1fr));gap:8px;margin:8px 0}
			.kv div{background:var(--bg);border-radius:6px;padding:8px 12px}.kv b{display:block;font-size:18px}
			.kv span{color:var(--muted);font-size:12px}
			.badge{display:inline-block;border-radius:10px;padding:1px 8px;font-size:12px;font-weight:600;color:#fff}
			.critical{background:var(--crit)}.warning{background:var(--warn)}.info{background:var(--info)}
			.passed,.better{background:var(--ok)}.failed,.error,.aborted,.worse{background:var(--crit)}
			.unchanged,.running,.pending{background:var(--muted)}
			.finding{border:1px solid var(--line);border-left:4px solid var(--muted);border-radius:6px;\
			padding:10px 14px;margin:10px 0}
			.finding.f-critical{border-left-color:var(--crit)}.finding.f-warning{border-left-color:var(--warn)}
			.finding.f-info{border-left-color:var(--info)}.finding p{margin:4px 0}
			.muted{color:var(--muted)}pre,code{font:12px/1.4 ui-monospace,Consolas,monospace}
			pre{white-space:pre-wrap;word-break:break-word;background:var(--bg);padding:8px;border-radius:6px;margin:4px 0}
			.note{background:#fff8e1;border:1px solid #f0d58c;border-radius:6px;padding:8px 12px}
			footer{color:var(--muted);font-size:12px;margin-top:40px}
			@media print{header{background:#fff;color:var(--fg)}header .sub{color:var(--muted)}}
			""";

	private final StringBuilder out = new StringBuilder(32 * 1024);

	private HtmlReportRenderer() {
	}

	public static String render(JsonNode report) {
		return new HtmlReportRenderer().document(report);
	}

	private String document(JsonNode r) {
		JsonNode run = r.path("run");
		String title = "Load test report: " + text(r.at("/application/name"), text(r.at("/application/key"), "?"))
				+ " run #" + run.path("runNumber").asString();
		out.append("<!DOCTYPE html>\n<html lang=\"en\"><head><meta charset=\"utf-8\">")
				.append("<meta http-equiv=\"Content-Security-Policy\" content=\"").append(CONTENT_SECURITY_POLICY)
				.append("\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
				.append("<title>").append(esc(title)).append("</title><style>").append(CSS).append("</style></head><body>");
		out.append("<header><h1>").append(esc(title)).append("</h1><div class=\"sub\">")
				.append(esc(text(run.path("label"), ""))).append(" &middot; environment ")
				.append(esc(text(r.at("/environment/name"), text(r.at("/environment/key"), "?")))).append(" &middot; ")
				.append(badge(run.path("status").asString())).append(" &middot; generated ")
				.append(esc(r.path("generatedAt").asString())).append("</div></header><main>");
		if (r.path("provisional").asBoolean()) {
			out.append("<p class=\"note\">Provisional: the run has not finished, results are incomplete.</p>");
		}
		summary(r);
		findings(r);
		comparison(r.path("comparison"));
		configuration(r);
		throughputAndErrors(r);
		latency(r.path("latency"));
		tenants(r.path("tenantResults"));
		workers(r.path("workers"));
		server(r.path("server"));
		notAssessed(r.path("notAssessed"));
		out.append("<footer>Run id ").append(esc(run.path("id").asString())).append(" &middot; report format ")
				.append(esc(r.path("formatVersion").asString()))
				.append(" &middot; every finding cites the measured values that triggered it.</footer>");
		out.append("</main></body></html>\n");
		return out.toString();
	}

	// ------------------------------------------------------------------ sections

	private void summary(JsonNode r) {
		JsonNode run = r.path("run");
		h2("Summary");
		if (run.hasNonNull("statusReason")) {
			out.append("<p>").append(esc(run.path("statusReason").asString())).append("</p>");
		}
		out.append("<div class=\"kv\">");
		kv("Peak virtual users", num(r.at("/load/peakVus")));
		kv("Browser users", num(r.at("/load/browserUsers")));
		kv("Requests", num(r.at("/throughput/requests")));
		kv("Requests / s", num(r.at("/throughput/requestsPerSecond")));
		kv("Iterations / s", num(r.at("/throughput/iterationsPerSecond")));
		JsonNode http = latencyRow(r.path("latency"), "http_req_duration", "run");
		if (http != null) {
			kv("HTTP p95", ms(http.path("p95")));
			kv("HTTP p99", ms(http.path("p99")));
		}
		JsonNode uidl = latencyRow(r.path("latency"), "vaadin_uidl_duration", "run");
		if (uidl != null) {
			kv("UIDL p95", ms(uidl.path("p95")));
		}
		kv("HTTP errors", pct(r.at("/errors/httpReqFailedRate")));
		kv("Business outcome", pct(r.at("/errors/businessOutcomeRate")));
		kv("Elapsed", num(run.path("elapsedSeconds")) + (run.has("elapsedSeconds") ? " s" : ""));
		out.append("</div>");
	}

	private void findings(JsonNode r) {
		h2("Bottleneck analysis and recommendations");
		JsonNode findings = r.path("findings");
		if (findings.isEmpty()) {
			out.append("<p>No rule crossed its threshold. See <em>Not assessed</em> for areas without data.</p>");
			return;
		}
		for (JsonNode f : findings) {
			String sev = f.path("severity").asString();
			out.append("<div class=\"finding f-").append(attr(sev)).append("\"><p>").append(badge(sev)).append(' ')
					.append("<strong>").append(esc(f.path("title").asString())).append("</strong> <span class=\"muted\">")
					.append(esc(f.path("category").asString())).append(" / ").append(esc(f.path("id").asString()))
					.append("</span></p>");
			out.append("<p class=\"muted\">Threshold: ").append(esc(f.path("threshold").asString())).append("</p>");
			out.append("<table><tbody>");
			for (Map.Entry<String, JsonNode> e : f.path("evidence").properties()) {
				out.append("<tr><th>").append(esc(e.getKey())).append("</th><td>");
				JsonNode v = e.getValue();
				if (v.isString() && v.asString().length() > 80) {
					out.append("<pre>").append(esc(v.asString())).append("</pre>");
				} else {
					out.append(esc(v.isString() ? v.asString() : v.isNumber() ? fmt(v.asDouble()) : v.toString()));
				}
				out.append("</td></tr>");
			}
			out.append("</tbody></table>");
			if (f.hasNonNull("recommendation")) {
				out.append("<p><strong>Recommendation:</strong> ").append(esc(f.path("recommendation").asString()))
						.append("</p>");
			}
			out.append("</div>");
		}
	}

	private void comparison(JsonNode c) {
		h2("Comparison with previous run");
		if (c == null || c.isNull() || c.isMissingNode()) {
			out.append("<p class=\"muted\">No earlier comparable run was found.</p>");
			return;
		}
		JsonNode b = c.path("baseline");
		out.append("<p>Baseline: run #").append(esc(b.path("runNumber").asString())).append(' ')
				.append(esc(text(b.path("label"), ""))).append(' ').append(badge(b.path("status").asString()))
				.append(" finished ").append(esc(text(b.path("finishedAt"), "-"))).append(". <strong>")
				.append(c.path("regressions").asInt()).append(" regression(s)</strong>, ")
				.append(c.path("improvements").asInt()).append(" improvement(s).</p>");
		if (!c.path("comparable").asBoolean()) {
			out.append("<div class=\"note\"><strong>Not directly comparable:</strong><ul>");
			for (JsonNode d : c.path("differences")) {
				out.append("<li>").append(esc(d.asString())).append("</li>");
			}
			out.append("</ul></div>");
		}
		out.append("<table><thead><tr><th>Metric</th><th>Stat</th><th class=\"n\">Baseline</th>")
				.append("<th class=\"n\">This run</th><th class=\"n\">Change</th><th>Verdict</th></tr></thead><tbody>");
		for (JsonNode row : c.path("rows")) {
			String unit = row.path("unit").asString();
			out.append("<tr><td>").append(esc(row.path("metric").asString())).append("</td><td>")
					.append(esc(row.path("stat").asString())).append("</td><td class=\"n\">")
					.append(esc(unit(row.path("baseline"), unit))).append("</td><td class=\"n\">")
					.append(esc(unit(row.path("current"), unit))).append("</td><td class=\"n\">")
					.append(row.has("change") ? esc(signedPct(row.path("change").asDouble())) : "-")
					.append("</td><td>").append(badge(row.path("verdict").asString())).append("</td></tr>");
		}
		out.append("</tbody></table>");
	}

	private void configuration(JsonNode r) {
		h2("Test configuration");
		JsonNode load = r.path("load");
		table(List.of("Item", "Value"), List.of(
				List.of("Run id", text(r.at("/run/id"), "-")),
				List.of("Application", text(r.at("/application/name"), "-") + " (" + text(r.at("/application/key"), "-") + ")"),
				List.of("Environment", text(r.at("/environment/name"), "-") + " (" + text(r.at("/environment/kind"), "-")
						+ ") " + text(r.at("/environment/baseUrl"), "")),
				List.of("Workload profile", text(load.path("profileKey"), "-") + " / " + text(load.path("executor"), "-")),
				List.of("Users", num(load.path("concurrentUsers")) + " concurrent (" + num(load.path("protocolUsers")) + " protocol, "
						+ num(load.path("browserUsers")) + " browser)"),
				List.of("Duration", num(load.path("durationSeconds")) + " s"),
				List.of("Requested by", text(r.at("/run/requestedBy"), "-")),
				List.of("Started / finished", text(r.at("/run/startedAt"), "-") + " / " + text(r.at("/run/finishedAt"), "-"))));
		h3("Scenario distribution");
		StringBuilderTable t = new StringBuilderTable(List.of("Scenario", "Version", "Engine", "Weight", "Share",
				"Modifies data"));
		for (JsonNode s : load.path("scenarios")) {
			t.row(text(s.path("key"), "-"), num(s.path("version")), text(s.path("engine"), "-"), num(s.path("weight")),
					pct(s.path("share")), text(s.path("modifiesData"), "-"));
		}
		t.write();
		h3("Tenant distribution");
		if (load.path("tenants").isEmpty()) {
			out.append("<p class=\"muted\">No tenants configured for this environment.</p>");
		} else {
			StringBuilderTable tt = new StringBuilderTable(List.of("Tenant", "Name", "Users", "Share"));
			for (JsonNode s : load.path("tenants")) {
				tt.row(text(s.path("key"), "-"), text(s.path("name"), "-"), num(s.path("userCount")), pct(s.path("share")));
			}
			tt.write();
		}
		h3("Ramp-up, think time and thresholds");
		out.append("<pre>").append(esc(pretty(load.path("definition")))).append("</pre>");
	}

	private void throughputAndErrors(JsonNode r) {
		h2("Throughput and errors");
		StringBuilderTable t = new StringBuilderTable(List.of("Measure", "Value"));
		JsonNode th = r.path("throughput");
		for (Map.Entry<String, JsonNode> e : th.properties()) {
			t.row(e.getKey(), num(e.getValue()));
		}
		for (Map.Entry<String, JsonNode> e : r.path("errors").properties()) {
			t.row(e.getKey(), e.getKey().endsWith("Rate") ? pct(e.getValue()) : num(e.getValue()));
		}
		t.write();
	}

	private void latency(JsonNode rows) {
		h2("Response-time percentiles");
		if (rows.isEmpty()) {
			out.append("<p class=\"muted\">No latency metrics were stored.</p>");
			return;
		}
		JsonNode http = latencyRow(rows, "http_req_duration", "run");
		if (http != null) {
			chart(http);
		}
		out.append("<table><thead><tr><th>Metric</th><th>Scope</th>");
		for (String s : List.of("count", "avg", "min", "med", "p90", "p95", "p99", "max")) {
			out.append("<th class=\"n\">").append(s).append("</th>");
		}
		out.append("</tr></thead><tbody>");
		for (JsonNode row : rows) {
			String unit = row.path("unit").asString();
			out.append("<tr><td title=\"").append(esc(row.path("description").asString())).append("\">")
					.append(esc(row.path("metric").asString())).append("</td><td>")
					.append(esc(row.path("scope").asString())).append("</td><td class=\"n\">")
					.append(esc(num(row.path("count")))).append("</td>");
			for (String s : List.of("avg", "min", "med", "p90", "p95", "p99", "max")) {
				out.append("<td class=\"n\">").append(esc(unit(row.path(s), unit))).append("</td>");
			}
			out.append("</tr>");
		}
		out.append("</tbody></table>");
	}

	/** Horizontal bar chart of one trend's percentiles as inline SVG. */
	private void chart(JsonNode row) {
		List<String> stats = List.of("med", "p90", "p95", "p99", "max");
		double max = 0;
		for (String s : stats) {
			max = Math.max(max, row.path(s).asDouble(0));
		}
		if (max <= 0) {
			return;
		}
		int bar = 22;
		int width = 640;
		int label = 60;
		int height = stats.size() * (bar + 6) + 6;
		out.append("<svg role=\"img\" aria-label=\"HTTP request duration percentiles\" width=\"").append(width)
				.append("\" height=\"").append(height).append("\" viewBox=\"0 0 ").append(width).append(' ')
				.append(height).append("\" xmlns=\"http://www.w3.org/2000/svg\" style=\"max-width:100%\">");
		int y = 6;
		for (String s : stats) {
			if (!row.has(s)) {
				continue;
			}
			double v = row.path(s).asDouble();
			// Square-root scale keeps the median visible next to a long max.
			int w = (int) Math.max(2, Math.sqrt(v / max) * (width - label - 110));
			out.append("<text x=\"0\" y=\"").append(y + 16).append("\" font-size=\"12\" fill=\"#5d6b7a\">")
					.append(s).append("</text><rect x=\"").append(label).append("\" y=\"").append(y)
					.append("\" width=\"").append(w).append("\" height=\"").append(bar)
					.append("\" rx=\"3\" fill=\"#1565c0\"/><text x=\"").append(label + w + 6).append("\" y=\"")
					.append(y + 16).append("\" font-size=\"12\" fill=\"#1d2733\">").append(esc(fmt(v)))
					.append(" ms</text>");
			y += bar + 6;
		}
		out.append("</svg><p class=\"muted\">http_req_duration, whole run (square-root scale).</p>");
	}

	private void tenants(JsonNode tenants) {
		if (tenants.isMissingNode() || tenants.isEmpty()) {
			return;
		}
		h2("Tenants");
		StringBuilderTable t = new StringBuilderTable(List.of("Tenant", "Load %", "Iterations", "Requests",
				"Request p95 ms", "UIDL p95 ms", "Iteration p95 ms", "HTTP errors", "Checks", "Business outcome",
				"App errors"));
		for (JsonNode o : tenants) {
			t.row(text(o.path("tenant"), "-"), num(o.path("loadPercent")), num(o.path("iterations")),
					num(o.path("requests")), num(o.path("requestP95Ms")), num(o.path("uidlP95Ms")),
					num(o.path("iterationP95Ms")), pct(o.path("httpReqFailedRate")), pct(o.path("checksRate")),
					pct(o.path("businessOutcomeRate")), num(o.path("vaadinAppErrors")));
		}
		t.write();
	}

	private void workers(JsonNode workers) {
		h2("Infrastructure: load generators");
		if (workers.isEmpty()) {
			out.append("<p class=\"muted\">No workers were assigned.</p>");
			return;
		}
		StringBuilderTable t = new StringBuilderTable(List.of("Worker", "Kind", "VUs", "Status", "Segment",
				"Requests", "p95 ms", "CPU avg", "CPU p90", "Mem max", "Saturated", "Recommended max VUs",
				"Ready wait ms", "Start late ms"));
		for (JsonNode w : workers) {
			JsonNode c = w.path("capacity");
			t.row(text(w.path("name"), "-"), text(w.path("kind"), "-"), num(w.path("assignedVus")),
					text(w.path("status"), "-"), text(w.path("executionSegment"), "-"), num(w.path("requests")),
					num(w.path("p95Ms")), pct(c.path("cpuAvg")), pct(c.path("cpuP90")), pct(c.path("memMaxRatio")),
					text(c.path("saturated"), "-"), num(c.path("recommendedMaxVus")), num(w.path("readyWaitMillis")),
					num(w.path("startLateMillis")));
		}
		t.write();
	}

	private void server(JsonNode s) {
		h2("Application server");
		if (!s.path("evidenceAfter").asBoolean()) {
			out.append("<p class=\"muted\">No server evidence was captured for this run.</p>");
			return;
		}
		out.append("<p class=\"muted\">Counters are differences between the before and after snapshots")
				.append(s.has("intervalSeconds") ? " over " + esc(fmt(s.path("intervalSeconds").asDouble())) + " s" : "")
				.append("; other values are the after snapshot.</p>");
		section("JVM", s.path("jvm"));
		section("Vaadin", s.path("vaadin"));
		section("Session memory", s.path("sessionMemory"));
		JsonNode services = s.path("services");
		if (!services.isMissingNode()) {
			h3("Business operations (" + num(services.path("calls")) + " calls, " + num(services.path("errors"))
					+ " errors)");
			StringBuilderTable t = new StringBuilderTable(List.of("Operation", "Calls", "Errors", "Mean ms",
					"Total ms"));
			for (JsonNode o : services.path("operations")) {
				t.row(text(o.path("operation"), "-"), num(o.path("calls")), num(o.path("errors")),
						num(o.path("meanMillis")), num(o.path("totalMillis")));
			}
			t.write();
		}
		JsonNode db = s.path("database");
		if (!db.isMissingNode()) {
			h3("PostgreSQL");
			StringBuilderTable t = new StringBuilderTable(List.of("Measure", "Value"));
			for (Map.Entry<String, JsonNode> e : db.properties()) {
				if (!"topStatements".equals(e.getKey())) {
					t.row(e.getKey(), value(e.getKey(), e.getValue()));
				}
			}
			t.write();
			if (!db.path("topStatements").isEmpty()) {
				h3("Top SQL statements during the run");
				out.append("<table><thead><tr><th>Statement</th><th class=\"n\">Calls</th><th class=\"n\">Mean ms</th>")
						.append("<th class=\"n\">Total ms</th><th class=\"n\">Share</th><th class=\"n\">Rows</th>")
						.append("</tr></thead><tbody>");
				for (JsonNode st : db.path("topStatements")) {
					out.append("<tr><td><pre>").append(esc(st.path("statement").asString())).append("</pre>")
							.append(st.path("beforeUnknown").asBoolean()
									? "<span class=\"muted\">not in the before snapshot; upper bound</span>" : "")
							.append("</td><td class=\"n\">").append(esc(num(st.path("calls"))))
							.append("</td><td class=\"n\">").append(esc(num(st.path("meanMillis"))))
							.append("</td><td class=\"n\">").append(esc(num(st.path("totalMillis"))))
							.append("</td><td class=\"n\">").append(esc(pct(st.path("share"))))
							.append("</td><td class=\"n\">").append(esc(num(st.path("rows")))).append("</td></tr>");
				}
				out.append("</tbody></table>");
			}
		}
		JsonNode custom = s.path("custom");
		if (!custom.isEmpty()) {
			h3("Application-specific evidence");
			out.append("<pre>").append(esc(pretty(custom))).append("</pre>");
		}
	}

	private void section(String title, JsonNode n) {
		if (n.isMissingNode() || n.isEmpty()) {
			return;
		}
		h3(title);
		StringBuilderTable t = new StringBuilderTable(List.of("Measure", "Value"));
		for (Map.Entry<String, JsonNode> e : n.properties()) {
			t.row(e.getKey(), value(e.getKey(), e.getValue()));
		}
		t.write();
	}

	private void notAssessed(JsonNode list) {
		h2("Not assessed");
		out.append("<ul>");
		for (JsonNode n : list) {
			out.append("<li>").append(esc(n.asString())).append("</li>");
		}
		out.append("</ul>");
	}

	// ------------------------------------------------------------------ helpers

	private final class StringBuilderTable {
		private final StringBuilder body = new StringBuilder();
		private final List<String> headers;

		StringBuilderTable(List<String> headers) {
			this.headers = headers;
		}

		void row(String... cells) {
			body.append("<tr>");
			for (String c : cells) {
				body.append("<td>").append(esc(c)).append("</td>");
			}
			body.append("</tr>");
		}

		void write() {
			out.append("<table><thead><tr>");
			headers.forEach(h -> out.append("<th>").append(esc(h)).append("</th>"));
			out.append("</tr></thead><tbody>").append(body).append("</tbody></table>");
		}
	}

	private void table(List<String> headers, List<List<String>> rows) {
		StringBuilderTable t = new StringBuilderTable(headers);
		rows.forEach(r -> t.row(r.toArray(String[]::new)));
		t.write();
	}

	private void h2(String s) {
		out.append("<h2>").append(esc(s)).append("</h2>");
	}

	private void h3(String s) {
		out.append("<h3>").append(esc(s)).append("</h3>");
	}

	private void kv(String label, String value) {
		out.append("<div><b>").append(esc(value)).append("</b><span>").append(esc(label)).append("</span></div>");
	}

	private static JsonNode latencyRow(JsonNode rows, String metric, String scope) {
		for (JsonNode r : rows) {
			if (metric.equals(r.path("metric").asString()) && scope.equals(r.path("scope").asString())) {
				return r;
			}
		}
		return null;
	}

	private static String value(String key, JsonNode v) {
		if (v.isNumber()) {
			String k = key.toLowerCase(Locale.ROOT);
			if (k.endsWith("bytes")) {
				return BottleneckAnalyzer.bytes(v.asDouble());
			}
			if (k.endsWith("ratio") || k.endsWith("overhead")) {
				return pct(v);
			}
			return fmt(v.asDouble());
		}
		return v.isString() ? v.asString() : v.toString();
	}

	private static String badge(String value) {
		return "<span class=\"badge " + attr(value) + "\">" + esc(value) + "</span>";
	}

	private static String text(JsonNode n, String fallback) {
		return n == null || n.isMissingNode() || n.isNull() ? fallback : n.asString();
	}

	private static String num(JsonNode n) {
		return n == null || !n.isNumber() ? "-" : fmt(n.asDouble());
	}

	private static String ms(JsonNode n) {
		return n == null || !n.isNumber() ? "-" : fmt(n.asDouble()) + " ms";
	}

	private static String pct(JsonNode n) {
		return n == null || !n.isNumber() ? "-" : BottleneckAnalyzer.pct(n.asDouble());
	}

	private static String unit(JsonNode n, String unit) {
		if (n == null || !n.isNumber()) {
			return "-";
		}
		return switch (unit) {
			case "ratio" -> BottleneckAnalyzer.pct(n.asDouble());
			case "bytes" -> BottleneckAnalyzer.bytes(n.asDouble());
			default -> fmt(n.asDouble());
		};
	}

	private static String signedPct(double ratio) {
		return (ratio > 0 ? "+" : "") + String.format(Locale.ROOT, "%.1f%%", ratio * 100);
	}

	private static String fmt(double v) {
		return BottleneckAnalyzer.fmt(v);
	}

	private static String pretty(JsonNode n) {
		return n == null || n.isMissingNode() ? "-" : n.toPrettyString();
	}

	/** Escapes text for HTML element content and quoted attribute values. */
	public static String esc(String s) {
		if (s == null) {
			return "";
		}
		StringBuilder b = new StringBuilder(s.length() + 16);
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			switch (c) {
				case '<' -> b.append("&lt;");
				case '>' -> b.append("&gt;");
				case '&' -> b.append("&amp;");
				case '"' -> b.append("&quot;");
				case '\'' -> b.append("&#39;");
				default -> b.append(c);
			}
		}
		return b.toString();
	}

	/** Restricts a value used as a CSS class name to safe characters. */
	private static String attr(String s) {
		return s == null ? "" : s.replaceAll("[^A-Za-z0-9_ -]", "");
	}
}
