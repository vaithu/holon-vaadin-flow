package com.iyensoft.loadtest.controlplane.ui;

import java.util.List;

import com.iyensoft.loadtest.controlplane.domain.Application;
import com.iyensoft.loadtest.controlplane.domain.CredentialPurpose;
import com.iyensoft.loadtest.controlplane.domain.CredentialRef;
import com.iyensoft.loadtest.controlplane.domain.Environment;
import com.iyensoft.loadtest.controlplane.domain.EnvironmentKind;
import com.iyensoft.loadtest.controlplane.domain.NotFoundException;
import com.iyensoft.loadtest.controlplane.domain.Scenario;
import com.iyensoft.loadtest.controlplane.domain.ScenarioVersion;
import com.iyensoft.loadtest.controlplane.domain.Tenant;
import com.iyensoft.loadtest.controlplane.security.Roles;
import com.iyensoft.loadtest.controlplane.service.ApplicationService;
import com.iyensoft.loadtest.controlplane.service.CredentialInput;
import com.iyensoft.loadtest.controlplane.service.EnvironmentInput;
import com.iyensoft.loadtest.controlplane.service.ScenarioInput;
import com.iyensoft.loadtest.controlplane.service.ScenarioService;
import com.iyensoft.loadtest.controlplane.service.ScenarioVersionInput;
import com.iyensoft.loadtest.controlplane.service.TenantInput;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.tabs.TabSheet;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEvent;
import com.vaadin.flow.router.HasUrlParameter;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouterLink;

import jakarta.annotation.security.RolesAllowed;
import tools.jackson.databind.json.JsonMapper;

/** One application: its environments (with credential references and tenants) and its scenarios. */
@Route("application")
@PageTitle("Application")
@RolesAllowed(Roles.ADMIN)
public class ApplicationDetailView extends Layout implements HasUrlParameter<String> {

	private final ApplicationService applications;
	private final ScenarioService scenarios;
	private final JsonMapper json;
	private Application app;

	private final Grid<Environment> environments = new Grid<>();
	private final Grid<CredentialRef> credentials = new Grid<>();
	private final Grid<Tenant> tenants = new Grid<>();
	private final Grid<Scenario> scenarioGrid = new Grid<>();
	private final Grid<ScenarioVersion> versions = new Grid<>();

	public ApplicationDetailView(ApplicationService applications, ScenarioService scenarios, JsonMapper json) {
		this.applications = applications;
		this.scenarios = scenarios;
		this.json = json;
		setDisplay(Display.FLEX);
		setFlexDirection(FlexDirection.COLUMN);
		setGap(Gap.MEDIUM);
		addClassName(CssClasses.CLASS_PADDING_MEDIUM);
		setSizeFull();
	}

	@Override
	public void setParameter(BeforeEvent event, String appKey) {
		removeAll();
		try {
			app = applications.get(appKey);
		} catch (NotFoundException e) {
			add(new H2("Application '" + appKey + "' not found"),
					new RouterLink("Back to applications", ApplicationsView.class));
			return;
		}
		Layout actions = LayoutBuilder.create(new RouterLink("All applications", ApplicationsView.class),
				new Button("Edit", e -> ApplicationsView.openDialog(applications, app,
						() -> UI.getCurrent().getPage().reload())),
				Ui.danger("Delete", () -> {
					if (Ui.attempt(() -> applications.delete(app.key()))) {
						UI.getCurrent().navigate(ApplicationsView.class);
					}
				})).horizontal().spacing().build();
		TabSheet tabs = new TabSheet();
		tabs.add("Environments", environmentsTab());
		tabs.add("Scenarios", scenariosTab());
		tabs.setWidthFull();
		add(new H2(app.name() + " (" + app.key() + ")"), actions, tabs);
		refreshEnvironments();
		refreshScenarios();
	}

	// ------------------------------------------------------------------ environments

	private Layout environmentsTab() {
		environments.addColumn(Environment::key).setHeader("Key").setAutoWidth(true);
		environments.addColumn(Environment::name).setHeader("Name");
		environments.addColumn(e -> e.kind().value()).setHeader("Kind").setAutoWidth(true);
		environments.addColumn(Environment::baseUrl).setHeader("Base URL");
		environments.addColumn(e -> e.allowDestructive() ? "yes" : "no").setHeader("Destructive").setAutoWidth(true);
		environments.setAllRowsVisible(true);
		environments.asSingleSelect().addValueChangeListener(e -> refreshEnvironmentChildren());

		credentials.addColumn(c -> c.purpose().value()).setHeader("Purpose");
		credentials.addColumn(CredentialRef::username).setHeader("Username");
		credentials.addColumn(CredentialRef::secretRef).setHeader("Secret reference");
		credentials.setAllRowsVisible(true);
		tenants.addColumn(Tenant::key).setHeader("Key");
		tenants.addColumn(Tenant::name).setHeader("Name");
		tenants.addColumn(Tenant::userCount).setHeader("Users");
		tenants.setAllRowsVisible(true);

		Layout envActions = LayoutBuilder.create(
				Ui.primary("Add environment", () -> environmentDialog(null)),
				new Button("Edit", e -> selectedEnvironment(this::environmentDialog)),
				Ui.danger("Delete", () -> selectedEnvironment(env -> {
					if (Ui.attempt(() -> applications.deleteEnvironment(app.key(), env.key()))) {
						refreshEnvironments();
					}
				}))).horizontal().spacing().build();
		Layout credentialActions = LayoutBuilder.create(
				new Button("Set credential reference", e -> selectedEnvironment(this::credentialDialog)),
				Ui.danger("Remove", () -> selectedEnvironment(env -> credentials.asSingleSelect().getOptionalValue()
						.ifPresent(c -> {
							Ui.attempt(() -> applications.deleteCredential(app.key(), env.key(), c.purpose()));
							refreshEnvironmentChildren();
						})))).horizontal().spacing().build();
		Layout tenantActions = LayoutBuilder.create(
				new Button("Add or update tenant", e -> selectedEnvironment(this::tenantDialog)),
				Ui.danger("Remove", () -> selectedEnvironment(env -> tenants.asSingleSelect().getOptionalValue()
						.ifPresent(t -> {
							Ui.attempt(() -> applications.deleteTenant(app.key(), env.key(), t.key()));
							refreshEnvironmentChildren();
						})))).horizontal().spacing().build();
		Layout tab = LayoutBuilder.create(envActions, environments,
				new H3("Credential references of the selected environment"), credentialActions, credentials,
				new H3("Tenants of the selected environment"), tenantActions, tenants).vertical().spacing()
				.styleName(CssClasses.CLASS_UI_WIDTH_FULL).build();
		return tab;
	}

	private void selectedEnvironment(java.util.function.Consumer<Environment> action) {
		environments.asSingleSelect().getOptionalValue().ifPresentOrElse(action,
				() -> Ui.error("Select an environment first."));
	}

	private void refreshEnvironments() {
		environments.setItems(applications.environments(app.key()));
		refreshEnvironmentChildren();
	}

	private void refreshEnvironmentChildren() {
		Environment env = environments.asSingleSelect().getValue();
		credentials.setItems(env == null ? List.of() : applications.credentials(app.key(), env.key()));
		tenants.setItems(env == null ? List.of() : applications.tenants(app.key(), env.key()));
	}

	private void environmentDialog(Environment existing) {
		TextField key = new TextField("Key");
		TextField name = new TextField("Name");
		ComboBox<EnvironmentKind> kind = new ComboBox<>("Kind");
		kind.setItems(EnvironmentKind.values());
		kind.setItemLabelGenerator(EnvironmentKind::value);
		TextField baseUrl = new TextField("Base URL");
		TextField evidenceUrl = new TextField("Evidence URL");
		TextField metricsUrl = new TextField("Metrics URL");
		Checkbox destructive = new Checkbox("Allow data-modifying scenarios");
		kind.addValueChangeListener(e -> {
			boolean production = e.getValue() == EnvironmentKind.PRODUCTION;
			destructive.setEnabled(!production);
			if (production) {
				destructive.setValue(false);
			}
		});
		if (existing != null) {
			key.setValue(existing.key());
			key.setReadOnly(true);
			name.setValue(existing.name());
			kind.setValue(existing.kind());
			baseUrl.setValue(existing.baseUrl());
			evidenceUrl.setValue(ApplicationsView.nn(existing.evidenceUrl()));
			metricsUrl.setValue(ApplicationsView.nn(existing.metricsUrl()));
			destructive.setValue(existing.allowDestructive());
		}
		FormLayout form = new FormLayout(key, name, kind, baseUrl, evidenceUrl, metricsUrl, destructive);
		Ui.formDialog(existing == null ? "Add environment" : "Edit environment", form, () -> {
			EnvironmentInput in = new EnvironmentInput(key.getValue().strip(), name.getValue(), kind.getValue(),
					baseUrl.getValue().strip(), Ui.nullIfBlank(evidenceUrl.getValue()),
					Ui.nullIfBlank(metricsUrl.getValue()), destructive.getValue());
			boolean ok = Ui.attempt(() -> existing == null ? applications.createEnvironment(app.key(), in)
					: applications.updateEnvironment(app.key(), existing.key(), in)) != null;
			if (ok) {
				refreshEnvironments();
			}
			return ok;
		}).open();
	}

	private void credentialDialog(Environment env) {
		ComboBox<CredentialPurpose> purpose = new ComboBox<>("Purpose");
		purpose.setItems(CredentialPurpose.values());
		purpose.setItemLabelGenerator(CredentialPurpose::value);
		TextField username = new TextField("Username");
		TextField secretRef = new TextField("Secret reference");
		secretRef.setHelperText("e.g. docker-secret:crm_test_password or env:CRM_TEST_PASSWORD - never the secret");
		FormLayout form = new FormLayout(purpose, username, secretRef);
		form.setColspan(secretRef, 2);
		Ui.formDialog("Credential reference for " + env.key(), form, () -> {
			if (purpose.getValue() == null) {
				Ui.error("Choose a purpose.");
				return false;
			}
			boolean ok = Ui.attempt(() -> applications.putCredential(app.key(), env.key(), purpose.getValue(),
					new CredentialInput(Ui.nullIfBlank(username.getValue()), secretRef.getValue().strip()))) != null;
			if (ok) {
				refreshEnvironmentChildren();
			}
			return ok;
		}).open();
	}

	private void tenantDialog(Environment env) {
		TextField key = new TextField("Key");
		TextField name = new TextField("Name");
		IntegerField users = new IntegerField("Users");
		users.setValue(0);
		users.setMin(0);
		Ui.formDialog("Tenant in " + env.key(), new FormLayout(key, name, users), () -> {
			boolean ok = Ui.attempt(() -> applications.putTenant(app.key(), env.key(), new TenantInput(
					key.getValue().strip(), name.getValue(), users.getValue() == null ? 0 : users.getValue())))
					!= null;
			if (ok) {
				refreshEnvironmentChildren();
			}
			return ok;
		}).open();
	}

	// ------------------------------------------------------------------ scenarios

	private Layout scenariosTab() {
		scenarioGrid.addColumn(Scenario::key).setHeader("Key").setAutoWidth(true);
		scenarioGrid.addColumn(Scenario::name).setHeader("Name");
		scenarioGrid.addColumn(s -> s.modifiesData() ? "yes" : "no").setHeader("Modifies data").setAutoWidth(true);
		scenarioGrid.addColumn(s -> s.latestVersion() == null ? "-" : "v" + s.latestVersion()).setHeader("Latest")
				.setAutoWidth(true);
		scenarioGrid.setAllRowsVisible(true);
		scenarioGrid.asSingleSelect().addValueChangeListener(e -> refreshVersions());

		versions.addColumn(ScenarioVersion::version).setHeader("Version").setAutoWidth(true);
		versions.addColumn(v -> v.definition().path("engine").asString("")).setHeader("Engine").setAutoWidth(true);
		versions.addColumn(ScenarioVersion::converterId).setHeader("Converter");
		versions.addColumn(ScenarioVersion::createdBy).setHeader("Created by");
		versions.addColumn(v -> Ui.time(v.createdAt())).setHeader("Created");
		versions.setAllRowsVisible(true);
		versions.addItemClickListener(e -> {
			Dialog d = new Dialog("Definition v" + e.getItem().version());
			d.add(Ui.pre(Ui.pretty(json, e.getItem().definition())));
			d.setWidth("min(60em, 95vw)");
			d.getFooter().add(new Button("Close", c -> d.close()));
			d.open();
		});

		Layout actions = LayoutBuilder.create(Ui.primary("Add scenario", () -> scenarioDialog(null)),
				new Button("Edit", e -> selectedScenario(this::scenarioDialog)),
				new Button("Add version", e -> selectedScenario(this::versionDialog)),
				Ui.danger("Delete", () -> selectedScenario(s -> {
					if (Ui.attempt(() -> scenarios.delete(app.key(), s.key()))) {
						refreshScenarios();
					}
				}))).horizontal().spacing().build();
		Layout tab = LayoutBuilder.create(actions, scenarioGrid,
				new H3("Versions of the selected scenario (click to view)"), versions).vertical().spacing()
				.styleName(CssClasses.CLASS_UI_WIDTH_FULL).build();
		return tab;
	}

	private void selectedScenario(java.util.function.Consumer<Scenario> action) {
		scenarioGrid.asSingleSelect().getOptionalValue().ifPresentOrElse(action,
				() -> Ui.error("Select a scenario first."));
	}

	private void refreshScenarios() {
		scenarioGrid.setItems(scenarios.list(app.key()));
		refreshVersions();
	}

	private void refreshVersions() {
		Scenario s = scenarioGrid.asSingleSelect().getValue();
		versions.setItems(s == null ? List.of() : scenarios.versions(app.key(), s.key()));
	}

	private void scenarioDialog(Scenario existing) {
		TextField key = new TextField("Key");
		TextField name = new TextField("Name");
		Checkbox modifies = new Checkbox("Modifies data", true);
		TextArea description = new TextArea("Description");
		if (existing != null) {
			key.setValue(existing.key());
			key.setReadOnly(true);
			name.setValue(existing.name());
			modifies.setValue(existing.modifiesData());
			description.setValue(ApplicationsView.nn(existing.description()));
		}
		FormLayout form = new FormLayout(key, name, modifies, description);
		form.setColspan(description, 2);
		Ui.formDialog(existing == null ? "Add scenario" : "Edit scenario", form, () -> {
			ScenarioInput in = new ScenarioInput(key.getValue().strip(), name.getValue(),
					Ui.nullIfBlank(description.getValue()), modifies.getValue());
			boolean ok = Ui.attempt(() -> existing == null ? scenarios.create(app.key(), in)
					: scenarios.update(app.key(), existing.key(), in)) != null;
			if (ok) {
				refreshScenarios();
			}
			return ok;
		}).open();
	}

	private void versionDialog(Scenario scenario) {
		TextArea definition = Ui.jsonArea("Definition (JSON, format version 1)");
		definition.setValue("""
				{
				  "formatVersion": 1,
				  "engine": "k6",
				  "script": { "ref": "scenarios/%s.js" },
				  "thinkTime": { "actionMs": 1500, "pageMs": 3000 }
				}""".formatted(scenario.key()));
		TextField converter = new TextField("Converter id");
		TextField converterVersion = new TextField("Converter version");
		FormLayout form = new FormLayout(definition, converter, converterVersion);
		form.setColspan(definition, 2);
		Ui.formDialog("New version of " + scenario.key(), form, () -> {
			ScenarioVersion v = Ui.attempt(() -> scenarios.addVersion(app.key(), scenario.key(),
					new ScenarioVersionInput(Ui.parse(json, definition.getValue()),
							Ui.nullIfBlank(converter.getValue()), Ui.nullIfBlank(converterVersion.getValue()), null,
							null)));
			if (v == null) {
				return false;
			}
			Ui.success("Saved version " + v.version());
			refreshScenarios();
			return true;
		}).open();
	}
}
