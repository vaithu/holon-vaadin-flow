package com.iyensoft.loadtest.controlplane.report;

import static com.iyensoft.loadtest.controlplane.report.HtmlReportRenderer.esc;

import java.util.Map;

import tools.jackson.databind.JsonNode;

/**
 * Renders the capacity report as one self-contained HTML document with the same restrictions as the run report:
 * no scripts, no external resources, every value escaped.
 */
public final class CapacityReportRenderer {

	private static final String EXTRA_CSS = """
			.pass{background:var(--ok)}.fail{background:var(--crit)}.not_measured,.incomplete{background:var(--warn)}
			.not_run{background:var(--muted)}td.ev{font-size:12px;color:var(--muted)}
			""";

	private final StringBuilder out = new StringBuilder(32 * 1024);

	private CapacityReportRenderer() {
	}

	public static String render(JsonNode report) {
		return new CapacityReportRenderer().document(report);
	}

	private String document(JsonNode r) {
		String title = "Capacity report";
		out.append("<!DOCTYPE html>\n<html lang=\"en\"><head><meta charset=\"utf-8\">")
				.append("<meta http-equiv=\"Content-Security-Policy\" content=\"")
				.append(HtmlReportRenderer.CONTENT_SECURITY_POLICY)
				.append("\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
				.append("<title>").append(title).append("</title><style>").append(HtmlReportRenderer.CSS)
				.append(EXTRA_CSS).append("</style></head><body>");
		out.append("<header><h1>").append(title).append("</h1><div class=\"sub\">generated ")
				.append(esc(r.path("generatedAt").asString())).append("</div></header><main>");
		out.append("<p class=\"note\">").append(esc(r.path("summary").asString())).append("</p>");
		out.append("<h2>Stages</h2><table><thead><tr><th>Stage</th><th>Verdict</th><th>Run</th>")
				.append("<th class=\"n\">Protocol VUs</th><th class=\"n\">Browser users</th>")
				.append("<th class=\"n\">Logins</th><th class=\"n\">Server sessions</th>")
				.append("<th class=\"n\">DB transactions</th><th class=\"n\">Request p95 ms</th>")
				.append("<th class=\"n\">UIDL p95 ms</th></tr></thead><tbody>");
		for (JsonNode s : r.path("stages")) {
			JsonNode c = s.path("counts");
			JsonNode l = s.path("latency");
			out.append("<tr><td class=\"n\">").append(esc(s.path("stage").asString())).append("</td><td>")
					.append(badge(s.path("verdict").asString())).append("</td><td>")
					.append(s.has("run") ? "#" + esc(s.at("/run/runNumber").asString()) : "-").append("</td>");
			for (JsonNode v : new JsonNode[] { c.path("protocolVirtualUsers"), c.path("realBrowserUsers"),
					c.path("authenticatedLogins"), c.path("serverSessionsCreated"),
					c.path("databaseTransactionsCommitted"), l.path("requestP95Ms"), l.path("uidlP95Ms") }) {
				out.append("<td class=\"n\">").append(esc(num(v))).append("</td>");
			}
			out.append("</tr>");
		}
		out.append("</tbody></table>");

		for (JsonNode s : r.path("stages")) {
			if (s.has("checks")) {
				out.append("<h3>Stage ").append(esc(s.path("stage").asString())).append(": run #")
						.append(esc(s.at("/run/runNumber").asString())).append(" ")
						.append(esc(s.at("/run/label").asString(""))).append(" (")
						.append(esc(s.at("/run/status").asString())).append(")</h3>");
				checks(s);
			}
		}
		if (!r.path("workloads").isEmpty()) {
			out.append("<h2>Other workloads</h2>");
			for (JsonNode w : r.path("workloads")) {
				out.append("<h3>").append(esc(w.path("kind").asString())).append(": run #")
						.append(esc(w.at("/run/runNumber").asString())).append(" ")
						.append(esc(w.at("/run/label").asString(""))).append(" ").append(badge(w.path("verdict")
								.asString()))
						.append("</h3>");
				checks(w);
			}
		}
		out.append("<h2>Negative control (error detection)</h2>");
		JsonNode nc = r.path("negativeControl");
		if (nc.isNull() || nc.isMissingNode()) {
			out.append("<p class=\"muted\">None supplied.</p>");
		} else {
			out.append("<p>Run #").append(esc(nc.path("runNumber").asString())).append(" ")
					.append(badge(nc.path("status").asString())).append(" ").append(esc(nc.path("criterion")
							.asString()))
					.append("</p><p class=\"muted\">").append(esc(evidence(nc.path("evidence")))).append("</p>");
		}
		out.append("<h2>Caveats</h2><ul>");
		for (JsonNode c : r.path("caveats")) {
			out.append("<li>").append(esc(c.asString())).append("</li>");
		}
		out.append("</ul><footer>Report format ").append(esc(r.path("formatVersion").asString()))
				.append(" &middot; every check cites the measured values it used.</footer></main></body></html>\n");
		return out.toString();
	}

	private void checks(JsonNode s) {
		out.append("<table><thead><tr><th>Check</th><th>Status</th><th>Criterion</th><th>Evidence</th></tr></thead>")
				.append("<tbody>");
		for (JsonNode c : s.path("checks")) {
			out.append("<tr><td>").append(esc(c.path("title").asString())).append("</td><td>")
					.append(badge(c.path("status").asString())).append("</td><td>")
					.append(esc(c.path("criterion").asString())).append("</td><td class=\"ev\">")
					.append(esc(evidence(c.path("evidence")))).append("</td></tr>");
		}
		out.append("</tbody></table>");
		if (!s.path("findings").isEmpty()) {
			out.append("<p class=\"muted\">Findings: ");
			boolean first = true;
			for (JsonNode f : s.path("findings")) {
				out.append(first ? "" : "; ").append(esc(f.path("severity").asString() + " " + f.path("title")
						.asString()));
				first = false;
			}
			out.append("</p>");
		}
	}

	private static String evidence(JsonNode ev) {
		StringBuilder b = new StringBuilder();
		for (Map.Entry<String, JsonNode> e : ev.properties()) {
			if (!e.getValue().isNull()) {
				b.append(b.isEmpty() ? "" : ", ").append(e.getKey()).append('=').append(e.getValue().isNumber()
						? BottleneckAnalyzer.fmt(e.getValue().asDouble()) : e.getValue().asString());
			}
		}
		return b.toString();
	}

	private static String badge(String value) {
		return "<span class=\"badge " + (value == null ? "" : value.replaceAll("[^A-Za-z0-9_-]", "")) + "\">"
				+ esc(value == null ? "" : value.replace('_', ' ')) + "</span>";
	}

	private static String num(JsonNode n) {
		return n == null || !n.isNumber() ? "-" : BottleneckAnalyzer.fmt(n.asDouble());
	}
}
