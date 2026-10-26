package com.holonplatform.workflow.event;

import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.core.model.WorkflowState;

import java.time.LocalDateTime;

/** An approval task was created; exactly one of the assignee fields is set. */
public class ApprovalCreatedEvent extends WorkflowEvent {
    private final String assignedTo;
    private final String assignedRole;
    private final String assignedDepartment;

    public ApprovalCreatedEvent(DocumentWorkflow document, String userId, WorkflowState previousState,
                                 WorkflowState newState, String assignedTo, String assignedRole,
                                 String assignedDepartment, LocalDateTime timestamp) {
        super(document, userId, null, previousState, newState, timestamp);
        this.assignedTo = assignedTo;
        this.assignedRole = assignedRole;
        this.assignedDepartment = assignedDepartment;
    }

    public String getAssignedTo() { return assignedTo; }
    public String getAssignedRole() { return assignedRole; }
    public String getAssignedDepartment() { return assignedDepartment; }
}
