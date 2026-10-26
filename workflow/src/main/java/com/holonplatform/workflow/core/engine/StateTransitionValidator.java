package com.holonplatform.workflow.core.engine;

import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.api.WorkflowStateTransition;
import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowContext;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.exception.InvalidStateTransitionException;

/**
 * Default {@link WorkflowStateTransition}, backed by the built-in transition
 * table in {@code util.StateTransitionValidator}. Apps that need extra
 * states or transitions provide their own {@code WorkflowStateTransition}
 * bean instead of subclassing this one.
 */
public class StateTransitionValidator implements WorkflowStateTransition {

    @Override
    public boolean isValidTransition(WorkflowState from, WorkflowState to) {
        for (WorkflowAction action : WorkflowAction.values()) {
            if (to.equals(resolveTargetState(from, action))) {
                return true;
            }
        }
        return false;
    }

    @Override
    public WorkflowState resolveTargetState(WorkflowState currentState, WorkflowAction action) {
        return BuiltInTransitions.resolve(currentState, action);
    }

    @Override
    public void validate(DocumentWorkflow document, WorkflowAction action, WorkflowContext context) {
        WorkflowState target = resolveTargetState(document.getState(), action);
        if (target == null) {
            throw new InvalidStateTransitionException(document.getState(), action);
        }
    }
}
