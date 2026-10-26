package com.holonplatform.workflow.core.model;

/**
 * Generic states shared by every document type.
 * <p>
 * {@link #RETURNED} is reserved: the built-in state machine sends returned
 * documents straight back to {@link #DRAFT} (as specified), so no built-in
 * transition enters it. It exists for apps that supply their own
 * {@code WorkflowStateTransition} with a distinct "returned for changes"
 * stage.
 */
public enum WorkflowState {
    DRAFT,
    SUBMITTED,
    PENDING_APPROVAL,
    APPROVED,
    REJECTED,
    RETURNED,
    COMPLETED,
    RECALLED
}
