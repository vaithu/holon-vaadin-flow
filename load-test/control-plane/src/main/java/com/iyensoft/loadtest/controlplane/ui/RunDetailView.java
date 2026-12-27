package com.iyensoft.loadtest.controlplane.ui;

import java.util.UUID;

import com.iyensoft.loadtest.controlplane.domain.RunEvidence;
import com.iyensoft.loadtest.controlplane.domain.RunMetric;
import com.iyensoft.loadtest.controlplane.domain.RunStatus;
import com.iyensoft.loadtest.controlplane.domain.RunSummary;
import com.iyensoft.loadtest.controlplane.domain.RunWorker;
import com.iyensoft.loadtest.controlplane.domain.NotFoundException;
import com.iyensoft.loadtest.controlplane.security.Roles;
import com.iyensoft.loadtest.controlplane.service.CompleteRunInput;
import com.iyensoft.loadtest.controlplane.service.ReportService;
import com.iyensoft.loadtest.controlplane.service.ResultService;
import com.iyensoft.loadtest.controlplane.service.RunDetail;
import com.iyensoft.loadtest.controlplane.service.RunService;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.tabs.TabSheet;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;

import jakarta.annotation.security.RolesAllowed;
import tools.jackson.databind.json.JsonMapper;

@Route("run")
@PageTitle("Test run")
@RolesAllowed(Roles.ADMIN)
public class RunDetailView extends Layout implements HasUrlParameter<Long> {

	private final RunService runs;
	private final ResultService results;
	private final ReportService reports;
	private final JsonMapper json;
	private UUID runId;

	public RunDetailView(RunService runs, ResultService results, ReportService reports, JsonMapper json) {
		this.runs = runs;
		this.results = results;
		this.reports = reports;
		this.json = json;
		setDisplay(Display.FLEX);
		setFlexDirection(FlexDirection.COLUMN);
		setGap(Gap.MEDIUM);
		addClassName(CssClasses.CLASS_PADDING_MEDIUM);
		setSizeFull();
	}

	@Override
	public void setParameter(BeforeEvent event, Long runNumber) {
		try {
			runId = runs.getByNumber(runNumber).id();
		} catch (NotFoundException e) {
			removeAll();
			add(new H2("Run #" + runNumber + " not found"), new RouterLink("Back to runs", RunsView.class));
			return;
		}
		render();
	}

	private void render() {
		removeAll();
		RunDetail detail = runs.detail(runId);
		RunSummary run = detail.run();

		Layout actions = LayoutBuilder.create(new RouterLink("All runs", RunsView.class)).horizontal().spacing().build();
		if (run.status() == RunStatus.PENDING) {
			actions.add(Ui.primary("Start", () -> {
				if (Ui.attempt(() -> runs.start(runId)) != null) {
					Ui.success("Run started; workers allocated");
				}
				render();
			}));
		}
		if (run.status() == RunStatus.RUNNING) {
			actions.add(new Button("Complete...", e -> openCompleteDialog()));
		}
		if (!run.status().terminal()) {
			actions.add(Ui.danger("Abort", () -> {
				Ui.attempt(() -> runs.abort(runId, null));
				render();
			}));
		}
		actions.add(new Button("Refresh", e -> render()));

		FormLayout summary = new FormLayout();
		summary.addFormItem(new Span(run.applicationKey()), "Application");
		summary.addFormItem(new Span(run.environmentKey()), "Environment");
		summary.addFormItem(new Span(run.profileKey()), "Profile");
		summary.addFormItem(new Span(String.valueOf(run.peakVus())), "Peak VUs");
		summary.addFormItem(new Span(run.status().value()), "Status");
		summary.addFormItem(new Span(run.statusReason() == null ? "" : run.statusReason()), "Reason");
		summary.addFormItem(new Span(run.requestedBy() == null ? "" : run.requestedBy()), "Requested by");
		summary.addFormItem(new Span(Ui.time(run.createdAt())), "Created");
		summary.addFormItem(new Span(Ui.time(run.startedAt())), "Started");
		summary.addFormItem(new Span(Ui.time(run.finishedAt())), "Finished");

		Grid<RunWorker> workers = new Grid<>();
		workers.addColumn(RunWorker::workerName).setHeader("Worker");
		workers.addColumn(w -> w.kind().value()).setHeader("Engine");
		workers.addColumn(RunWorker::assignedVus).setHeader("VUs");
		workers.addColumn(w -> w.status().value()).setHeader("Status");
		workers.addColumn(w -> w.health() == null ? "" : json.writeValueAsString(w.health())).setHeader("Health")
				.setFlexGrow(3);
		workers.setItems(detail.workers());
		workers.setAllRowsVisible(true);

		Grid<RunMetric> metrics = new Grid<>();
		metrics.addColumn(RunMetric::metricKey).setHeader("Metric").setSortable(true);
		metrics.addColumn(RunMetric::scope).setHeader("Scope").setSortable(true);
		metrics.addColumn(RunMetric::stat).setHeader("Stat");
		metrics.addColumn(m -> "%.3f".formatted(m.value())).setHeader("Value");
		metrics.setItems(results.metrics(runId));
		metrics.setHeight("30em");

		Layout evidence = LayoutBuilder.create().vertical().spacing()
				.styleName(CssClasses.CLASS_UI_WIDTH_FULL).build();
		if (detail.evidence().isEmpty()) {
			evidence.add(new Span("No evidence captured yet."));
		}
		for (RunEvidence e : detail.evidence()) {
			evidence.add(new H3(e.phase().value() + " (" + Ui.time(e.capturedAt()) + ")"),
					Ui.pre(Ui.pretty(json, e.payload())));
		}

		TabSheet tabs = new TabSheet();
		tabs.add("Workers", workers);
		tabs.add("Report", new RunReportPanel(reports, json, runId, run.runNumber(), run.status().terminal()));
		tabs.add("Metrics", metrics);
		tabs.add("Evidence", evidence);
		tabs.add("Configuration", Ui.pre(Ui.pretty(json, detail.configuration())));
		tabs.setWidthFull();

		add(new H2("Run #" + run.runNumber() + (run.label() == null ? "" : " - " + run.label())), actions, summary,
				tabs);
	}

	private void openCompleteDialog() {
		ComboBox<RunStatus> status = new ComboBox<>("Result");
		status.setItems(RunStatus.PASSED, RunStatus.FAILED, RunStatus.ERROR);
		status.setItemLabelGenerator(RunStatus::value);
		status.setValue(RunStatus.PASSED);
		TextField reason = new TextField("Reason");
		reason.setWidthFull();
		Ui.formDialog("Complete run", new FormLayout(status, reason), () -> {
			boolean ok = Ui.attempt(() -> runs.complete(runId,
					new CompleteRunInput(status.getValue(), Ui.nullIfBlank(reason.getValue())))) != null;
			render();
			return ok;
		}).open();
	}
}
