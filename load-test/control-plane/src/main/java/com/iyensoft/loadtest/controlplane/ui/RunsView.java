package com.iyensoft.loadtest.controlplane.ui;

import java.util.List;

import com.iyensoft.loadtest.controlplane.domain.Application;
import com.iyensoft.loadtest.controlplane.domain.Environment;
import com.iyensoft.loadtest.controlplane.domain.EnvironmentKind;
import com.iyensoft.loadtest.controlplane.domain.RunStatus;
import com.iyensoft.loadtest.controlplane.domain.RunSummary;
import com.iyensoft.loadtest.controlplane.domain.Scenario;
import com.iyensoft.loadtest.controlplane.domain.WorkloadProfile;
import com.iyensoft.loadtest.controlplane.security.Roles;
import com.iyensoft.loadtest.controlplane.service.ApplicationService;
import com.iyensoft.loadtest.controlplane.service.CreateRunInput;
import com.iyensoft.loadtest.controlplane.service.ProfileService;
import com.iyensoft.loadtest.controlplane.service.RunScenarioInput;
import com.iyensoft.loadtest.controlplane.service.RunService;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.iyensoft.loadtest.controlplane.service.ScenarioService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Menu;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;

import jakarta.annotation.security.RolesAllowed;

@Route("")
@RouteAlias("runs")
@PageTitle("Test runs")
@Menu(order = 0, title = "Test runs")
@RolesAllowed(Roles.ADMIN)
public class RunsView extends Layout {

	private final RunService runs;
	private final ApplicationService applications;
	private final ScenarioService scenarios;
	private final ProfileService profiles;
	private final Grid<RunSummary> grid = new Grid<>();
	private final ComboBox<String> appFilter = new ComboBox<>("Application");
	private final ComboBox<RunStatus> statusFilter = new ComboBox<>("Status");

	public RunsView(RunService runs, ApplicationService applications, ScenarioService scenarios,
			ProfileService profiles) {
		this.runs = runs;
		this.applications = applications;
		this.scenarios = scenarios;
		this.profiles = profiles;
		setDisplay(Display.FLEX);
		setFlexDirection(FlexDirection.COLUMN);
		setGap(Gap.MEDIUM);
		addClassName(CssClasses.CLASS_PADDING_MEDIUM);
		setSizeFull();

		appFilter.setItems(applications.list().stream().map(Application::key).toList());
		appFilter.setClearButtonVisible(true);
		statusFilter.setItems(RunStatus.values());
		statusFilter.setItemLabelGenerator(RunStatus::value);
		statusFilter.setClearButtonVisible(true);
		appFilter.addValueChangeListener(e -> refresh());
		statusFilter.addValueChangeListener(e -> refresh());
		Button create = Ui.primary("New run", this::openCreateDialog);
		Button reload = new Button("Refresh", e -> refresh());
		Layout toolbar = LayoutBuilder.create(appFilter, statusFilter, reload, create)
				.horizontal().spacing().alignItems(AlignItems.BASELINE).build();

		grid.addColumn(RunSummary::runNumber).setHeader("#").setAutoWidth(true).setFlexGrow(0);
		grid.addColumn(RunSummary::applicationKey).setHeader("Application").setAutoWidth(true);
		grid.addColumn(RunSummary::environmentKey).setHeader("Environment").setAutoWidth(true);
		grid.addColumn(RunSummary::profileKey).setHeader("Profile").setAutoWidth(true);
		grid.addColumn(RunSummary::label).setHeader("Label");
		grid.addColumn(r -> r.status().value()).setHeader("Status").setAutoWidth(true);
		grid.addColumn(RunSummary::peakVus).setHeader("Peak VUs").setAutoWidth(true);
		grid.addColumn(RunSummary::requestedBy).setHeader("Requested by").setAutoWidth(true);
		grid.addColumn(r -> Ui.time(r.createdAt())).setHeader("Created").setAutoWidth(true);
		grid.addItemClickListener(e -> UI.getCurrent().navigate(RunDetailView.class, e.getItem().runNumber()));
		grid.setSizeFull();

		add(new H2("Test runs"), toolbar, grid);
		refresh();
	}

	private void refresh() {
		grid.setItems(runs.list(appFilter.getValue(), statusFilter.getValue(), 200));
	}

	private void openCreateDialog() {
		ComboBox<Application> app = new ComboBox<>("Application");
		app.setItems(applications.list());
		app.setItemLabelGenerator(a -> a.key() + " - " + a.name());
		ComboBox<Environment> env = new ComboBox<>("Environment");
		env.setItemLabelGenerator(e -> e.key() + " (" + e.kind().value() + ")");
		MultiSelectComboBox<Scenario> scenarioBox = new MultiSelectComboBox<>("Scenarios (latest version, weight 1)");
		scenarioBox.setItemLabelGenerator(s -> s.key() + " v" + s.latestVersion()
				+ (s.modifiesData() ? " (writes)" : ""));
		ComboBox<WorkloadProfile> profile = new ComboBox<>("Profile");
		profile.setItems(profiles.list());
		profile.setItemLabelGenerator(p -> p.key() + " - " + p.name());
		TextField label = new TextField("Label");
		IntegerField browserUsers = new IntegerField("Browser users");
		browserUsers.setMin(0);
		browserUsers.setHelperText("Real browsers for Playwright scenarios; empty uses the profile's browserUsers");
		Checkbox confirmProduction = new Checkbox("I confirm running against a production environment");
		confirmProduction.setVisible(false);

		app.addValueChangeListener(e -> {
			env.clear();
			scenarioBox.clear();
			List<Environment> envs = e.getValue() == null ? List.of() : applications.environments(e.getValue().key());
			env.setItems(envs);
			scenarioBox.setItems(e.getValue() == null ? List.of()
					: scenarios.list(e.getValue().key()).stream().filter(s -> s.latestVersion() != null).toList());
		});
		env.addValueChangeListener(e -> confirmProduction
				.setVisible(e.getValue() != null && e.getValue().kind() == EnvironmentKind.PRODUCTION));

		FormLayout form = new FormLayout(app, env, profile, label, scenarioBox, browserUsers, confirmProduction);
		form.setColspan(scenarioBox, 2);
		form.setColspan(confirmProduction, 2);
		Ui.formDialog("New test run", form, () -> {
			if (app.getValue() == null || env.getValue() == null || profile.getValue() == null) {
				Ui.error("Choose an application, environment and profile.");
				return false;
			}
			List<RunScenarioInput> selected = scenarioBox.getSelectedItems().stream()
					.map(s -> new RunScenarioInput(s.key(), null, 1)).toList();
			RunSummary created = Ui.attempt(() -> runs.create(new CreateRunInput(app.getValue().key(),
					env.getValue().key(), profile.getValue().key(), Ui.nullIfBlank(label.getValue()), selected,
					confirmProduction.getValue(), browserUsers.getValue())));
			if (created == null) {
				return false;
			}
			Ui.success("Run #" + created.runNumber() + " created");
			refresh();
			return true;
		}).open();
	}
}
