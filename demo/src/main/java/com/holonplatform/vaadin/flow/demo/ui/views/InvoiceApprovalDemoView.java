package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.demo.ui.DemoExample;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.holonplatform.vaadin.flow.demo.workflow.DemoUser;
import com.holonplatform.vaadin.flow.demo.workflow.Invoice;
import com.holonplatform.vaadin.flow.demo.workflow.InvoiceStore;
import com.iyensoft.vaadin.flow.bpmn.BpmnDesigner;
import com.iyensoft.vaadin.flow.bpmn.BpmnMarker;
import com.iyensoft.vaadin.flow.bpmn.BpmnValidationIssue;
import com.iyensoft.vaadin.flow.bpmn.BpmnViewer;
import com.iyensoft.vaadin.flow.bpmn.flowable.ActivityState;
import com.iyensoft.vaadin.flow.bpmn.flowable.BpmnDeployer;
import com.iyensoft.vaadin.flow.bpmn.flowable.BpmnDeploymentException;
import com.iyensoft.vaadin.flow.bpmn.flowable.DeployedProcess;
import com.iyensoft.vaadin.flow.bpmn.flowable.TaskInfo;
import com.iyensoft.vaadin.flow.bpmn.flowable.WorkflowService;
import com.vaadin.flow.component.UI;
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
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Map;

/**
 * An invoice approval workflow, end to end, on the Flowable engine.
 *
 * <p>Example 1 runs the process: submit an invoice, then switch user (Alice, Bob, Carol) to
 * approve it from their task inbox, and watch the diagram show where it is. Example 2 loads the
 * deployed diagram into the designer so it can be edited and redeployed as a new version.
 *
 * <p>The diagram lives in {@code src/main/resources/processes/invoice-approval.bpmn20.xml}. The
 * only Java behind it is {@code InvoiceActions} (the automatic steps) and this view (the screens).
 *
 * <p>Every toolbar sits above the canvas; the bottom-right corner is kept clear for the bpmn.io
 * watermark.
 */
@PageTitle("Invoice approval – Holon Demo")
@Route(value = "invoice-approval", layout = DemoMainLayout.class)
public class InvoiceApprovalDemoView extends Div {

    private static final String PROCESS_KEY = "invoiceApproval";
    private static final String CANVAS_HEIGHT = "460px";

    // Which process variable each approval task writes its yes/no decision to.
    private static final Map<String, String> DECISION_VARIABLE = Map.of(
            "Activity_ManagerApproval", "managerApproved",
            "Activity_FinanceApproval", "financeApproved");

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofLocalizedTime(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault());

    private final WorkflowService workflow;
    private final BpmnDeployer deployer;
    private final InvoiceStore store;

    private final ComboBox<DemoUser> actingAs = new ComboBox<>("Acting as");
    private final Grid<Invoice> invoiceGrid = new Grid<>();
    private final Grid<TaskInfo> taskGrid = new Grid<>();
    private final Grid<InvoiceStore.OutboxMessage> outboxGrid = new Grid<>();
    private final TextField comment = new TextField("Comment (optional)");
    private final BpmnViewer viewer = new BpmnViewer();
    private final Div viewerCaption = new Div();

    private boolean viewerReady;
    private String selectedInvoiceId;

    public InvoiceApprovalDemoView(WorkflowService workflow, BpmnDeployer deployer, InvoiceStore store) {
        this.workflow = workflow;
        this.deployer = deployer;
        this.store = store;
        addClassName("app-view");

        add(new H1("Invoice approval workflow"),
            new Paragraph("A BPMN diagram drives this process on an embedded Flowable engine. The diagram "
                          + "says who approves and when; the Java behind it is a few lines. Submit an "
                          + "invoice as Alice, then switch to Bob (manager) and, for amounts over 10,000, "
                          + "Carol (finance director) to approve it."),
            example1_run(),
            example2_edit());

        refresh();
    }

    // ── Example 1: run the process ───────────────────────────────────────────

    private DemoExample example1_run() {
        actingAs.setItems(DemoUser.ALL);
        actingAs.setValue(DemoUser.ALL.getFirst());
        actingAs.setAllowCustomValue(false);
        actingAs.addValueChangeListener(e -> refresh());

        var userRow = new HorizontalLayout(actingAs);
        userRow.setAlignItems(FlexComponent.Alignment.END);

        var layout = new VerticalLayout(userRow, newInvoicePanel(), inboxPanel(), invoicePanel(),
                                        diagramPanel(), outboxPanel());
        layout.setPadding(false);
        layout.setWidthFull();

        configureGrids();

        return new DemoExample("1 – Run an invoice through approval", layout, """
                // 1. Start the process. The business key is YOUR invoice id: the engine stores the
                //    key and a few variables, not the invoice.
                workflow.start("invoiceApproval", invoice.id(), user.id(),
                        Map.of("invoiceId", invoice.id(),
                               "amount", invoice.amount().doubleValue(),
                               "submittedBy", user.id()));

                // 2. The engine stops at the "Manager approval" user task, offered to group MANAGER.
                //    Show each person their own inbox:
                List<TaskInfo> tasks = workflow.inbox(user.id(), user.groups());

                // 3. Record the decision. It becomes a process variable that the gateway reads
                //    (${!managerApproved}), so the diagram, not Java, decides what happens next.
                workflow.complete(task.taskId(), user.id(), user.groups(),
                        Map.of("managerApproved", true), comment);

                // 4. Light up the diagram from the engine's history.
                ActivityState s = workflow.activityState("invoiceApproval", invoice.id()).orElseThrow();
                viewer.addMarkers(s.completed(), BpmnMarker.COMPLETED);
                viewer.addMarkers(s.active(),    BpmnMarker.ACTIVE);
                """);
    }

    private VerticalLayout newInvoicePanel() {
        var customer = new TextField("Customer");
        customer.setValue("Acme Corp");
        var amount = new NumberField("Amount");
        amount.setValue(4_500d);
        amount.setHelperText("Over 10,000 also needs the finance director");

        var submit = new Button("Submit for approval", VaadinIcon.PAPERPLANE.create(), e -> {
            DemoUser user = actingAs.getValue();
            if (customer.isEmpty() || amount.isEmpty() || amount.getValue() <= 0) {
                error("Enter a customer and an amount above zero.");
                return;
            }
            Invoice invoice = store.create(customer.getValue(), BigDecimal.valueOf(amount.getValue()), user.id());
            workflow.start("invoiceApproval", invoice.id(), user.id(), Map.of(
                    "invoiceId", invoice.id(),
                    "amount", invoice.amount().doubleValue(),
                    "submittedBy", user.id()));
            selectedInvoiceId = invoice.id();
            success(invoice.id() + " submitted for approval");
            refresh();
        });
        submit.addThemeVariants(ButtonVariant.PRIMARY);

        var row = new HorizontalLayout(customer, amount, submit);
        row.setAlignItems(FlexComponent.Alignment.START);
        row.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.START);
        submit.getStyle().set("margin-top", "var(--app-space-l)");
        return section("New invoice", row);
    }

    private VerticalLayout inboxPanel() {
        comment.setWidth("320px");
        return section("My tasks", comment, taskGrid);
    }

    private VerticalLayout invoicePanel() {
        return section("Invoices", invoiceGrid);
    }

    private VerticalLayout diagramPanel() {
        viewer.setHeight(CANVAS_HEIGHT);
        viewerCaption.getStyle().set("color", "var(--app-secondary-text-color)");
        viewerCaption.setText("Select an invoice to see where it is in the process.");

        // Decorate only once the import has finished. Remember readiness so a selection made
        // before then is applied as soon as the diagram arrives.
        viewer.addDiagramReadyListener(e -> {
            viewerReady = true;
            applyDiagramState();
        });
        deployer.latestXml(PROCESS_KEY).ifPresentOrElse(viewer::setDiagram,
                () -> viewerCaption.setText("Process '" + PROCESS_KEY + "' is not deployed."));

        return section("Where is it?", viewerCaption, viewer);
    }

    private VerticalLayout outboxPanel() {
        return section("Notifications sent by the workflow", outboxGrid);
    }

    private void configureGrids() {
        // Invoices
        invoiceGrid.addThemeVariants(GridVariant.ROW_STRIPES);
        invoiceGrid.addColumn(Invoice::id).setHeader("Invoice").setAutoWidth(true);
        invoiceGrid.addColumn(Invoice::customer).setHeader("Customer").setAutoWidth(true);
        invoiceGrid.addColumn(i -> String.format("%,.2f", i.amount())).setHeader("Amount").setAutoWidth(true);
        invoiceGrid.addComponentColumn(i -> statusBadge(i.status())).setHeader("Status").setAutoWidth(true);
        invoiceGrid.setAllRowsVisible(true);
        // Only react to the user's clicks. setItems() in refresh() clears the selection
        // programmatically, and that must not forget which invoice is being watched.
        invoiceGrid.asSingleSelect().addValueChangeListener(e -> {
            if (e.isFromClient()) {
                selectedInvoiceId = e.getValue() == null ? null : e.getValue().id();
                applyDiagramState();
            }
        });

        // Task inbox
        taskGrid.addThemeVariants(GridVariant.ROW_STRIPES);
        taskGrid.addColumn(TaskInfo::businessKey).setHeader("Invoice").setAutoWidth(true);
        taskGrid.addColumn(TaskInfo::name).setHeader("Task").setAutoWidth(true);
        taskGrid.addColumn(t -> t.variables().get("amount") instanceof Number n
                                ? String.format("%,.2f", n.doubleValue()) : "")
                .setHeader("Amount").setAutoWidth(true);
        taskGrid.addColumn(t -> TIME.format(t.created())).setHeader("Waiting since").setAutoWidth(true);
        taskGrid.addComponentColumn(this::decisionButtons).setHeader("Decision").setAutoWidth(true);
        taskGrid.setAllRowsVisible(true);
        taskGrid.setEmptyStateText("Nothing waiting for this user.");

        // Outbox
        outboxGrid.addThemeVariants(GridVariant.ROW_STRIPES);
        outboxGrid.addColumn(m -> TIME.format(m.at())).setHeader("Time").setAutoWidth(true);
        outboxGrid.addColumn(InvoiceStore.OutboxMessage::to).setHeader("To").setAutoWidth(true);
        outboxGrid.addColumn(InvoiceStore.OutboxMessage::text).setHeader("Message").setFlexGrow(1);
        outboxGrid.setAllRowsVisible(true);
        outboxGrid.setEmptyStateText("No notifications yet.");
    }

    private HorizontalLayout decisionButtons(TaskInfo task) {
        var approve = new Button("Approve", VaadinIcon.CHECK.create(), e -> decide(task, true));
        approve.addThemeVariants(ButtonVariant.SUCCESS, ButtonVariant.SMALL);
        var reject = new Button("Reject", VaadinIcon.CLOSE_SMALL.create(), e -> decide(task, false));
        reject.addThemeVariants(ButtonVariant.ERROR, ButtonVariant.SMALL);
        return new HorizontalLayout(approve, reject);
    }

    private void decide(TaskInfo task, boolean approved) {
        DemoUser user = actingAs.getValue();
        String variable = DECISION_VARIABLE.get(task.activityId());
        if (variable == null) {
            error("No decision variable is configured for task " + task.activityId());
            return;
        }
        try {
            workflow.complete(task.taskId(), user.id(), user.groups(),
                    Map.of(variable, approved), comment.getValue());
        } catch (SecurityException ex) {
            error(ex.getMessage());
            return;
        }
        comment.clear();
        selectedInvoiceId = task.businessKey();
        success(task.businessKey() + (approved ? " approved" : " rejected") + " by " + user.displayName());
        refresh();
    }

    // ── Refresh ──────────────────────────────────────────────────────────────

    private void refresh() {
        DemoUser user = actingAs.getValue();
        if (user != null) {
            taskGrid.setItems(workflow.inbox(user.id(), user.groups()));
        }
        var invoices = store.all();
        invoiceGrid.setItems(invoices);
        // Invoices are immutable records, so a status change makes a new item and drops the
        // selection; put it back so the row stays highlighted.
        invoices.stream().filter(i -> i.id().equals(selectedInvoiceId)).findFirst()
                .ifPresent(invoiceGrid::select);
        outboxGrid.setItems(store.outbox());
        applyDiagramState();
    }

    // Decorates the viewer with the selected invoice's position, from the engine's history.
    private void applyDiagramState() {
        if (!viewerReady) {
            return;
        }
        viewer.clearMarkers();
        viewer.clearOverlays();
        if (selectedInvoiceId == null) {
            viewerCaption.setText("Select an invoice to see where it is in the process.");
            return;
        }
        workflow.activityState(PROCESS_KEY, selectedInvoiceId).ifPresentOrElse(
                (ActivityState state) -> {
                    viewer.addMarkers(state.completed(), BpmnMarker.COMPLETED);
                    viewer.addMarkers(state.active(), BpmnMarker.ACTIVE);
                    state.active().forEach(id -> viewer.addBadge(id, "waiting"));
                    viewerCaption.setText(selectedInvoiceId + (state.finished()
                            ? " — finished (green = path taken)"
                            : " — in progress (blue = waiting here, green = done)"));
                },
                () -> viewerCaption.setText(selectedInvoiceId + " has no process instance."));
    }

    // ── Example 2: edit and redeploy ─────────────────────────────────────────

    private DemoExample example2_edit() {
        var designer = new BpmnDesigner(deployer.latestXml(PROCESS_KEY).orElse(null));
        designer.setHeight(CANVAS_HEIGHT);

        var issues = new VerticalLayout();
        issues.setPadding(false);
        issues.setSpacing(false);

        var deploy = new Button("Validate & deploy", VaadinIcon.UPLOAD.create(), e -> {
            UI ui = UI.getCurrent();
            // The XML round-trips through the browser, so it arrives off the UI thread.
            designer.getDiagramXml().thenAccept(xml -> ui.access(() -> deployFrom(xml, issues)));
        });
        deploy.addThemeVariants(ButtonVariant.PRIMARY);

        var hint = new Div();
        hint.setText("Change the 10,000 threshold on the gateway flow, deploy, then submit a new invoice. "
                     + "Running invoices finish on the version they started with.");
        hint.getStyle().set("color", "var(--app-secondary-text-color)");

        var toolbar = new HorizontalLayout(deploy, hint);
        toolbar.setAlignItems(FlexComponent.Alignment.CENTER);
        toolbar.setWidthFull();

        var layout = new VerticalLayout(toolbar, designer, issues);
        layout.setPadding(false);
        layout.setSpacing(false);
        layout.setWidthFull();

        return new DemoExample("2 – Edit the process and redeploy it", layout, """
                // Load the deployed diagram into the designer ...
                var designer = new BpmnDesigner(deployer.latestXml("invoiceApproval").orElseThrow());

                // ... and deploy whatever the user drew. BpmnDeployer runs BpmnValidator first, so
                // a diagram with a user task nobody can claim never reaches the engine.
                designer.getDiagramXml().thenAccept(xml -> ui.access(() -> {
                    try {
                        DeployedProcess p = deployer.deploy(xml, "Invoice approval");
                        Notification.show("Deployed " + p.key() + " v" + p.version());
                    } catch (BpmnDeploymentException ex) {
                        ex.getIssues().forEach(i -> show(i.describe()));
                    }
                }));

                // Redeploying an unchanged diagram is a no-op: no new version is created.
                """);
    }

    private void deployFrom(String xml, VerticalLayout issuesPanel) {
        issuesPanel.removeAll();
        try {
            DeployedProcess deployed = deployer.deploy(xml, "Invoice approval");
            success("Deployed " + deployed.key() + " version " + deployed.version());
            for (BpmnValidationIssue warning : deployed.warnings()) {
                issuesPanel.add(issueRow(warning));
            }
        } catch (BpmnDeploymentException ex) {
            error(ex.getMessage());
            ex.getIssues().forEach(i -> issuesPanel.add(issueRow(i)));
        }
    }

    private static Div issueRow(BpmnValidationIssue issue) {
        var row = new Div();
        row.setText((issue.isError() ? "✖  " : "▲  ") + issue.message() + "   [" + issue.rule() + "]");
        row.getStyle()
                .set("color", issue.isError() ? "var(--app-error-text-color)" : "var(--app-secondary-text-color)")
                .set("padding", "2px var(--app-space-s)")
                .set("font-size", "var(--app-font-size-s)");
        return row;
    }

    // ── Helpers ─────────────────────────────────────────────────��────────────

    private static VerticalLayout section(String title, com.vaadin.flow.component.Component... content) {
        var section = new VerticalLayout(new H4(title));
        section.add(content);
        section.setPadding(false);
        section.setSpacing(false);
        section.setWidthFull();
        return section;
    }

    private static Span statusBadge(Invoice.Status status) {
        var badge = new Span(status.name().replace('_', ' '));
        badge.getElement().getThemeList().add("badge");
        switch (status) {
            case APPROVED -> badge.getElement().getThemeList().add("success");
            case REJECTED -> badge.getElement().getThemeList().add("error");
            case PENDING_APPROVAL -> badge.getElement().getThemeList().add("contrast");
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
