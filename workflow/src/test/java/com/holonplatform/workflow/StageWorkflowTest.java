package com.holonplatform.workflow;

import com.holonplatform.workflow.core.model.ApprovalStage;
import com.holonplatform.workflow.core.model.ApprovalTask;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.event.StageAdvancedEvent;
import com.holonplatform.workflow.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Sequential multi-stage approval: a document with N stages advances to
 * APPROVED only when all N stages' tasks have been approved. Tasks in a
 * non-current stage are not visible to approvers; a document in stage 2
 * has zero stage-1 tasks.
 */
class StageWorkflowTest {

    @Test
    void singleStageDefinitionBehavesLikeTheOldModel() {
        Env env = new Env();
        env.define(Env.T1, "order", RuleDefinition.amount("10000", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "12500");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        // Old behavior: one task for the manager, approving closes the doc.
        assertEquals(WorkflowState.PENDING_APPROVAL, env.stateOf(d));
        assertEquals(1, env.tasksOf(d, ApprovalTask.Status.PENDING).size());
        env.engine.approveDocument(Env.T1, d.getId(), "bob", null);
        assertEquals(WorkflowState.APPROVED, env.stateOf(d));
        assertNull(d.getCurrentStage(), "currentStage cleared on close");
    }

    @Test
    void twoStageChainAdvancesOnlyAfterAllStage1TasksApprove() {
        Env env = new Env();
        env.publishStages(Env.T1, "po",
                new ApprovalStage("manager", List.of(RuleDefinition.amount("10000", "manager"))),
                new ApprovalStage("director", List.of(RuleDefinition.amount("10000", "director"))));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "12500");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        // Stage 1: manager. Director has no task yet.
        assertEquals("manager", d.getCurrentStage());
        assertEquals(1, env.tasksOf(d, ApprovalTask.Status.PENDING).size());
        assertEquals(1, env.engine.getApprovalTasks(Env.T1, "bob").size());
        assertEquals(0, env.engine.getApprovalTasks(Env.T1, "carol").size(),
                "director has no stage-1 task");

        // Manager approves — doc advances to stage 2.
        env.recorder.events.clear();
        env.engine.approveDocument(Env.T1, d.getId(), "bob", "ok");
        env.reload(d);
        assertEquals("director", d.getCurrentStage());
        assertEquals(WorkflowState.PENDING_APPROVAL, env.stateOf(d));
        assertEquals(List.of("StageAdvancedEvent", "ApprovalCreatedEvent"), env.recorder.names());

        // Director's task is now visible.
        assertEquals(1, env.engine.getApprovalTasks(Env.T1, "carol").size());
        assertEquals(0, env.engine.getApprovalTasks(Env.T1, "bob").size(),
                "manager no longer has a task — the chain moved on");

        // Director approves — doc closes.
        env.engine.approveDocument(Env.T1, d.getId(), "carol", "ok");
        env.reload(d);
        assertEquals(WorkflowState.APPROVED, env.stateOf(d));
        assertNull(d.getCurrentStage());
    }

    @Test
    void rejectAtAnyStageRejectsTheDocumentAndCancelsPendingTasks() {
        Env env = new Env();
        env.publishStages(Env.T1, "po",
                new ApprovalStage("manager", List.of(RuleDefinition.amount("10000", "manager"))),
                new ApprovalStage("director", List.of(RuleDefinition.amount("10000", "director"))));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "12500");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        env.engine.approveDocument(Env.T1, d.getId(), "bob", "ok");
        env.reload(d);
        assertEquals("director", d.getCurrentStage());

        env.engine.rejectDocument(Env.T1, d.getId(), "carol", "nope");
        env.reload(d);
        assertEquals(WorkflowState.REJECTED, env.stateOf(d));
        assertEquals(1, env.tasksOf(d, ApprovalTask.Status.REJECTED).size());
        assertEquals(0, env.tasksOf(d, ApprovalTask.Status.PENDING).size());
        assertNull(d.getCurrentStage());
    }

    @Test
    void parallelApproversInSameStageBothMustApprove() {
        Env env = new Env();
        env.publishStages(Env.T1, "po",
                new ApprovalStage("dual",
                        List.of(
                                RuleDefinition.amount("10000", "manager"),
                                RuleDefinition.amount("10000", "finance"))));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "12500");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        assertEquals(2, env.tasksOf(d, ApprovalTask.Status.PENDING).size());

        // One approval: not enough to advance.
        env.engine.approveDocument(Env.T1, d.getId(), "bob", null);
        env.reload(d);
        assertEquals(WorkflowState.PENDING_APPROVAL, env.stateOf(d));
        assertEquals("dual", d.getCurrentStage());

        // Second approval closes the (only) stage.
        env.engine.approveDocument(Env.T1, d.getId(), "fin", null);
        env.reload(d);
        assertEquals(WorkflowState.APPROVED, env.stateOf(d));
    }

    @Test
    void getAvailableActionsReflectsOnlyCurrentStageTasks() {
        Env env = new Env();
        env.publishStages(Env.T1, "po",
                new ApprovalStage("manager", List.of(RuleDefinition.amount("10000", "manager"))),
                new ApprovalStage("director", List.of(RuleDefinition.amount("10000", "director"))));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "12500");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        // Stage 1: bob (manager) sees APPROVE/REJECT/RETURN_TO_DRAFT; carol (director) sees none.
        var bob = env.engine.getAvailableActions(Env.T1, d.getId(), "bob");
        assertTrue(bob.contains(WorkflowAction.APPROVE));
        assertTrue(bob.contains(WorkflowAction.REJECT));
        var carol = env.engine.getAvailableActions(Env.T1, d.getId(), "carol");
        assertFalse(carol.contains(WorkflowAction.APPROVE),
                "director has no task in stage 1 — must not see APPROVE");
        assertFalse(carol.contains(WorkflowAction.REJECT));

        // Advance to stage 2.
        env.engine.approveDocument(Env.T1, d.getId(), "bob", null);
        env.reload(d);

        // Stage 2: carol now sees APPROVE; bob doesn't.
        var carolAfter = env.engine.getAvailableActions(Env.T1, d.getId(), "carol");
        assertTrue(carolAfter.contains(WorkflowAction.APPROVE));
        var bobAfter = env.engine.getAvailableActions(Env.T1, d.getId(), "bob");
        assertFalse(bobAfter.contains(WorkflowAction.APPROVE),
                "manager's stage-1 task is gone — must not see APPROVE anymore");
    }

    @Test
    void getApprovalTasksIsStageAware() {
        Env env = new Env();
        env.publishStages(Env.T1, "po",
                new ApprovalStage("manager", List.of(RuleDefinition.amount("10000", "manager"))),
                new ApprovalStage("director", List.of(RuleDefinition.amount("10000", "director"))));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "12500");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        // Stage 1.
        assertEquals(1, env.engine.getApprovalTasks(Env.T1, "bob").size());
        assertEquals(0, env.engine.getApprovalTasks(Env.T1, "carol").size());

        // Advance.
        env.engine.approveDocument(Env.T1, d.getId(), "bob", null);
        env.reload(d);

        // Stage 2.
        assertEquals(0, env.engine.getApprovalTasks(Env.T1, "bob").size());
        assertEquals(1, env.engine.getApprovalTasks(Env.T1, "carol").size());
    }

    @Test
    void emptyStageIsSkippedAutomatically() {
        Env env = new Env();
        env.publishStages(Env.T1, "po",
                new ApprovalStage("noop-empty", List.of()),                          // always matches nothing
                new ApprovalStage("manager", List.of(RuleDefinition.amount("10000", "manager"))));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "12500");
        env.recorder.events.clear();
        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        env.reload(d);
        assertEquals("manager", d.getCurrentStage(),
                "submit should skip past the empty stage and land on the next one with tasks");
        assertTrue(env.recorder.events.stream().anyMatch(e -> e instanceof StageAdvancedEvent),
                "a stage-advanced event should be emitted when skipping an empty stage");
    }

    @Test
    void authorCannotApproveBecauseNotAnApprover() {
        Env env = new Env();
        env.publishStages(Env.T1, "po",
                new ApprovalStage("manager", List.of(RuleDefinition.amount("10000", "manager"))));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "12500");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        // alice is the creator, no self-approval allowed by default
        assertThrows(UnauthorizedException.class,
                () -> env.engine.approveDocument(Env.T1, d.getId(), "alice", null));
    }

    @Test
    void threeStageChainApproveAndFinalize() {
        Env env = new Env();
        env.publishStages(Env.T1, "po",
                new ApprovalStage("manager", List.of(RuleDefinition.amount("10000", "manager"))),
                new ApprovalStage("director", List.of(RuleDefinition.amount("10000", "director"))),
                new ApprovalStage("vp", List.of(RuleDefinition.hierarchy(2))));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "12500");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        env.engine.approveDocument(Env.T1, d.getId(), "bob", null);
        env.reload(d);
        assertEquals("director", d.getCurrentStage());

        env.engine.approveDocument(Env.T1, d.getId(), "carol", null);
        env.reload(d);
        assertEquals("vp", d.getCurrentStage());

        // alice's hierarchy-2 manager is carol (via bob -> carol)
        env.engine.approveDocument(Env.T1, d.getId(), "carol", null);
        env.reload(d);
        assertEquals(WorkflowState.APPROVED, env.stateOf(d));
    }
}
