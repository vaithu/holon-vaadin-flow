package com.holonplatform.workflow.event;

import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.WorkflowState;

import java.time.LocalDateTime;

public class DocumentCompletedEvent extends WorkflowEvent {
    public DocumentCompletedEvent(DocumentWorkflow document, String userId, String comment,
              WorkflowState previousState, WorkflowState newState, LocalDateTime timestamp) {
        super(document, userId, comment, previousState, newState, timestamp);
    }
}
