package com.iyensoft.loadtest.controlplane.ui;

import com.iyensoft.loadtest.controlplane.domain.Worker;
import com.iyensoft.loadtest.controlplane.security.Roles;
import com.iyensoft.loadtest.controlplane.service.WorkerService;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.Display;
import com.holonplatform.vaadin.flow.internal.utility.FlexDirection;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.Menu;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import jakarta.annotation.security.RolesAllowed;
import tools.jackson.databind.json.JsonMapper;

/** Workers register themselves through the API; this view shows their state. */
@Route("workers")
@PageTitle("Workers")
@Menu(order = 3, title = "Workers")
@RolesAllowed(Roles.ADMIN)
public class WorkersView extends Layout {

	private final WorkerService service;
	private final Grid<Worker> grid = new Grid<>();

	public WorkersView(WorkerService service, JsonMapper json) {
		this.service = service;
		setDisplay(Display.FLEX);
		setFlexDirection(FlexDirection.COLUMN);
		setGap(Gap.MEDIUM);
		addClassName(com.holonplatform.vaadin.flow.components.CssClasses.CLASS_PADDING_MEDIUM);
		setSizeFull();
		grid.addColumn(Worker::name).setHeader("Name").setAutoWidth(true);
		grid.addColumn(w -> w.kind().value()).setHeader("Engine").setAutoWidth(true);
		grid.addColumn(Worker::host).setHeader("Host").setAutoWidth(true);
		grid.addColumn(Worker::toolVersion).setHeader("Tool").setAutoWidth(true);
		grid.addColumn(Worker::maxVus).setHeader("Max VUs").setAutoWidth(true);
		grid.addColumn(w -> w.status().value()).setHeader("Status").setAutoWidth(true);
		grid.addColumn(w -> Ui.time(w.lastHeartbeatAt())).setHeader("Last heartbeat").setAutoWidth(true);
		grid.addColumn(w -> w.lastHealth() == null ? "" : json.writeValueAsString(w.lastHealth()))
				.setHeader("Last health").setFlexGrow(2);
		grid.setSizeFull();
		Layout actions = LayoutBuilder.create(new Button("Refresh", e -> refresh()),
				Ui.danger("Delete offline worker", () -> grid.asSingleSelect().getOptionalValue().ifPresentOrElse(w -> {
					if (Ui.attempt(() -> service.delete(w.id()))) {
						refresh();
					}
				}, () -> Ui.error("Select a worker first.")))).horizontal().spacing().build();
		add(new H2("Workers"),
				new Span("Workers register and send heartbeats through the API with the worker account."), actions,
				grid);
		refresh();
	}

	private void refresh() {
		grid.setItems(service.list());
	}
}
