package com.iyensoft.loadtest.controlplane.ui;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import com.iyensoft.loadtest.controlplane.report.HtmlReportRenderer;
import com.iyensoft.loadtest.controlplane.service.ReportService;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Report tab of a run: findings, baseline comparison and downloads. Downloads are served through session-bound
 * Vaadin handlers because the REST API uses a separate stateless authentication chain.
 */
class RunReportPanel extends Layout {

	private final transient ReportService reports;
	private final transient JsonMapper json;
	private final UUID runId;
	private final long runNumber;
	private final boolean terminal;

	RunReportPanel(ReportService reports, JsonMapper json, UUID runId, long runNumber, boolean terminal) {
		this.reports = reports;
		this.json = json;
		this.runId = runId;
		this.runNumber = runNumber;
		this.terminal = terminal;
		setDisplay(Display.FLEX);
		setFlexDirection(FlexDirection.COLUMN);
		setGap(Gap.MEDIUM);
		addClassName(com.holonplatform.vaadin.flow.components.CssClasses.CLASS_PADDING_NONE);
		addClassName(com.holonplatform.vaadin.flow.components.CssClasses.CLASS_UI_WIDTH_FULL);
		render();
	}

	private void render() {
		removeAll();
		JsonNode report = Ui.attempt(() -> reports.json(runId, ReportService.Request.DEFAULT));
		if (report == null) {
			add(new Span("The report could not be generated."));
			return;
		}

		Layout downloads = LayoutBuilder.create(
				download("Open HTML report", "run-" + runNumber + "-report.html", "text/html; charset=utf-8", true,
						() -> reports.render(runId, ReportService.Request.DEFAULT, ReportService.HTML).content()),
				download("Report JSON", "run-" + runNumber + "-report.json", "application/json", false,
						() -> reports.render(runId, ReportService.Request.DEFAULT, ReportService.JSON).content()),
				download("Raw export", "run-" + runNumber + "-export.json", "application/json", false,
						() -> json.writeValueAsString(reports.export(runId))),
				download("Metrics CSV", "run-" + runNumber + "-metrics.csv", "text/csv; charset=utf-8", false,
						() -> reports.metricsCsv(runId))).horizontal().spacing().alignItems(AlignItems.CENTER).build();
		if (terminal) {
			downloads.add(new Button("Regenerate", e -> {
				if (Ui.attempt(() -> reports.regenerate(runId)) != null) {
					Ui.success("Report regenerated");
				}
				render();
			}));
		}
		add(downloads);
		if (report.path("provisional").asBoolean()) {
			add(new Span("Provisional: the run has not finished, numbers may still change."));
		}

		add(new H3("Findings"));
		List<JsonNode> findings = list(report.path("findings"));
		if (findings.isEmpty()) {
			add(new Span("No thresholds were exceeded by the captured evidence."));
		} else {
			Grid<JsonNode> grid = new Grid<>();
			grid.addColumn(f -> f.path("severity").asString()).setHeader("Severity").setAutoWidth(true);
			grid.addColumn(f -> f.path("category").asString()).setHeader("Category").setAutoWidth(true);
			grid.addColumn(f -> f.path("title").asString()).setHeader("Finding").setFlexGrow(3);
			grid.addColumn(f -> f.path("threshold").asString()).setHeader("Threshold").setFlexGrow(2);
			grid.addColumn(f -> f.path("recommendation").asString("")).setHeader("Recommendation").setFlexGrow(3);
			grid.setItems(findings);
			grid.setAllRowsVisible(true);
			add(grid);
		}
		List<JsonNode> notAssessed = list(report.path("notAssessed"));
		if (!notAssessed.isEmpty()) {
			add(new Span("Not assessed: " + String.join("; ", notAssessed.stream().map(JsonNode::asString).toList())));
		}

		add(new H3("Comparison"));
		JsonNode comparison = report.path("comparison");
		if (!comparison.isObject()) {
			add(new Span("No baseline: no earlier passed run with the same environment and scenarios."));
			return;
		}
		JsonNode b = comparison.path("baseline");
		add(new Span("Baseline run #" + b.path("runNumber").asString() + ": " + comparison.path("regressions").asInt()
				+ " regression(s), " + comparison.path("improvements").asInt() + " improvement(s)"
				+ (comparison.path("comparable").asBoolean() ? "" : " - configurations differ: "
						+ String.join("; ", list(comparison.path("differences")).stream().map(JsonNode::asString)
								.toList()))));
		Grid<JsonNode> rows = new Grid<>();
		rows.addColumn(r -> r.path("metric").asString()).setHeader("Metric").setFlexGrow(2);
		rows.addColumn(r -> r.path("stat").asString()).setHeader("Stat");
		rows.addColumn(r -> number(r.path("baseline"))).setHeader("Baseline");
		rows.addColumn(r -> number(r.path("current"))).setHeader("Current");
		rows.addColumn(r -> r.path("verdict").asString() + (r.path("regression").asBoolean() ? " (regression)" : ""))
				.setHeader("Verdict");
		rows.setItems(list(comparison.path("rows")));
		rows.setAllRowsVisible(true);
		add(rows);
	}

	private static Anchor download(String text, String fileName, String contentType, boolean inline,
			Supplier<String> content) {
		DownloadHandler handler = DownloadHandler.fromInputStream(event -> {
			byte[] bytes = content.get().getBytes(StandardCharsets.UTF_8);
			event.getResponse().setHeader("X-Content-Type-Options", "nosniff");
			event.getResponse().setHeader("Cache-Control", "no-store");
			if (inline) {
				event.getResponse().setHeader("Content-Security-Policy", HtmlReportRenderer.CONTENT_SECURITY_POLICY);
			}
			return new DownloadResponse(new ByteArrayInputStream(bytes), fileName, contentType, bytes.length);
		});
		Anchor anchor = new Anchor(inline ? ((com.vaadin.flow.server.streams.AbstractDownloadHandler<?>) handler)
				.inline() : handler, text);
		if (inline) {
			anchor.setTarget("_blank");
		}
		return anchor;
	}

	private static List<JsonNode> list(JsonNode array) {
		List<JsonNode> out = new ArrayList<>();
		array.forEach(out::add);
		return out;
	}

	private static String number(JsonNode n) {
		return n.isNumber() ? "%.3f".formatted(n.asDouble()) : "";
	}
}
