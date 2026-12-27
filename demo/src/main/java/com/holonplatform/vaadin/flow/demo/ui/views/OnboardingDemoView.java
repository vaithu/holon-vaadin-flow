package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.components.CssClasses;
import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.holonplatform.vaadin.flow.components.Layout;
import com.holonplatform.vaadin.flow.components.builders.LayoutBuilder;
import com.holonplatform.vaadin.flow.internal.utility.AlignItems;
import com.holonplatform.vaadin.flow.internal.utility.Gap;
import com.holonplatform.vaadin.flow.demo.workflow.DemoUser;
import com.holonplatform.vaadin.flow.demo.workflow.OnboardingStore;
import com.iyensoft.vaadin.flow.bpmn.BpmnMarker;
import com.iyensoft.vaadin.flow.bpmn.BpmnViewer;
import com.iyensoft.vaadin.flow.bpmn.flowable.ActivityState;
import com.iyensoft.vaadin.flow.bpmn.flowable.BpmnDeployer;
import com.iyensoft.vaadin.flow.bpmn.flowable.TaskInfo;
import com.iyensoft.vaadin.flow.bpmn.flowable.WorkflowService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.holonplatform.vaadin.flow.util.LucideIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Map;

/**
 * Employee onboarding: work that happens in parallel.
 *
 * <p>Three departments prepare for a new hire at the same time. The diagram's parallel gateways
 * start all three and hold the process until every one is done, so no code has to keep track of
 * "who is still outstanding". Switch between Dave (IT), Erin (HR) and Frank (facilities) and
 * complete each task; watch the diagram show all three waiting at once, then the join release.
 *
 * <p>Every toolbar sits above the canvas; the bottom-right corner is kept clear for the bpmn.io
 * watermark.
 */
@PageTitle("Employee onboarding – Holon Demo")
@Route(value = "onboarding", layout = DemoMainLayout.class)
public class OnboardingDemoView extends Div {

    private static final String PROCESS_KEY = "employeeOnboarding";

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofLocalizedTime(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault());

    private final WorkflowService workflow;
    private final BpmnDeployer deployer;
    private final OnboardingStore store;

    private final ComboBox<DemoUser> actingAs = new ComboBox<>("Acting as");
    private final Grid<OnboardingStore.Hire> hireGrid = new Grid<>();
    private final Grid<TaskInfo> taskGrid = new Grid<>();
    private final Grid<OnboardingStore.Message> outboxGrid = new Grid<>();
    private final BpmnViewer viewer = new BpmnViewer();
    private final Div viewerCaption = new Div();

    private boolean viewerReady;
    private String selectedHireId;

    public OnboardingDemoView(WorkflowService workflow, BpmnDeployer deployer, OnboardingStore store) {
        this.workflow = workflow;
        this.deployer = deployer;
        this.store = store;
        addClassName(CssClasses.CLASS_APP_VIEW);

        add(new H1("Employee onboarding workflow"),
            new Paragraph("When a new hire is registered, IT, HR and Facilities each get their own task "
                          + "and work at the same time. The process waits at the join until all three are "
                          + "done, then sends the welcome pack. Register a hire as Erin, then switch user "
                          + "and finish each department's task."),
            example1_run());

        refresh();
    }

    private DemoExample example1_run() {
        actingAs.setItems(DemoUser.ALL);
        actingAs.setValue(DemoUser.ALL.stream().filter(u -> u.id().equals("erin")).findFirst().orElseThrow());
        actingAs.setAllowCustomValue(false);
        actingAs.addValueChangeListener(e -> refresh());

        configureGrids();

        var layout = LayoutBuilder.create(LayoutBuilder.create(actingAs).horizontal().build(), newHirePanel(),
                                        section("My tasks", taskGrid), section("New hires", hireGrid),
                                        diagramPanel(), section("Messages sent by the workflow", outboxGrid))
                .vertical().spacing().build();
        layout.setWidthFull();

        return new DemoExample("1 – Parallel preparation, joined automatically", layout, """
                // Start: one process instance per hire, keyed by YOUR hire id.
                workflow.start("employeeOnboarding", hire.id(), user.id(),
                        Map.of("hireId", hire.id(), "submittedBy", user.id()));

                // The parallel gateway created three tasks at once. Each person sees only theirs,
                // because the diagram offers each task to a different group (IT, HR, FACILITIES):
                List<TaskInfo> mine = workflow.inbox(user.id(), user.groups());

                // Completing one task does not move the process on. The join gateway waits for
                // the other two; only then does "Send welcome pack" run.
                workflow.complete(task.taskId(), user.id(), user.groups(), Map.of(), null);

                // Several elements can be active at once, and the viewer shows all of them:
                ActivityState s = workflow.activityState("employeeOnboarding", hire.id()).orElseThrow();
                viewer.addMarkers(s.active(), BpmnMarker.ACTIVE);
                """);
    }

    private Layout newHirePanel() {
        var name = new TextField("New hire");
        name.setValue("Jordan Lee");
        var role = new TextField("Role");
        role.setValue("Backend developer");

        var register = new Button("Register hire", LucideIcon.USER_CHECK.create(), e -> {
            if (name.isEmpty() || role.isEmpty()) {
                error("Enter a name and a role.");
                return;
            }
            DemoUser user = actingAs.getValue();
            OnboardingStore.Hire hire = store.register(name.getValue(), role.getValue(), user.id());
            workflow.start(PROCESS_KEY, hire.id(), user.id(),
                    Map.of("hireId", hire.id(), "submittedBy", user.id()));
            selectedHireId = hire.id();
            success(hire.name() + " registered; three preparation tasks created");
            refresh();
        });
        register.addThemeVariants(ButtonVariant.PRIMARY);
        register.getStyle().set("margin-top", "var(--app-space-l)");

        var row = LayoutBuilder.create(name, role, register).horizontal().spacing()
                .alignItems(AlignItems.START).build();
        return section("Register a new hire", row);
    }

    private Layout diagramPanel() {
        viewer.setHeight("420px");
        viewerCaption.getStyle().set("color", "var(--app-secondary-text-color)");
        viewerCaption.setText("Select a hire to see where the onboarding is.");
        viewer.addDiagramReadyListener(e -> {
            viewerReady = true;
            applyDiagramState();
        });
        deployer.latestXml(PROCESS_KEY).ifPresentOrElse(viewer::setDiagram,
                () -> viewerCaption.setText("Process '" + PROCESS_KEY + "' is not deployed."));
        return section("Where is it?", viewerCaption, viewer);
    }

    private void configureGrids() {
        hireGrid.addThemeVariants(GridVariant.ROW_STRIPES);
        hireGrid.addColumn(OnboardingStore.Hire::id).setHeader("Id").setAutoWidth(true);
        hireGrid.addColumn(OnboardingStore.Hire::name).setHeader("Name").setAutoWidth(true);
        hireGrid.addColumn(OnboardingStore.Hire::role).setHeader("Role").setAutoWidth(true);
        hireGrid.addComponentColumn(h -> statusBadge(h.status())).setHeader("Status").setAutoWidth(true);
        hireGrid.setAllRowsVisible(true);
        // refresh() re-selects programmatically; only a user click changes what is watched.
        hireGrid.asSingleSelect().addValueChangeListener(e -> {
            if (e.isFromClient()) {
                selectedHireId = e.getValue() == null ? null : e.getValue().id();
                applyDiagramState();
            }
        });

        taskGrid.addThemeVariants(GridVariant.ROW_STRIPES);
        taskGrid.addColumn(t -> store.find(t.businessKey()).map(OnboardingStore.Hire::name).orElse(t.businessKey()))
                .setHeader("New hire").setAutoWidth(true);
        taskGrid.addColumn(TaskInfo::name).setHeader("Task").setAutoWidth(true);
        taskGrid.addColumn(t -> TIME.format(t.created())).setHeader("Waiting since").setAutoWidth(true);
        taskGrid.addComponentColumn(t -> {
            var done = new Button("Mark done", LucideIcon.CHECK.create(), e -> complete(t));
            done.addThemeVariants(ButtonVariant.SUCCESS, ButtonVariant.SMALL);
            return done;
        }).setHeader("Action").setAutoWidth(true);
        taskGrid.setAllRowsVisible(true);
        taskGrid.setEmptyStateText("Nothing waiting for this user.");

        outboxGrid.addThemeVariants(GridVariant.ROW_STRIPES);
        outboxGrid.addColumn(m -> TIME.format(m.at())).setHeader("Time").setAutoWidth(true);
        outboxGrid.addColumn(OnboardingStore.Message::to).setHeader("To").setAutoWidth(true);
        outboxGrid.addColumn(OnboardingStore.Message::text).setHeader("Message").setFlexGrow(1);
        outboxGrid.setAllRowsVisible(true);
        outboxGrid.setEmptyStateText("No messages yet.");
    }

    private void complete(TaskInfo task) {
        DemoUser user = actingAs.getValue();
        try {
            workflow.complete(task.taskId(), user.id(), user.groups(), Map.of(), null);
        } catch (SecurityException ex) {
            error(ex.getMessage());
            return;
        }
        selectedHireId = task.businessKey();
        success("\"" + task.name() + "\" done");
        refresh();
    }

    private void refresh() {
        DemoUser user = actingAs.getValue();
        if (user != null) {
            taskGrid.setItems(workflow.inbox(user.id(), user.groups()));
        }
        var hires = store.all();
        hireGrid.setItems(hires);
        hires.stream().filter(h -> h.id().equals(selectedHireId)).findFirst().ifPresent(hireGrid::select);
        outboxGrid.setItems(store.outbox());
        applyDiagramState();
    }

    private void applyDiagramState() {
        if (!viewerReady) {
            return;
        }
        viewer.clearMarkers();
        viewer.clearOverlays();
        if (selectedHireId == null) {
            viewerCaption.setText("Select a hire to see where the onboarding is.");
            return;
        }
        workflow.activityState(PROCESS_KEY, selectedHireId).ifPresentOrElse(
                (ActivityState state) -> {
                    viewer.addMarkers(state.completed(), BpmnMarker.COMPLETED);
                    viewer.addMarkers(state.active(), BpmnMarker.ACTIVE);
                    state.active().forEach(id -> viewer.addBadge(id, "waiting"));
                    viewerCaption.setText(selectedHireId + (state.finished()
                            ? " — ready for day one (green = done)"
                            : " — " + state.active().size() + " step(s) waiting (blue), green = done"));
                },
                () -> viewerCaption.setText(selectedHireId + " has no process instance."));
    }

    private static Layout section(String title, Component... content) {
        var section = LayoutBuilder.create(new H4(title)).vertical().build();
        section.add(content);
        section.setWidthFull();
        return section;
    }

    private static Span statusBadge(OnboardingStore.Status status) {
        var badge = new Span(status.name().replace('_', ' '));
        badge.getElement().getThemeList().add("badge");
        switch (status) {
            case READY -> badge.getElement().getThemeList().add("success");
            case IN_PREPARATION -> badge.getElement().getThemeList().add("contrast");
            default -> { }
        }
        return badge;
    }

    private static void success(String message) {
        Notification.show(message, 3_000, Notification.Position.BOTTOM_START)
                .addThemeVariants(NotificationVariant.SUCCESS);
    }

    private static void error(String message) {
        Notification.show(message, 5_000, Notification.Position.MIDDLE)
                .addThemeVariants(NotificationVariant.ERROR);
    }
}
