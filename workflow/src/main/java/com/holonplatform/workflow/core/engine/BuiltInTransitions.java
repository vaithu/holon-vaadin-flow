package com.holonplatform.workflow.core.engine;

import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowState;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Pure, static encoding of the built-in state machine's valid
 * {@code (fromState, action) -> toState} transitions. Used internally by
 * {@link StateTransitionValidator} (the pluggable
 * {@code WorkflowStateTransition} implementation apps interact with) so the
 * raw transition table has a single source of truth.
 */
public final class BuiltInTransitions {

    private static final Map<WorkflowState, Map<WorkflowAction, WorkflowState>> TRANSITIONS =
            new EnumMap<>(WorkflowState.class);

    static {
        put(WorkflowState.DRAFT, WorkflowAction.SUBMIT, WorkflowState.SUBMITTED);
        put(WorkflowState.SUBMITTED, WorkflowAction.SUBMIT, WorkflowState.PENDING_APPROVAL);
        put(WorkflowState.SUBMITTED, WorkflowAction.RETURN_TO_DRAFT, WorkflowState.DRAFT);
        put(WorkflowState.PENDING_APPROVAL, WorkflowAction.APPROVE, WorkflowState.APPROVED);
        put(WorkflowState.PENDING_APPROVAL, WorkflowAction.REJECT, WorkflowState.REJECTED);
        put(WorkflowState.PENDING_APPROVAL, WorkflowAction.RETURN_TO_DRAFT, WorkflowState.DRAFT);
        put(WorkflowState.REJECTED, WorkflowAction.RESUBMIT, WorkflowState.DRAFT);
        put(WorkflowState.APPROVED, WorkflowAction.COMPLETE, WorkflowState.COMPLETED);
        put(WorkflowState.APPROVED, WorkflowAction.RECALL, WorkflowState.RECALLED);
        put(WorkflowState.RECALLED, WorkflowAction.RESUBMIT, WorkflowState.DRAFT);
    }

    private static void put(WorkflowState from, WorkflowAction action, WorkflowState to) {
        TRANSITIONS.computeIfAbsent(from, s -> new EnumMap<>(WorkflowAction.class)).put(action, to);
    }

    private BuiltInTransitions() {
    }

    public static WorkflowState resolve(WorkflowState from, WorkflowAction action) {
        Map<WorkflowAction, WorkflowState> actions = TRANSITIONS.get(from);
        return actions == null ? null : actions.get(action);
    }

    public static boolean isValid(WorkflowState from, WorkflowAction action) {
        return resolve(from, action) != null;
    }

    public static Set<WorkflowAction> availableActions(WorkflowState from) {
        Map<WorkflowAction, WorkflowState> actions = TRANSITIONS.get(from);
        return actions == null ? EnumSet.noneOf(WorkflowAction.class) : EnumSet.copyOf(actions.keySet());
    }
}
