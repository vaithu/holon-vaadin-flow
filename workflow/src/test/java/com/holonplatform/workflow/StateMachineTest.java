package com.holonplatform.workflow;

import com.holonplatform.workflow.core.engine.StateTransitionValidator;
import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.exception.InvalidStateTransitionException;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.holonplatform.workflow.core.model.WorkflowState.*;
import static org.junit.jupiter.api.Assertions.*;

class StateMachineTest {

    private final StateTransitionValidator validator = new StateTransitionValidator();

    /** The ten transitions from the specification, and nothing else. */
    private static final Set<List<WorkflowState>> SPEC = Set.of(
            List.of(DRAFT, SUBMITTED),
            List.of(SUBMITTED, PENDING_APPROVAL),
            List.of(PENDING_APPROVAL, APPROVED),
            List.of(PENDING_APPROVAL, REJECTED),
            List.of(REJECTED, DRAFT),
            List.of(SUBMITTED, DRAFT),
            List.of(PENDING_APPROVAL, DRAFT),
            List.of(APPROVED, COMPLETED),
            List.of(APPROVED, RECALLED),
            List.of(RECALLED, DRAFT));

    @Test
    void reachableStatePairsAreExactlyTheSpecifiedTransitions() {
        Set<List<WorkflowState>> actual = new HashSet<>();
        for (WorkflowState from : WorkflowState.values()) {
            for (WorkflowState to : WorkflowState.values()) {
                if (validator.isValidTransition(from, to)) {
                    actual.add(List.of(from, to));
                }
            }
        }
        assertEquals(SPEC, actual);
    }

    @Test
    void everyActionMapsToTheExpectedTargetState() {
        assertEquals(SUBMITTED, validator.resolveTargetState(DRAFT, WorkflowAction.SUBMIT));
        assertEquals(PENDING_APPROVAL, validator.resolveTargetState(SUBMITTED, WorkflowAction.SUBMIT));
        assertEquals(DRAFT, validator.resolveTargetState(SUBMITTED, WorkflowAction.RETURN_TO_DRAFT));
        assertEquals(APPROVED, validator.resolveTargetState(PENDING_APPROVAL, WorkflowAction.APPROVE));
        assertEquals(REJECTED, validator.resolveTargetState(PENDING_APPROVAL, WorkflowAction.REJECT));
        assertEquals(DRAFT, validator.resolveTargetState(PENDING_APPROVAL, WorkflowAction.RETURN_TO_DRAFT));
        assertEquals(DRAFT, validator.resolveTargetState(REJECTED, WorkflowAction.RESUBMIT));
        assertEquals(COMPLETED, validator.resolveTargetState(APPROVED, WorkflowAction.COMPLETE));
        assertEquals(RECALLED, validator.resolveTargetState(APPROVED, WorkflowAction.RECALL));
        assertEquals(DRAFT, validator.resolveTargetState(RECALLED, WorkflowAction.RESUBMIT));
    }

    @Test
    void completedIsTerminal() {
        for (WorkflowAction a : WorkflowAction.values()) {
            assertNull(validator.resolveTargetState(COMPLETED, a), "COMPLETED must have no exit via " + a);
        }
    }

    @Test
    void returnedStateIsReservedAndUnreachableInTheBuiltInMachine() {
        for (WorkflowState s : WorkflowState.values()) {
            assertFalse(validator.isValidTransition(s, RETURNED), "nothing may enter RETURNED from " + s);
            assertFalse(validator.isValidTransition(RETURNED, s), "RETURNED has no exits");
        }
    }

    @Test
    void invalidActionIsRejectedWithTheStateAndActionInTheException() {
        Env env = new Env();
        Env.TestDoc doc = env.draft(Env.T1, "alice", "order", "1");
        InvalidStateTransitionException e = assertThrows(InvalidStateTransitionException.class,
                () -> validator.validate(doc, WorkflowAction.APPROVE, null));
        assertEquals(DRAFT, e.getCurrentState());
        assertEquals(WorkflowAction.APPROVE, e.getAttemptedAction());
    }
}
