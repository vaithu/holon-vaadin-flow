package com.holonplatform.workflow.event;

import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.WorkflowState;

import java.time.LocalDateTime;

/**
 * Emitted after the last task of an approval stage approves and the
 * document moves into the next stage. The document's
 * {@code currentStage} has already been updated to {@code toStage} when
 * this event is published.
 */
public class StageAdvancedEvent extends WorkflowEvent {
    private final String fromStage;
    private final String toStage;

    public StageAdvancedEvent(DocumentWorkflow document, String userId,
                               String fromStage, String toStage, LocalDateTime timestamp) {
        super(document, userId, null, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL, timestamp);
        this.fromStage = fromStage;
        this.toStage = toStage;
    }

    public String getFromStage() { return fromStage; }
    public String getToStage() { return toStage; }
}
