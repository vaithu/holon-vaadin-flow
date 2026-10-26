package com.holonplatform.workflow.core.model;

import java.time.LocalDateTime;

/**
 * Immutable audit record of a single transition, as returned by
 * {@code WorkflowEngine#getWorkflowHistory}. Augmented with
 * {@link Category} and an optional {@code taskId} so the UI can render a
 * categorized activity timeline without joining other tables.
 */
public final class WorkflowTransition {

    /**
     * High-level classification of the transition. The {@link #TIMELINE_CATEGORY_MAPPING}
     * picks one for each event type; UI code filters by category rather than by event class.
     */
    public enum Category {
        /** Order was submitted, resubmitted, returned, or recalled. */
        SUBMISSION,
        /** A stage's tasks all approved and the document advanced to the next stage. */
        STAGE_ADVANCE,
        /** An approver acted (approved or rejected). The actor is the approver. */
        APPROVAL,
        /** An approval task was reassigned to a backup role because of an escalation timeout. */
        ESCALATION,
        /** A task was created and assigned to an approver. */
        TASK_ASSIGNED,
        /** A task was cancelled because the document was rejected/returned. */
        TASK_CANCELLED,
        /** Document reached its terminal state (APPROVED or COMPLETED). */
        COMPLETION,
        /** Generic audit row not tied to a UI-rendered concept. Used for partial-approval audits. */
        OTHER
    }

    private final String id;
    private final String tenantId;
    private final String documentId;
    private final WorkflowState previousState;
    private final WorkflowState newState;
    private final WorkflowAction action;
    private final String performedBy;
    private final String comment;
    private final LocalDateTime performedAt;
    private final Category category;
    private final String taskId;
    private final String fromStage;
    private final String toStage;

    public WorkflowTransition(String id, String tenantId, String documentId,
                               WorkflowState previousState, WorkflowState newState,
                               WorkflowAction action, String performedBy,
                               String comment, LocalDateTime performedAt) {
        this(id, tenantId, documentId, previousState, newState, action, performedBy,
                comment, performedAt, Category.OTHER, null, null, null);
    }

    public WorkflowTransition(String id, String tenantId, String documentId,
                               WorkflowState previousState, WorkflowState newState,
                               WorkflowAction action, String performedBy,
                               String comment, LocalDateTime performedAt,
                               Category category, String taskId,
                               String fromStage, String toStage) {
        this.id = id;
        this.tenantId = tenantId;
        this.documentId = documentId;
        this.previousState = previousState;
        this.newState = newState;
        this.action = action;
        this.performedBy = performedBy;
        this.comment = comment;
        this.performedAt = performedAt;
        this.category = category == null ? Category.OTHER : category;
        this.taskId = taskId;
        this.fromStage = fromStage;
        this.toStage = toStage;
    }

    public String getId() { return id; }
    public String getTenantId() { return tenantId; }
    public String getDocumentId() { return documentId; }
    public WorkflowState getPreviousState() { return previousState; }
    public WorkflowState getNewState() { return newState; }
    public WorkflowAction getAction() { return action; }
    public String getPerformedBy() { return performedBy; }
    public String getComment() { return comment; }
    public LocalDateTime getPerformedAt() { return performedAt; }
    public Category getCategory() { return category; }
    public String getTaskId() { return taskId; }
    public String getFromStage() { return fromStage; }
    public String getToStage() { return toStage; }
}
