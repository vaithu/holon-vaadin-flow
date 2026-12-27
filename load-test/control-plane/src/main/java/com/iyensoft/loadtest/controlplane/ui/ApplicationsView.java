package com.iyensoft.loadtest.controlplane.ui;

import com.iyensoft.loadtest.controlplane.domain.Application;
import com.iyensoft.loadtest.controlplane.security.Roles;
import com.iyensoft.loadtest.controlplane.service.ApplicationInput;
import com.iyensoft.loadtest.controlplane.service.ApplicationService;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Menu;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import jakarta.annotation.security.RolesAllowed;

@Route("applications")
@PageTitle("Applications")
@Menu(order = 1, title = "Applications")
@RolesAllowed(Roles.ADMIN)
public class ApplicationsView extends Layout {

	private final ApplicationService service;
	private final Grid<Application> grid = new Grid<>();

	public ApplicationsView(ApplicationService service) {
		setDisplay(Display.FLEX);
		setFlexDirection(FlexDirection.COLUMN);
		setGap(Gap.MEDIUM);
		addClassName(com.holonplatform.vaadin.flow.components.CssClasses.CLASS_PADDING_MEDIUM);
		this.service = service;
		setSizeFull();
		grid.addColumn(Application::key).setHeader("Key").setAutoWidth(true);
		grid.addColumn(Application::name).setHeader("Name");
		grid.addColumn(Application::vaadinVersion).setHeader("Vaadin").setAutoWidth(true);
		grid.addColumn(Application::springBootVersion).setHeader("Spring Boot").setAutoWidth(true);
		grid.addColumn(Application::javaVersion).setHeader("Java").setAutoWidth(true);
		grid.addItemClickListener(e -> UI.getCurrent().navigate(ApplicationDetailView.class, e.getItem().key()));
		grid.setSizeFull();
		add(new H2("Applications under test"), Ui.primary("Register application", () -> openDialog(null)), grid);
		refresh();
	}

	private void refresh() {
		grid.setItems(service.list());
	}

	static void openDialog(ApplicationService service, Application existing, Runnable onSaved) {
		TextField key = new TextField("Key");
		key.setHelperText("lowercase, e.g. crm-app; cannot change later");
		TextField name = new TextField("Name");
		TextField vaadin = new TextField("Vaadin version");
		TextField boot = new TextField("Spring Boot version");
		TextField java = new TextField("Java version");
		TextArea description = new TextArea("Description");
		if (existing != null) {
			key.setValue(existing.key());
			key.setReadOnly(true);
			name.setValue(existing.name());
			vaadin.setValue(nn(existing.vaadinVersion()));
			boot.setValue(nn(existing.springBootVersion()));
			java.setValue(nn(existing.javaVersion()));
			description.setValue(nn(existing.description()));
		}
		FormLayout form = new FormLayout(key, name, vaadin, boot, java, description);
		form.setColspan(description, 2);
		Ui.formDialog(existing == null ? "Register application" : "Edit application", form, () -> {
			ApplicationInput in = new ApplicationInput(key.getValue().strip(), name.getValue(),
					Ui.nullIfBlank(description.getValue()), Ui.nullIfBlank(vaadin.getValue()),
					Ui.nullIfBlank(boot.getValue()), Ui.nullIfBlank(java.getValue()));
			boolean ok = Ui.attempt(() -> existing == null ? service.create(in) : service.update(existing.key(), in))
					!= null;
			if (ok) {
				onSaved.run();
			}
			return ok;
		}).open();
	}

	private void openDialog(Application existing) {
		openDialog(service, existing, this::refresh);
	}

	static String nn(String s) {
		return s == null ? "" : s;
	}
}
