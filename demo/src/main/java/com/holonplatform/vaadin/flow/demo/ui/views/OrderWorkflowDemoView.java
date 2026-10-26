package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.demo.config.DemoCurrentUser;
import com.holonplatform.vaadin.flow.demo.data.entity.WorkflowOrder;
import com.holonplatform.vaadin.flow.demo.data.service.ApprovalNotificationService;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.ApprovalTask;
import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowTransition;
import com.holonplatform.workflow.core.persistence.WorkflowDefinitionRepository;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import com.holonplatform.workflow.core.timeline.TimelineEntry;
import com.holonplatform.workflow.core.timeline.TimelineService;
import com.iyensoft.vaadin.flow.components.TimelineStepper;
import com.iyensoft.vaadin.flow.components.TimelineStepper.AuditEntry;
import com.iyensoft.vaadin.flow.components.TimelineStepper.Severity;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.splitlayout.SplitLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static com.holonplatform.vaadin.flow.demo.config.WorkflowDemoConfig.DEMO_TENANT;

/**
 * Single workflow console: order list, approval inbox, approval-stage progress
 * and the document's activity trail, all on one page.
 *
 * <p>Nothing here encodes the state machine. The order list comes from the
 * {@link WorkflowRepository}, the inbox filter from
 * {@link DefaultWorkflowEngine#getApprovalTasks}, the buttons from
 * {@link DefaultWorkflowEngine#getAvailableActions}, the stage chain from the
 * published definition (see {@link WorkflowStageStepper}) and the trail from
 * {@link DefaultWorkflowEngine#getWorkflowHistory} by way of
 * {@link TimelineService}.
 *
 * <p>Use the user switcher to walk the flow: submit as {@code alice}, approve
 * as {@code manager}, then as {@code director}.
 */
@Route(value = "workflow-orders", layout = DemoMainLayout.class)
@PageTitle("Workflow")
public class OrderWorkflowDemoView extends VerticalLayout {

    private final DefaultWorkflowEngine<WorkflowOrder> engine;
    private final WorkflowRepository<WorkflowOrder> orderRepository;
    private final TimelineService timelineService;
    private final ApprovalNotificationService notifications;

    private final H2 title = new H2();
    private final Div banner = new Div();
    private final Tab allOrdersTab = new Tab("All orders");
    private final Tab myApprovalsTab = new Tab("Needs my approval");
    private final Tabs scopeTabs = new Tabs(allOrdersTab, myApprovalsTab);
    private final Grid<WorkflowOrder> grid = new Grid<>(WorkflowOrder.class, false);

    private final WorkflowStageStepper stageStepper;
    private final HorizontalLayout actionBar = new HorizontalLayout();
    private final TimelineStepper timeline = new TimelineStepper();
    private final Span detailPlaceholder = new Span("Select an order to see its approval chain and activity.");
    private final VerticalLayout detail = new VerticalLayout();

    public OrderWorkflowDemoView(DefaultWorkflowEngine<WorkflowOrder> engine,
                                 WorkflowRepository<WorkflowOrder> orderRepository,
                                 WorkflowDefinitionRepository definitions,
                                 TimelineService timelineService,
                                 ApprovalNotificationService notifications) {
        this.engine = engine;
        this.orderRepository = orderRepository;
        this.timelineService = timelineService;
        this.notifications = notifications;
        this.stageStepper = new WorkflowStageStepper(definitions);

        addClassName("app-view");

        Paragraph description = new Paragraph(
                "A sales order that needs a manager sign-off above 10 000 and a director sign-off "
                        + "afterwards. Pick an order to see where it stands, what the acting user may "
                        + "do with it right now, and everything that has happened to it.");

        WorkflowUserSwitcher switcher = new WorkflowUserSwitcher();
        switcher.addUserChangedListener(e -> refresh());

        banner.getStyle()
                .set("background", "var(--lumo-warning-color)")
                .set("color", "var(--lumo-base-color)")
                .set("padding", "8px 12px")
                .set("border-radius", "var(--lumo-border-radius-m)");

        scopeTabs.addSelectedChangeListener(e -> refreshGrid());

        grid.addColumn(WorkflowOrder::getDocumentNumber).setHeader("Order #").setAutoWidth(true);
        grid.addColumn(WorkflowOrder::getCustomerName).setHeader("Customer").setAutoWidth(true);
        grid.addColumn(WorkflowOrder::getAmount).setHeader("Amount").setAutoWidth(true);
        grid.addComponentColumn(this::stateBadge).setHeader("State").setAutoWidth(true);
        grid.addColumn(WorkflowOrder::getCurrentStage).setHeader("Stage").setAutoWidth(true);
        grid.setSelectionMode(Grid.SelectionMode.SINGLE);
        grid.addSelectionListener(e -> showDetail(e.getFirstSelectedItem().orElse(null)));
        grid.setSizeFull();

        actionBar.setSpacing(true);
        actionBar.setAlignItems(FlexComponent.Alignment.CENTER);
        timeline.setWidthFull();
        timeline.setHasMore(false);

        detail.setPadding(false);
        detail.setSpacing(false);
        detail.getStyle().set("padding", "0 0 0 var(--lumo-space-m)");

        SplitLayout split = new SplitLayout(grid, detail);
        split.setSplitterPosition(55);
        split.setSizeFull();

        add(title, description, switcher, banner, scopeTabs, split);
        setSizeFull();
        refresh();
    }

    // ---------------------------------------------------------------- master

    private void refresh() {
        title.setText("Workflow — " + DemoCurrentUser.username());
        refreshBanner();
        refreshGrid();
    }

    private void refreshGrid() {
        grid.setItems(scopeTabs.getSelectedTab() == myApprovalsTab ? myApprovals() : allOrders());
        grid.deselectAll();
        showDetail(null);
    }

    private List<WorkflowOrder> allOrders() {
        return orderRepository.findByTenantId(DEMO_TENANT);
    }

    /** The acting user's inbox: the orders behind their pending approval tasks. */
    private List<WorkflowOrder> myApprovals() {
        Set<String> documentIds = new LinkedHashSet<>();
        for (ApprovalTask task : engine.getApprovalTasks(DEMO_TENANT, DemoCurrentUser.username())) {
            documentIds.add(task.getDocumentId());
        }
        List<WorkflowOrder> orders = new ArrayList<>(documentIds.size());
        for (String documentId : documentIds) {
            orderRepository.findById(DEMO_TENANT, documentId).ifPresent(orders::add);
        }
        return orders;
    }

    private void refreshBanner() {
        List<ApprovalNotificationService.Notification> recent =
                notifications.forUser(DEMO_TENANT, DemoCurrentUser.username());
        banner.removeAll();
        banner.setVisible(!recent.isEmpty());
        if (!recent.isEmpty()) {
            banner.add(new Span(recent.size() + " notification(s) since you last looked"));
        }
    }

    private Span stateBadge(WorkflowOrder order) {
        Span badge = new Span(order.getState().name());
        badge.getElement().getThemeList().add("badge");
        switch (order.getState()) {
            case COMPLETED -> badge.getElement().getThemeList().add("success");
            case REJECTED, RECALLED -> badge.getElement().getThemeList().add("error");
            case PENDING_APPROVAL -> badge.getElement().getThemeList().add("contrast");
            default -> { /* default badge styling */ }
        }
        return badge;
    }

    // ---------------------------------------------------------------- detail

    private void showDetail(WorkflowOrder order) {
        detail.removeAll();
        if (order == null) {
            detailPlaceholder.getStyle().set("color", "var(--lumo-secondary-text-color)");
            detail.add(detailPlaceholder);
            return;
        }
        stageStepper.show(order);
        refreshActionBar(order);
        refreshTimeline(order);
        detail.add(new H3(order.getDocumentNumber() + " · " + order.getCustomerName()),
                stageStepper, actionBar, new H3("Activity"), timeline);
    }

    private void refreshActionBar(WorkflowOrder order) {
        actionBar.removeAll();
        List<WorkflowAction> available = engine.getAvailableActions(
                DEMO_TENANT, order.getId(), DemoCurrentUser.username());
        for (WorkflowAction action : available) {
            Button button = new Button(action.displayName(), e -> perform(order, action));
            switch (action) {
                case APPROVE -> button.addThemeVariants(ButtonVariant.LUMO_SUCCESS);
                case REJECT -> button.addThemeVariants(ButtonVariant.LUMO_ERROR);
                case RECALL, RETURN_TO_DRAFT -> button.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
                default -> { /* default */ }
            }
            actionBar.add(button);
        }
        if (available.isEmpty()) {
            Span none = new Span("No actions available to " + DemoCurrentUser.username()
                    + " in state " + order.getState());
            none.getStyle().set("color", "var(--lumo-secondary-text-color)");
            actionBar.add(none);
        }
    }

    /**
     * One call for every action: the engine dispatches on the action itself, so
     * the view never mirrors the state machine.
     */
    private void perform(WorkflowOrder order, WorkflowAction action) {
        try {
            engine.perform(DEMO_TENANT, order.getId(), DemoCurrentUser.username(),
                    action, action.displayName() + " from UI");
            Notification.show(action.displayName() + " applied to " + order.getDocumentNumber());
        } catch (RuntimeException ex) {
            Notification.show("Could not " + action.displayName().toLowerCase() + ": " + ex.getMessage(),
                    5000, Notification.Position.MIDDLE);
        }
        refresh();
    }

    // -------------------------------------------------------------- timeline

    private void refreshTimeline(WorkflowOrder order) {
        List<WorkflowTransition> history = engine.getWorkflowHistory(DEMO_TENANT, order.getId());
        List<TimelineEntry> entries = timelineService.describe(history);
        timeline.setItems(auditEntries(entries));
        timeline.setVisible(!entries.isEmpty());
    }

    /** Newest first, mirroring how the workflow reads in conversation. */
    private List<AuditEntry> auditEntries(List<TimelineEntry> entries) {
        List<AuditEntry> audit = new ArrayList<>(entries.size());
        for (int i = entries.size() - 1; i >= 0; i--) {
            audit.add(auditEntry(entries.get(i)));
        }
        return audit;
    }

    private AuditEntry auditEntry(TimelineEntry entry) {
        AuditEntry audit = new AuditEntry(
                entry.getTransitionId(),
                relativeTime(entry.getOccurredAt()),
                entry.getActor() == null ? "System" : entry.getActor(),
                entry.getVerb())
                .severity(severityFor(entry.getCategory()))
                .category(categoryLabel(entry.getCategory()));
        String detailText = detailOf(entry);
        if (!detailText.isBlank()) {
            audit.detail(detailText);
        }
        return audit;
    }

    /** The comment, with the stage move appended when the entry carries one. */
    private String detailOf(TimelineEntry entry) {
        StringBuilder text = new StringBuilder();
        if (entry.getDetail() != null && !entry.getDetail().isBlank()) {
            text.append(entry.getDetail());
        }
        if (entry.getFromStage() != null || entry.getToStage() != null) {
            if (text.length() > 0) {
                text.append(" · ");
            }
            text.append(entry.getFromStage() == null ? "" : entry.getFromStage())
                    .append(" → ")
                    .append(entry.getToStage() == null ? "(end)" : entry.getToStage());
        }
        return text.toString();
    }

    private Severity severityFor(WorkflowTransition.Category category) {
        return switch (category) {
            case APPROVAL, COMPLETION -> Severity.SUCCESS;
            case ESCALATION -> Severity.WARNING;
            case TASK_CANCELLED -> Severity.ERROR;
            default -> Severity.INFO;
        };
    }

    private String categoryLabel(WorkflowTransition.Category category) {
        String name = category.name().replace('_', ' ').toLowerCase();
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private String relativeTime(LocalDateTime when) {
        if (when == null) {
            return "";
        }
        Duration ago = Duration.between(when, LocalDateTime.now());
        long minutes = ago.toMinutes();
        if (minutes < 1) {
            return "just now";
        }
        if (minutes < 60) {
            return minutes + " min ago";
        }
        long hours = ago.toHours();
        if (hours < 24) {
            return hours + " h ago";
        }
        long days = ago.toDays();
        if (days < 30) {
            return days + " d ago";
        }
        return when.toLocalDate().toString();
    }
}
