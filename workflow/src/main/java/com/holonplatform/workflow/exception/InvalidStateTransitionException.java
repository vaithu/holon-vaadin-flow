package com.holonplatform.workflow.exception;

import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowState;

/** Thrown when an action is not valid from a document's current state. */
public class InvalidStateTransitionException extends WorkflowException {

    private final WorkflowState currentState;
    private final WorkflowAction attemptedAction;

    public InvalidStateTransitionException(WorkflowState currentState, WorkflowAction attemptedAction) {
        super("Cannot perform action " + attemptedAction + " while document is in state " + currentState);
        this.currentState = currentState;
        this.attemptedAction = attemptedAction;
    }

    public WorkflowState getCurrentState() {
        return currentState;
    }

    public WorkflowAction getAttemptedAction() {
        return attemptedAction;
    }
}
