package com.holonplatform.workflow;

import com.holonplatform.workflow.core.engine.DefaultWorkflowEngine;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.core.model.WorkflowTransition;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IdempotencyTest {

    @Test
    void duplicateSubmitWithSameKeyIsANoOp() {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");

        env.engine.submitDocument(Env.T1, d.getId(), "alice", "key-1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice", "key-1"); // duplicate

        List<WorkflowTransition> history = env.engine.getWorkflowHistory(Env.T1, d.getId());
        // The duplicate call must not produce a second set of audit rows.
        long submitRows = history.stream()
                .filter(t -> t.getAction() == com.holonplatform.workflow.core.model.WorkflowAction.SUBMIT)
                .count();
        assertEquals(2, submitRows, "only the first call's two SUBMIT audits should be recorded");
        assertEquals(WorkflowState.PENDING_APPROVAL, env.stateOf(d));
    }

    @Test
    void differentKeysForDifferentActionsOnTheSameDocument() {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");

        // The (tenant, key) pair is what matters for idempotency, NOT the
        // action. Two different keys for the same tenant are independent
        // and should both execute. Here we use one key for submit and a
        // different key for approve — both are first-time calls.
        env.engine.submitDocument(Env.T1, d.getId(), "alice", "key-submit");
        env.engine.approveDocument(Env.T1, d.getId(), "bob", "ok", "key-approve");

        // Replay the same two keys — both should be no-ops.
        env.engine.submitDocument(Env.T1, d.getId(), "alice", "key-submit");
        env.engine.approveDocument(Env.T1, d.getId(), "bob", "ok", "key-approve");

        List<WorkflowTransition> history = env.engine.getWorkflowHistory(Env.T1, d.getId());
        // The history should be the same as a single execution: 2 SUBMITs + 1 APPROVAL final.
        long submitRows = history.stream()
                .filter(t -> t.getAction() == com.holonplatform.workflow.core.model.WorkflowAction.SUBMIT)
                .count();
        assertEquals(2, submitRows, "duplicate submit key should not add a second set of SUBMIT rows");
        assertEquals(WorkflowState.APPROVED, env.stateOf(d));
    }

    @Test
    void duplicateApproveDoesNotDoubleRecordTheApproval() {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        env.engine.approveDocument(Env.T1, d.getId(), "bob", "ok", "approve-1");
        env.engine.approveDocument(Env.T1, d.getId(), "bob", "ok", "approve-1"); // dup

        List<WorkflowTransition> history = env.engine.getWorkflowHistory(Env.T1, d.getId());
        long finalApproveRows = history.stream()
                .filter(t -> t.getCategory() == com.holonplatform.workflow.core.model.WorkflowTransition.Category.APPROVAL
                        && t.getNewState() == WorkflowState.APPROVED)
                .count();
        assertEquals(1, finalApproveRows, "duplicate approve key must not double-approve");
    }

    @Test
    void nullKeyBehavesLikeNoIdempotency() {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");

        // Two null-key calls = two real calls.
        env.engine.submitDocument(Env.T1, d.getId(), "alice", null);
        // The second call is now from SUBMITTED state and will throw — the
        // engine doesn't paper over real errors. That confirms null keys
        // don't suppress real work.
        assertThrows(com.holonplatform.workflow.exception.InvalidStateTransitionException.class,
                () -> env.engine.submitDocument(Env.T1, d.getId(), "alice", null));
    }
}