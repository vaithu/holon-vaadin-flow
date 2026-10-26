package com.holonplatform.workflow.event;

import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.WorkflowState;

import java.time.LocalDateTime;

/**
 * An overdue approval task was replaced by a task for {@code escalatedToRole}.
 * <p>
 * The base event's {@code userId} is {@code null}: an escalation is
 * performed by the engine on behalf of a scheduler, not by a human user, so
 * using "system" would muddle the audit trail. Listeners that want to
 * distinguish a human action from a system action should check for
 * {@code userId == null} (or use the dedicated
 * {@link #getOriginalTaskId()} / {@link #getEscalatedToRole()} accessors
 * to detect escalations specifically).
 */
public class ApprovalEscalatedEvent extends WorkflowEvent {
    private final String escalatedToRole;
    private final String originalTaskId;

    public ApprovalEscalatedEvent(DocumentWorkflow document, String comment,
                                   String escalatedToRole, String originalTaskId, LocalDateTime timestamp) {
        super(document, null, comment, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL, timestamp);
        this.escalatedToRole = escalatedToRole;
        this.originalTaskId = originalTaskId;
    }

    public String getEscalatedToRole() { return escalatedToRole; }
    public String getOriginalTaskId() { return originalTaskId; }

    /** Convenience: always {@code true} for this event type — survives the removal of the "system" userId. */
    public boolean isSystemInitiated() { return true; }
}
