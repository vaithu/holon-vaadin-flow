package com.holonplatform.workflow.event;

import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.WorkflowState;

import java.time.LocalDateTime;

/**
 * Base type for every event the engine publishes. Carries enough about the
 * document (type and human-facing number, not just the id) for listeners to
 * write a useful message without loading it again.
 */
public abstract class WorkflowEvent {

    private final String tenantId;
    private final String documentId;
    private final String documentType;
    private final String documentNumber;
    private final String userId;
    private final LocalDateTime timestamp;
    private final String comment;
    private final WorkflowState previousState;
    private final WorkflowState newState;

    protected WorkflowEvent(DocumentWorkflow document, String userId, String comment,
                             WorkflowState previousState, WorkflowState newState, LocalDateTime timestamp) {
        this.tenantId = document.getTenantId();
        this.documentId = document.getId();
        this.documentType = document.getDocumentType();
        this.documentNumber = document.getDocumentNumber();
        this.userId = userId;
        this.timestamp = timestamp;
        this.comment = comment;
        this.previousState = previousState;
        this.newState = newState;
    }

    public String getTenantId() { return tenantId; }
    public String getDocumentId() { return documentId; }
    public String getDocumentType() { return documentType; }
    public String getDocumentNumber() { return documentNumber; }
    public String getUserId() { return userId; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getComment() { return comment; }
    public WorkflowState getPreviousState() { return previousState; }
    public WorkflowState getNewState() { return newState; }
}
