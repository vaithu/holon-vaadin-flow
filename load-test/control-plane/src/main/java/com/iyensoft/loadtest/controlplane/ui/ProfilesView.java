package com.iyensoft.loadtest.controlplane.ui;

import com.iyensoft.loadtest.controlplane.definition.WorkloadDefinitionValidator;
import com.iyensoft.loadtest.controlplane.definition.WorkloadShape;
import com.iyensoft.loadtest.controlplane.domain.ProfileKind;
import com.iyensoft.loadtest.controlplane.domain.ValidationException;
import com.iyensoft.loadtest.controlplane.domain.WorkloadProfile;
import com.iyensoft.loadtest.controlplane.security.Roles;
import com.iyensoft.loadtest.controlplane.service.ProfileInput;
import com.iyensoft.loadtest.controlplane.service.ProfileService;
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
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Menu;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import jakarta.annotation.security.RolesAllowed;
import tools.jackson.databind.json.JsonMapper;

@Route("profiles")
@PageTitle("Test profiles")
@Menu(order = 2, title = "Test profiles")
@RolesAllowed(Roles.ADMIN)
public class ProfilesView extends Layout {

	private final ProfileService service;
	private final JsonMapper json;
	private final Grid<WorkloadProfile> grid = new Grid<>();

	public ProfilesView(ProfileService service, JsonMapper json) {
		this.service = service;
		this.json = json;
		setDisplay(Display.FLEX);
		setFlexDirection(FlexDirection.COLUMN);
		setGap(Gap.MEDIUM);
		addClassName(CssClasses.CLASS_PADDING_MEDIUM);
		setSizeFull();
		grid.addColumn(WorkloadProfile::key).setHeader("Key").setAutoWidth(true);
		grid.addColumn(WorkloadProfile::name).setHeader("Name");
		grid.addColumn(p -> p.kind().value()).setHeader("Kind").setAutoWidth(true);
		grid.addColumn(p -> shape(p, s -> s.executor())).setHeader("Executor").setAutoWidth(true);
		grid.addColumn(p -> shape(p, s -> String.valueOf(s.peakVus()))).setHeader("Peak VUs").setAutoWidth(true);
		grid.addColumn(p -> shape(p, s -> s.durationSeconds() + " s")).setHeader("Duration").setAutoWidth(true);
		grid.addColumn(p -> p.builtin() ? "built-in" : "").setHeader("").setAutoWidth(true);
		grid.setSizeFull();

		Layout actions = LayoutBuilder.create(Ui.primary("New profile", () -> dialog(null, false)),
				new Button("Copy", e -> selected(p -> dialog(p, true))),
				new Button("Edit", e -> selected(p -> dialog(p, false))),
				Ui.danger("Delete", () -> selected(p -> {
					if (Ui.attempt(() -> service.delete(p.key()))) {
						refresh();
					}
				}))).horizontal().spacing().build();
		add(new H2("Test profiles"), actions, grid);
		refresh();
	}

	private static String shape(WorkloadProfile p, java.util.function.Function<WorkloadShape, String> f) {
		try {
			return f.apply(WorkloadDefinitionValidator.validate(p.definition()));
		} catch (ValidationException e) {
			return "invalid";
		}
	}

	private void selected(java.util.function.Consumer<WorkloadProfile> action) {
		grid.asSingleSelect().getOptionalValue().ifPresentOrElse(action, () -> Ui.error("Select a profile first."));
	}

	private void refresh() {
		grid.setItems(service.list());
	}

	private void dialog(WorkloadProfile source, boolean copy) {
		TextField key = new TextField("Key");
		TextField name = new TextField("Name");
		ComboBox<ProfileKind> kind = new ComboBox<>("Kind");
		kind.setItems(ProfileKind.values());
		kind.setItemLabelGenerator(ProfileKind::value);
		TextArea definition = Ui.jsonArea("Definition (JSON, format version 1)");
		definition.setValue("""
				{
				  "executor": "ramping-vus",
				  "stages": [ { "duration": "2m", "target": 50 }, { "duration": "10m", "target": 50 },
				              { "duration": "1m", "target": 0 } ],
				  "thinkTime": { "actionMs": 1500, "pageMs": 3000 }
				}""");
		boolean editing = source != null && !copy;
		if (source != null) {
			key.setValue(copy ? source.key() + "-copy" : source.key());
			key.setReadOnly(editing);
			name.setValue(copy ? source.name() + " (copy)" : source.name());
			kind.setValue(source.kind());
			definition.setValue(Ui.pretty(json, source.definition()));
		}
		FormLayout form = new FormLayout(key, name, kind, definition);
		form.setColspan(definition, 2);
		Ui.formDialog(editing ? "Edit profile" : "New profile", form, () -> {
			WorkloadProfile saved = Ui.attempt(() -> {
				ProfileInput in = new ProfileInput(key.getValue().strip(), name.getValue(), kind.getValue(),
						Ui.parse(json, definition.getValue()));
				return editing ? service.update(source.key(), in) : service.create(in);
			});
			if (saved == null) {
				return false;
			}
			refresh();
			return true;
		}).open();
	}
}
