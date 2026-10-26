package com.holonplatform.workflow.core.timeline;

import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.core.model.WorkflowTransition;

import java.time.LocalDateTime;

/**
 * One row in a document's activity timeline. {@code TimelineService} maps
 * raw {@link WorkflowTransition} rows to this shape.
 *
 * <p>Fields are designed for direct rendering — verb is a present-tense
 * action label, detail is the human-readable comment (truncated to
 * {@code commentMaxLength} characters), and icon is a CSS class name the
 * UI can resolve to a coloured dot.
 */
public final class TimelineEntry {

    private final String transitionId;
    private final LocalDateTime occurredAt;
    private final String actor;
    private final WorkflowTransition.Category category;
    private final String verb;
    private final String detail;
    private final String icon;
    private final WorkflowState fromState;
    private final WorkflowState toState;
    private final String taskId;
    private final String fromStage;
    private final String toStage;

    public TimelineEntry(String transitionId, LocalDateTime occurredAt, String actor,
                          WorkflowTransition.Category category, String verb, String detail, String icon,
                          WorkflowState fromState, WorkflowState toState,
                          String taskId, String fromStage, String toStage) {
        this.transitionId = transitionId;
        this.occurredAt = occurredAt;
        this.actor = actor;
        this.category = category;
        this.verb = verb;
        this.detail = detail;
        this.icon = icon;
        this.fromState = fromState;
        this.toState = toState;
        this.taskId = taskId;
        this.fromStage = fromStage;
        this.toStage = toStage;
    }

    public String getTransitionId() { return transitionId; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public String getActor() { return actor; }
    public WorkflowTransition.Category getCategory() { return category; }
    public String getVerb() { return verb; }
    public String getDetail() { return detail; }
    public String getIcon() { return icon; }
    public WorkflowState getFromState() { return fromState; }
    public WorkflowState getToState() { return toState; }
    public String getTaskId() { return taskId; }
    public String getFromStage() { return fromStage; }
    public String getToStage() { return toStage; }
}