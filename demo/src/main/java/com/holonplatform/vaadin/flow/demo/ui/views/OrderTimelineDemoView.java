package com.holonplatform.vaadin.flow.demo.ui.views;

import com.holonplatform.vaadin.flow.demo.data.entity.WorkflowOrder;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import com.holonplatform.vaadin.flow.demo.ui.DemoMainLayout;
import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.WorkflowTransition;
import com.holonplatform.workflow.core.timeline.TimelineEntry;
import com.holonplatform.workflow.core.timeline.TimelineService;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static com.holonplatform.vaadin.flow.demo.config.WorkflowDemoConfig.DEMO_TENANT;

/**
 * Per-document activity timeline. Rendered as a vertical feed: each row has a
 * coloured dot, the actor, the verb, the optional comment, and a relative
 * timestamp.
 *
 * <p>The raw transitions come from
 * {@link DefaultWorkflowEngine#getWorkflowHistory}; {@link TimelineService}
 * turns them into display-ready {@link TimelineEntry} records, so the view
 * contains no workflow vocabulary of its own.
 */
@Route(value = "workflow-timeline", layout = DemoMainLayout.class)
@PageTitle("Workflow activity")
public class OrderTimelineDemoView extends VerticalLayout {

    private final DefaultWorkflowEngine<WorkflowOrder> engine;
    private final TimelineService timelineService;
    private final Grid<WorkflowOrder> orderPicker = new Grid<>(WorkflowOrder.class, false);
    private final VerticalLayout timelineList = new VerticalLayout();

    public OrderTimelineDemoView(DefaultWorkflowEngine<WorkflowOrder> engine,
                                 WorkflowRepository<WorkflowOrder> orderRepository,
                                 TimelineService timelineService) {
        this.engine = engine;
        this.timelineService = timelineService;

        addClassName("app-view");

        Paragraph description = new Paragraph(
                "Pick an order to see its full audit trail: submissions, approvals, stage advances, "
                        + "escalations and task assignments, newest first.");

        orderPicker.addColumn(WorkflowOrder::getDocumentNumber).setHeader("Order #").setAutoWidth(true);
        orderPicker.addColumn(WorkflowOrder::getCustomerName).setHeader("Customer").setAutoWidth(true);
        orderPicker.addColumn(o -> o.getState().name()).setHeader("State").setAutoWidth(true);
        orderPicker.setSelectionMode(Grid.SelectionMode.SINGLE);
        orderPicker.addSelectionListener(e -> e.getFirstSelectedItem().ifPresent(this::renderTimeline));
        orderPicker.setItems(orderRepository.findByTenantId(DEMO_TENANT));
        orderPicker.setSizeFull();

        timelineList.setPadding(false);
        timelineList.setSpacing(true);
        timelineList.setWidthFull();

        add(new H2("Activity"), description, orderPicker, timelineList);
        setSizeFull();
    }

    private void renderTimeline(WorkflowOrder order) {
        timelineList.removeAll();
        List<WorkflowTransition> history = engine.getWorkflowHistory(DEMO_TENANT, order.getId());
        List<TimelineEntry> entries = timelineService.describe(history);
        if (entries.isEmpty()) {
            timelineList.add(new Span("No activity yet for " + order.getDocumentNumber()));
            return;
        }
        Span header = new Span("Activity for " + order.getDocumentNumber());
        header.getElement().getStyle().set("font-weight", "bold");
        timelineList.add(header);

        // Walk in reverse order so newest is on top.
        for (int i = entries.size() - 1; i >= 0; i--) {
            timelineList.add(renderRow(entries.get(i)));
        }
    }

    private VerticalLayout renderRow(TimelineEntry entry) {
        VerticalLayout row = new VerticalLayout();
        row.setPadding(false);
        row.setMargin(false);
        row.setSpacing(false);
        row.getElement().getStyle()
                .set("border-left", "2px solid var(--lumo-contrast-30pct)")
                .set("padding-left", "var(--lumo-space-m)")
                .set("margin-bottom", "var(--lumo-space-s)");

        HorizontalLayout top = new HorizontalLayout();
        top.setSpacing(true);
        top.setAlignItems(FlexComponent.Alignment.CENTER);

        Span dot = new Span();
        dot.getElement().getStyle()
                .set("display", "inline-block")
                .set("width", "10px")
                .set("height", "10px")
                .set("border-radius", "50%")
                .set("background", dotColorFor(entry.getCategory()));
        top.add(dot);

        Span verb = new Span(entry.getVerb());
        verb.getElement().getStyle().set("font-weight", "600");
        top.add(verb);

        if (entry.getActor() != null) {
            Span actor = new Span("by " + entry.getActor());
            actor.getElement().getStyle().set("color", "var(--lumo-secondary-text-color)");
            top.add(actor);
        }
        Span time = new Span(relativeTime(entry.getOccurredAt()));
        time.getElement().getStyle()
                .set("color", "var(--lumo-tertiary-text-color)")
                .set("margin-left", "auto");
        top.add(time);

        row.add(top);

        if (entry.getDetail() != null && !entry.getDetail().isBlank()) {
            Span detail = new Span(entry.getDetail());
            detail.getElement().getStyle()
                    .set("color", "var(--lumo-secondary-text-color)")
                    .set("font-size", "var(--lumo-font-size-s)");
            row.add(detail);
        }
        if (entry.getFromStage() != null || entry.getToStage() != null) {
            String stageNote = (entry.getFromStage() == null ? "" : entry.getFromStage())
                    + " → " + (entry.getToStage() == null ? "(end)" : entry.getToStage());
            Span stage = new Span("Stage: " + stageNote);
            stage.getElement().getStyle()
                    .set("color", "var(--lumo-tertiary-text-color)")
                    .set("font-size", "var(--lumo-font-size-s)");
            row.add(stage);
        }
        return row;
    }

    private String dotColorFor(WorkflowTransition.Category c) {
        return switch (c) {
            case SUBMISSION -> "#3b82f6";
            case APPROVAL -> "#10b981";
            case STAGE_ADVANCE -> "#8b5cf6";
            case ESCALATION -> "#f59e0b";
            case TASK_ASSIGNED -> "#06b6d4";
            case TASK_CANCELLED -> "#6b7280";
            case COMPLETION -> "#22c55e";
            case OTHER -> "#9ca3af";
        };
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
