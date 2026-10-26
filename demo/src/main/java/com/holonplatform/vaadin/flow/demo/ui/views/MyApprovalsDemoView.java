package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.demo.config.DemoCurrentUser;
import com.holonplatform.vaadin.flow.demo.data.entity.WorkflowOrder;
import com.holonplatform.vaadin.flow.demo.data.service.ApprovalNotificationService;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.ApprovalTask;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.util.List;

import static com.holonplatform.vaadin.flow.demo.config.WorkflowDemoConfig.DEMO_TENANT;

/**
 * The acting user's approval inbox.
 *
 * <p>Tasks come from {@link DefaultWorkflowEngine#getApprovalTasks}, which
 * resolves both tasks assigned to the user directly and tasks assigned to a
 * role the user holds. The banner is fed by
 * {@link ApprovalNotificationService}, a {@code WorkflowEventListener} bean the
 * starter attaches to the engine automatically.
 */
@Route(value = "workflow-approvals", layout = DemoMainLayout.class)
@PageTitle("My approvals")
public class MyApprovalsDemoView extends VerticalLayout {

    private final DefaultWorkflowEngine<WorkflowOrder> engine;
    private final WorkflowRepository<WorkflowOrder> orderRepository;
    private final ApprovalNotificationService notifications;
    private final Div banner = new Div();
    private final Grid<ApprovalTask> grid = new Grid<>(ApprovalTask.class, false);
    private final H2 title = new H2();

    public MyApprovalsDemoView(DefaultWorkflowEngine<WorkflowOrder> engine,
                               WorkflowRepository<WorkflowOrder> orderRepository,
                               ApprovalNotificationService notifications) {
        this.engine = engine;
        this.orderRepository = orderRepository;
        this.notifications = notifications;

        addClassName("app-view");

        Paragraph description = new Paragraph(
                "Pending approval tasks for the acting user. Submit an order on the Order workflow "
                        + "page first, then switch to manager to see a task appear here.");

        WorkflowUserSwitcher switcher = new WorkflowUserSwitcher();
        switcher.addUserChangedListener(e -> refresh());

        banner.getStyle()
                .set("background", "var(--lumo-warning-color)")
                .set("color", "var(--lumo-base-color)")
                .set("padding", "8px 12px")
                .set("border-radius", "var(--lumo-border-radius-m)")
                .set("margin-bottom", "12px");

        grid.addColumn(task -> orderNumberFor(task.getDocumentId())).setHeader("Order #").setAutoWidth(true);
        grid.addColumn(ApprovalTask::getAssignedRole).setHeader("Assigned role").setAutoWidth(true);
        grid.addColumn(ApprovalTask::getAssignedDepartment).setHeader("Assigned dept").setAutoWidth(true);
        grid.addComponentColumn(this::actionButtons).setHeader("Actions").setAutoWidth(true);

        add(title, description, switcher, banner, grid);
        setSizeFull();
        refresh();
    }

    private String orderNumberFor(String documentId) {
        return orderRepository.findById(DEMO_TENANT, documentId)
                .map(WorkflowOrder::getDocumentNumber)
                .orElse(documentId);
    }

    private HorizontalLayout actionButtons(ApprovalTask task) {
        Button approve = new Button("Approve", e -> decide(task, true));
        approve.addThemeVariants(ButtonVariant.LUMO_SUCCESS);
        Button reject = new Button("Reject", e -> decide(task, false));
        reject.addThemeVariants(ButtonVariant.LUMO_ERROR);
        return new HorizontalLayout(approve, reject);
    }

    private void decide(ApprovalTask task, boolean approve) {
        String me = DemoCurrentUser.username();
        try {
            if (approve) {
                engine.approveDocument(DEMO_TENANT, task.getDocumentId(), me, "Approved from My approvals");
            } else {
                engine.rejectDocument(DEMO_TENANT, task.getDocumentId(), me, "Rejected from My approvals");
            }
            Notification.show((approve ? "Approved " : "Rejected ") + orderNumberFor(task.getDocumentId()));
        } catch (RuntimeException ex) {
            Notification.show("Could not decide: " + ex.getMessage(), 5000, Notification.Position.MIDDLE);
        }
        refresh();
    }

    private void refresh() {
        String me = DemoCurrentUser.username();
        title.setText("Approvals — " + me);
        grid.setItems(engine.getApprovalTasks(DEMO_TENANT, me));

        List<ApprovalNotificationService.Notification> recent = notifications.forUser(DEMO_TENANT, me);
        banner.setVisible(!recent.isEmpty());
        banner.removeAll();
        if (!recent.isEmpty()) {
            banner.add(new Span(recent.size() + " notification(s) since you last looked"));
        }
    }
}
