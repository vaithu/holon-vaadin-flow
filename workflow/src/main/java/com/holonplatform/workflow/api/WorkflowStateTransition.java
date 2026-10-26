package com.holonplatform.workflow.api;

import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowContext;
import com.holonplatform.workflow.core.model.WorkflowState;

/**
 * Contract for validating and describing state transitions. The default
 * implementation ({@code core.engine.StateTransitionValidator}) encodes the
 * built-in state machine; apps may supply their own to extend or replace it.
 */
public interface WorkflowStateTransition {

    boolean isValidTransition(WorkflowState from, WorkflowState to);

    WorkflowState resolveTargetState(WorkflowState currentState, WorkflowAction action);

    void validate(DocumentWorkflow document, WorkflowAction action, WorkflowContext context);
}
