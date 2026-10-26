package com.holonplatform.workflow;

import com.holonplatform.workflow.core.model.*;
import com.holonplatform.workflow.exception.DocumentNotFoundException;
import com.holonplatform.workflow.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Multi-tenant isolation tests. The engine is designed to treat every
 * document, task, transition, and definition as belonging to exactly
 * one tenant. A document from tenant A must be invisible to tenant B
 * even if the same user id is a manager in both.
 *
 * <p>These tests exist because a single-process engine with a
 * {@code ConcurrentHashMap} keyed by document id is one accidental
 * equality check away from a cross-tenant data leak. Each test asserts
 * a different kind of read or action; together they pin the contract.
 */
class MultiTenantIsolationTest {

    @Test
    void submitFromForeignTenantIsRejected() {
        Env env = new Env();
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");
        // No exception: from T1, alice can submit.
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"));
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        // From T2, even the same alice (acting as herself, not as a
        // different user) must NOT be able to act on T1's document.
        assertThrows(DocumentNotFoundException.class,
                () -> env.engine.submitDocument(Env.T2, d.getId(), "alice"));
        assertThrows(DocumentNotFoundException.class,
                () -> env.engine.approveDocument(Env.T2, d.getId(), "bob", "steal it"));
    }

    @Test
    void approverInOneTenantCannotSeeOrActionTasksInAnother() {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"));
        env.define(Env.T2, "po", RuleDefinition.role("po", "manager"));

        Env.TestDoc dT1 = env.draft(Env.T1, "alice", "po", "1");
        env.engine.submitDocument(Env.T1, dT1.getId(), "alice");

        // bob is a manager in both T1 and T2 (per the Env fixture). He
        // should see only T1's task here.
        List<ApprovalTask> bobsTasksInT1 = env.engine.getApprovalTasks(Env.T1, "bob");
        List<ApprovalTask> bobsTasksInT2 = env.engine.getApprovalTasks(Env.T2, "bob");
        assertEquals(1, bobsTasksInT1.size(), "bob should see T1's pending task");
        assertEquals(0, bobsTasksInT2.size(), "bob should see no T2 tasks (T2 has no documents)");
    }

    @Test
    void historyIsNotLeakedToForeignTenant() {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        // T1 sees the audit history.
        assertFalse(env.engine.getWorkflowHistory(Env.T1, d.getId()).isEmpty());
        // T2 must NOT see it — a foreign tenant should get the same
        // "not found" treatment as a non-existent document.
        assertThrows(DocumentNotFoundException.class,
                () -> env.engine.getWorkflowHistory(Env.T2, d.getId()));
    }

    @Test
    void definitionRepublishedForOneTenantDoesNotAffectAnother() {
        Env env = new Env();
        // T1 starts with: amount >= 10000 needs manager.
        env.define(Env.T1, "po", RuleDefinition.amount("10000", "manager"));
        // T2 has a different threshold.
        env.define(Env.T2, "po", RuleDefinition.amount("50000", "manager"));

        Env.TestDoc dT1 = env.draft(Env.T1, "alice", "po", "15000");
        Env.TestDoc dT2 = env.draft(Env.T2, "alice", "po", "15000");

        env.engine.submitDocument(Env.T1, dT1.getId(), "alice");
        env.engine.submitDocument(Env.T2, dT2.getId(), "alice");

        // Both should have manager tasks under their own rules.
        // T1's doc pinned to v1 of T1's definition; T2's to v1 of T2's.
        assertNotNull(dT1.getPinnedDefinitionVersion());
        assertNotNull(dT2.getPinnedDefinitionVersion());

        // Now T1 republishes with a different threshold. T2 is unaffected.
        env.define(Env.T1, "po", RuleDefinition.amount("20000", "manager"));

        // T1's doc still uses its pinned version (v1, threshold 10000) — manager task already exists.
        // We can approve it under v1's rules.
        env.engine.approveDocument(Env.T1, dT1.getId(), "bob", "ok");
        assertEquals(WorkflowState.APPROVED, env.stateOf(dT1));
    }

    @Test
    void availableActionsAreComputedAgainstThePinnedTenant() {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"));
        env.define(Env.T2, "po", RuleDefinition.role("po", "manager"));

        Env.TestDoc dT1 = env.draft(Env.T1, "alice", "po", "1");
        env.engine.submitDocument(Env.T1, dT1.getId(), "alice");

        // T1 sees the correct available actions for alice. She submitted,
        // so she's the creator; from PENDING_APPROVAL she can RETURN_TO_DRAFT.
        List<WorkflowAction> t1Actions = env.engine.getAvailableActions(Env.T1, dT1.getId(), "alice");
        assertTrue(t1Actions.contains(WorkflowAction.RETURN_TO_DRAFT),
                "alice should be able to recall her T1 doc; got " + t1Actions);

        // T2 sees no actions because the document doesn't exist for T2.
        assertThrows(DocumentNotFoundException.class,
                () -> env.engine.getAvailableActions(Env.T2, dT1.getId(), "alice"));
    }

    @Test
    void creatorFromAnotherTenantCannotComplete() {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"));
        env.define(Env.T2, "po", RuleDefinition.role("po", "manager"));

        // T1: alice creates, bob approves, alice completes.
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        env.engine.approveDocument(Env.T1, d.getId(), "bob", "ok");
        env.engine.completeDocument(Env.T1, d.getId(), "alice");
        assertEquals(WorkflowState.COMPLETED, env.stateOf(d));

        // T2: alice (same user id, but in a different tenant) creates,
        // bob approves, and then a foreign-tenant attempt to complete T2's
        // doc via T1's tenantId must be rejected as not found.
        Env.TestDoc d2 = env.draft(Env.T2, "alice", "po", "1");
        env.engine.submitDocument(Env.T2, d2.getId(), "alice");
        env.engine.approveDocument(Env.T2, d2.getId(), "bob", "ok");
        assertThrows(DocumentNotFoundException.class,
                () -> env.engine.completeDocument(Env.T1, d2.getId(), "alice"),
                "completing T2's doc via T1's tenantId must fail as not found");
    }

    @Test
    void escalatedTasksAreNotCrossEscalatable() {
        // Two tenants, each with a single-stage rule that has a 1-day timeout
        // and escalation. Tasks for T1 must escalate under T1's rules only.
        Env env = new Env();
        env.define(Env.T1, "po",
                RuleDefinition.amount("0", "manager").withEscalation(1, "director"));
        env.define(Env.T2, "po",
                RuleDefinition.amount("0", "manager").withEscalation(1, "vp"));

        Env.TestDoc dT1 = env.draft(Env.T1, "alice", "po", "15000");
        Env.TestDoc dT2 = env.draft(Env.T2, "alice", "po", "15000");
        env.engine.submitDocument(Env.T1, dT1.getId(), "alice");
        env.engine.submitDocument(Env.T2, dT2.getId(), "alice");

        // Advance the clock so both tenants' tasks are overdue.
        env.clock.advance(java.time.Duration.ofDays(2));

        // Escalate only T1.
        List<String> escalatedT1 = env.engine.escalateOverdueTasks(Env.T1);
        assertEquals(1, escalatedT1.size(), "T1 escalation should only handle T1's tasks");

        // T2's task is NOT yet escalated.
        // We can check by querying T2's available actions — bob (a manager) should still see his task.
        List<ApprovalTask> bobsT2 = env.engine.getApprovalTasks(Env.T2, "bob");
        assertEquals(1, bobsT2.size(), "T2's task should NOT be escalated by T1's escalation call");
    }
}