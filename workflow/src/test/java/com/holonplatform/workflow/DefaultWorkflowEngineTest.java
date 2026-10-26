package com.holonplatform.workflow;

import com.holonplatform.workflow.core.model.*;
import com.holonplatform.workflow.event.*;
import com.holonplatform.workflow.exception.*;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DefaultWorkflowEngineTest {

    // ---------------------------------------------------------------- happy paths

    @Test
    void noMatchingRuleAutoApprovesAndSkipsApprovalEvents() {
        Env env = new Env();
        env.define(Env.T1, "order", RuleDefinition.amount("10000", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "5");

        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        assertEquals(WorkflowState.APPROVED, env.stateOf(d));
        assertTrue(env.tasks.findByDocumentId(Env.T1, d.getId()).isEmpty());
        assertEquals(List.of("DocumentSubmittedEvent", "DocumentApprovedEvent"), env.recorder.names());
        assertEquals("system", env.recorder.of(DocumentApprovedEvent.class).get(0).getUserId());
    }

    @Test
    void singleApproverFlowMovesThroughEveryEventInOrder() {
        Env env = new Env();
        Env.TestDoc d = env.pendingManagerApproval();

        env.engine.approveDocument(Env.T1, d.getId(), "bob", "looks good");

        assertEquals(WorkflowState.APPROVED, env.stateOf(d));
        assertEquals(List.of("DocumentApprovedEvent"), env.recorder.names());
        DocumentApprovedEvent evt = env.recorder.of(DocumentApprovedEvent.class).get(0);
        assertEquals("bob", evt.getUserId());
        assertEquals("looks good", evt.getComment());
        assertEquals(WorkflowState.PENDING_APPROVAL, evt.getPreviousState());

        env.engine.completeDocument(Env.T1, d.getId(), "alice");
        assertEquals(WorkflowState.COMPLETED, env.stateOf(d));
        assertNotNull(env.reload(d).getCompletedAt());
    }

    @Test
    void submitCreatesEventsForDraftToSubmittedThenApprovalCreated() {
        Env env = new Env();
        env.define(Env.T1, "order", RuleDefinition.amount("10000", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "20000");

        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        assertEquals(List.of("DocumentSubmittedEvent", "ApprovalCreatedEvent"), env.recorder.names());
        assertEquals(WorkflowState.PENDING_APPROVAL, env.stateOf(d));
        assertNotNull(env.reload(d).getSubmittedAt());
        ApprovalCreatedEvent created = env.recorder.of(ApprovalCreatedEvent.class).get(0);
        assertEquals("manager", created.getAssignedRole());
        assertEquals(d.getId(), created.getDocumentId());
        assertEquals("ORDER-1", created.getDocumentNumber());
    }

    // ---------------------------------------------------------------- multi-approver

    @Test
    void allTasksMustApproveBeforeTheDocumentDoes() {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"), RuleDefinition.role("po", "finance"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        env.recorder.events.clear();

        env.engine.approveDocument(Env.T1, d.getId(), "bob", null);
        assertEquals(WorkflowState.PENDING_APPROVAL, env.stateOf(d), "one of two approvals must not close the document");
        assertTrue(env.recorder.of(DocumentApprovedEvent.class).isEmpty());
        assertEquals(1, env.tasksOf(d, ApprovalTask.Status.APPROVED).size());
        assertEquals(1, env.tasksOf(d, ApprovalTask.Status.PENDING).size());

        env.engine.approveDocument(Env.T1, d.getId(), "fin", null);
        assertEquals(WorkflowState.APPROVED, env.stateOf(d));
        assertEquals(1, env.recorder.of(DocumentApprovedEvent.class).size());
        assertEquals(2, env.tasksOf(d, ApprovalTask.Status.APPROVED).size());
    }

    @Test
    void oneRejectionRejectsTheDocumentAndCancelsTheOtherTask() {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"), RuleDefinition.role("po", "finance"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        env.engine.rejectDocument(Env.T1, d.getId(), "bob", "not now");

        assertEquals(WorkflowState.REJECTED, env.stateOf(d));
        assertEquals(1, env.tasksOf(d, ApprovalTask.Status.REJECTED).size());
        assertEquals(1, env.tasksOf(d, ApprovalTask.Status.CANCELLED).size(), "finance's task must be cancelled, not left pending");
        assertTrue(env.tasksOf(d, ApprovalTask.Status.PENDING).isEmpty());
    }

    @Test
    void sameApproverRequiredByTwoRulesGetsOneTaskNotTwo() {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.amount("0", "manager"), RuleDefinition.role("po", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");

        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        assertEquals(1, env.tasksOf(d).size());
        env.engine.approveDocument(Env.T1, d.getId(), "bob", null);
        assertEquals(WorkflowState.APPROVED, env.stateOf(d));
    }

    // ---------------------------------------------------------------- authorization

    @Test
    void onlyTheCreatorMaySubmit() {
        Env env = new Env();
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "1");
        UnauthorizedException e = assertThrows(UnauthorizedException.class,
                () -> env.engine.submitDocument(Env.T1, d.getId(), "bob"));
        assertEquals(WorkflowState.DRAFT, env.stateOf(d), "a rejected authorization must not have mutated the document");
        assertTrue(env.recorder.events.isEmpty());
    }

    @Test
    void creatorCannotApproveOrRejectOwnDocumentByDefault() {
        Env env = new Env();
        env.define(Env.T1, "order", RuleDefinition.role("order", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "bob", "order", "1"); // bob is a manager AND the creator
        env.engine.submitDocument(Env.T1, d.getId(), "bob");

        assertThrows(UnauthorizedException.class, () -> env.engine.approveDocument(Env.T1, d.getId(), "bob", null));
        assertThrows(UnauthorizedException.class, () -> env.engine.rejectDocument(Env.T1, d.getId(), "bob", "no"));
        assertEquals(WorkflowState.PENDING_APPROVAL, env.stateOf(d));
    }

    @Test
    void selfApprovalCanBeExplicitlyEnabled() {
        Env env = new Env(true, com.holonplatform.workflow.api.TransactionRunner.NONE);
        env.define(Env.T1, "order", RuleDefinition.role("order", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "bob", "order", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "bob");

        env.engine.approveDocument(Env.T1, d.getId(), "bob", null);
        assertEquals(WorkflowState.APPROVED, env.stateOf(d));
    }

    @Test
    void userWithoutAMatchingTaskCannotApprove() {
        Env env = new Env();
        Env.TestDoc d = env.pendingManagerApproval();
        assertThrows(UnauthorizedException.class, () -> env.engine.approveDocument(Env.T1, d.getId(), "carol", null),
                "carol is a director, not the assigned manager role");
    }

    @Test
    void aRoleAssignedTaskIsClaimableByAnyUserWithThatRoleNotJustOne() {
        // Both bob and dave hold "manager"; the task is assigned to the role, not to a specific person.
        Env env = new Env();
        Env.TestDoc d = env.pendingManagerApproval();
        env.engine.approveDocument(Env.T1, d.getId(), "dave", null);
        assertEquals(WorkflowState.APPROVED, env.stateOf(d));
    }

    @Test
    void onlyCreatorMayResubmitRecallOrCompleteIsOpen() {
        Env env = new Env();
        Env.TestDoc d = env.pendingManagerApproval();
        env.engine.approveDocument(Env.T1, d.getId(), "bob", null);

        assertThrows(UnauthorizedException.class, () -> env.engine.recallDocument(Env.T1, d.getId(), "bob", "x"));
        env.engine.recallDocument(Env.T1, d.getId(), "alice", "rework");
        assertThrows(UnauthorizedException.class, () -> env.engine.resubmitRejectedDocument(Env.T1, d.getId(), "bob"));
        env.engine.resubmitRejectedDocument(Env.T1, d.getId(), "alice");
        assertEquals(WorkflowState.DRAFT, env.stateOf(d));
    }

    @Test
    void reasonIsRequiredForRejectReturnAndRecall() {
        Env env = new Env();
        Env.TestDoc d = env.pendingManagerApproval();
        assertThrows(IllegalArgumentException.class, () -> env.engine.rejectDocument(Env.T1, d.getId(), "bob", ""));
        assertThrows(IllegalArgumentException.class, () -> env.engine.rejectDocument(Env.T1, d.getId(), "bob", null));
        assertThrows(IllegalArgumentException.class, () -> env.engine.returnToDraft(Env.T1, d.getId(), "alice", " "));
    }

    // ---------------------------------------------------------------- tenant isolation

    @Test
    void aDocumentFromAnotherTenantIsReportedAsNotFound() {
        Env env = new Env();
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "1");
        assertThrows(DocumentNotFoundException.class, () -> env.engine.submitDocument(Env.T2, d.getId(), "alice"));
        assertThrows(DocumentNotFoundException.class, () -> env.engine.getWorkflowHistory(Env.T2, d.getId()));
    }

    @Test
    void definitionsAndTasksDoNotLeakAcrossTenants() {
        Env env = new Env();
        env.define(Env.T1, "order", RuleDefinition.amount("0", "manager"));
        // T2 has no definition published for "order" at all.
        Env.TestDoc d2 = env.draft(Env.T2, "alice", "order", "1");
        assertThrows(WorkflowDefinitionException.class, () -> env.engine.submitDocument(Env.T2, d2.getId(), "alice"));
    }

    @Test
    void publishingADefinitionForAnotherTenantIsRejected() {
        Env env = new Env();
        WorkflowDefinition mismatched = new WorkflowDefinition(Env.T2, "order", false, List.<ApprovalStage>of());
        assertThrows(WorkflowDefinitionException.class, () -> env.engine.publishWorkflowDefinition(Env.T1, mismatched));
    }

    // ---------------------------------------------------------------- state validation

    @Test
    void actionsInvalidFromTheCurrentStateAreRejectedAndChangeNothing() {
        Env env = new Env();
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "1");
        assertThrows(InvalidStateTransitionException.class, () -> env.engine.approveDocument(Env.T1, d.getId(), "alice", null));
        assertThrows(InvalidStateTransitionException.class, () -> env.engine.completeDocument(Env.T1, d.getId(), "alice"));
        assertEquals(WorkflowState.DRAFT, env.stateOf(d));
    }

    @Test
    void submitOnlyWorksFromDraftEvenThoughSubmitIsValidTwice() {
        Env env = new Env();
        Env.TestDoc d = env.pendingManagerApproval(); // already PENDING_APPROVAL
        assertThrows(InvalidStateTransitionException.class, () -> env.engine.submitDocument(Env.T1, d.getId(), "alice"));
    }

    // ---------------------------------------------------------------- getAvailableActions

    @Test
    void availableActionsReflectStateAndWhoIsAsking() {
        Env env = new Env();
        Env.TestDoc d = env.pendingManagerApproval();

        assertEquals(List.of(WorkflowAction.RETURN_TO_DRAFT),
                env.engine.getAvailableActions(Env.T1, d.getId(), "alice"),
                "creator with no task of their own may only return it to draft");
        assertEquals(List.of(WorkflowAction.APPROVE, WorkflowAction.REJECT, WorkflowAction.RETURN_TO_DRAFT),
                env.engine.getAvailableActions(Env.T1, d.getId(), "bob"));
        assertEquals(List.of(WorkflowAction.APPROVE, WorkflowAction.REJECT, WorkflowAction.RETURN_TO_DRAFT),
                env.engine.getAvailableActions(Env.T1, d.getId(), "dave"), "dave also holds the assigned role");
        assertTrue(env.engine.getAvailableActions(Env.T1, d.getId(), "carol").isEmpty(),
                "carol's role (director) does not match the assigned role");
    }

    @Test
    void draftOnlyOffersSubmitToItsCreator() {
        Env env = new Env();
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "1");
        assertEquals(List.of(WorkflowAction.SUBMIT), env.engine.getAvailableActions(Env.T1, d.getId(), "alice"));
        assertTrue(env.engine.getAvailableActions(Env.T1, d.getId(), "bob").isEmpty());
    }

    // ---------------------------------------------------------------- getApprovalTasks

    @Test
    void getApprovalTasksReturnsOnlyWhatThisUserMayAction() {
        Env env = new Env();
        Env.TestDoc d = env.pendingManagerApproval();
        assertEquals(1, env.engine.getApprovalTasks(Env.T1, "bob").size());
        assertEquals(1, env.engine.getApprovalTasks(Env.T1, "dave").size(), "dave also holds the assigned role");
        assertTrue(env.engine.getApprovalTasks(Env.T1, "carol").isEmpty(), "carol's role does not match");
        assertTrue(env.engine.getApprovalTasks(Env.T1, "alice").isEmpty(), "creator must not see their own pending task");
    }

    @Test
    void getApprovalTasksMatchesByRoleOrDepartment() {
        Env env = new Env();
        env.define(Env.T1, "order", RuleDefinition.department("sales", "finance"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "1"); // alice is in "sales"
        env.engine.submitDocument(Env.T1, d.getId(), "alice");

        assertEquals(1, env.engine.getApprovalTasks(Env.T1, "fin").size(), "fin is in the finance department");
        assertTrue(env.engine.getApprovalTasks(Env.T1, "bob").isEmpty());
    }

    // ---------------------------------------------------------------- events fire only after commit

    @Test
    void aFailedTransactionPublishesNoEvents() {
        Env env = new Env(false, new com.holonplatform.workflow.api.TransactionRunner() {
            @Override
            public <R> R execute(java.util.function.Supplier<R> work) {
                work.get();
                throw new RuntimeException("simulated commit failure");
            }
        });
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "1");
        assertThrows(RuntimeException.class, () -> env.engine.submitDocument(Env.T1, d.getId(), "alice"));
        assertTrue(env.recorder.events.isEmpty(), "events must not be published when the transaction did not commit");
    }

    @Test
    void aBrokenEventListenerDoesNotBreakTheOperationOrLaterListeners() {
        Env env = new Env();
        java.util.List<String> secondListenerSaw = new java.util.ArrayList<>();
        env.engine.registerListener(e -> { throw new RuntimeException("boom"); });
        env.engine.registerListener(e -> secondListenerSaw.add(e.getClass().getSimpleName()));

        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "1");
        env.define(Env.T1, "order", RuleDefinition.amount("10000", "manager"));
        assertDoesNotThrow(() -> env.engine.submitDocument(Env.T1, d.getId(), "alice"));
        assertEquals(WorkflowState.APPROVED, env.stateOf(d));
        assertFalse(secondListenerSaw.isEmpty(), "a listener after a broken one must still run");
    }

    // ---------------------------------------------------------------- escalation

    @Test
    void overdueTaskIsEscalatedToTheConfiguredRoleAndOriginalIsMarkedEscalated() {
        Env env = new Env();
        env.define(Env.T1, "order", RuleDefinition.role("order", "manager").withEscalation(1, "director"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        env.recorder.events.clear();

        assertEquals(List.of(), env.engine.escalateOverdueTasks(Env.T1), "not due yet");
        env.clock.advance(Duration.ofDays(1).plusMinutes(1));

        assertEquals(1, env.engine.escalateOverdueTasks(Env.T1).size());
        assertEquals(1, env.tasksOf(d, ApprovalTask.Status.ESCALATED).size());
        List<ApprovalTask> pending = env.tasksOf(d, ApprovalTask.Status.PENDING);
        assertEquals(1, pending.size());
        assertEquals("director", pending.get(0).getAssignedRole());
        assertEquals(List.of("ApprovalEscalatedEvent"), env.recorder.names());

        assertThrows(UnauthorizedException.class, () -> env.engine.approveDocument(Env.T1, d.getId(), "bob", null),
                "bob's original task is no longer active");
        env.engine.approveDocument(Env.T1, d.getId(), "carol", null);
        assertEquals(WorkflowState.APPROVED, env.stateOf(d));
    }

    @Test
    void escalationRunsOnceAndDoesNotReEscalateTheReplacementTask() {
        Env env = new Env();
        env.define(Env.T1, "order", RuleDefinition.role("order", "manager").withEscalation(1, "director"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        env.clock.advance(Duration.ofDays(30));

        env.engine.escalateOverdueTasks(Env.T1);
        assertEquals(List.of(), env.engine.escalateOverdueTasks(Env.T1),
                "the escalated-to task has no due date, so it cannot re-escalate");
    }

    @Test
    void taskWithoutAnEscalationRoleIsNeverEscalated() {
        Env env = new Env();
        Env.TestDoc d = env.pendingManagerApproval(); // AmountBasedRule with no escalation configured
        env.clock.advance(Duration.ofDays(365));
        assertEquals(List.of(), env.engine.escalateOverdueTasks(Env.T1));
        assertEquals(WorkflowState.PENDING_APPROVAL, env.stateOf(d));
    }

    // ---------------------------------------------------------------- history

    @Test
    void historyRecordsEveryTransitionInOrderIncludingPartialApprovals() {
        Env env = new Env();
        env.define(Env.T1, "po", RuleDefinition.role("po", "manager"), RuleDefinition.role("po", "finance"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "po", "1");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        env.engine.approveDocument(Env.T1, d.getId(), "bob", "ok");
        env.engine.approveDocument(Env.T1, d.getId(), "fin", "ok too");

        List<WorkflowTransition> history = env.engine.getWorkflowHistory(Env.T1, d.getId());
        // 0: SUBMIT (DRAFT->SUBMITTED), 1: SUBMIT (SUBMITTED->PENDING_APPROVAL)
        // 2,3: TASK_ASSIGNED for the two pending tasks
        // 4: APPROVAL (bob)
        // 5: OTHER (partial-approval note — the engine logs this so a UI can show "X of N done")
        // 6: APPROVAL (fin, last task) — state still PENDING_APPROVAL
        // 7: APPROVAL (final state transition to APPROVED)
        assertEquals(WorkflowAction.SUBMIT, history.get(0).getAction());
        assertEquals(WorkflowAction.SUBMIT, history.get(1).getAction());
        assertEquals(WorkflowTransition.Category.TASK_ASSIGNED, history.get(2).getCategory());
        assertEquals(WorkflowTransition.Category.TASK_ASSIGNED, history.get(3).getCategory());
        assertEquals(WorkflowAction.APPROVE, history.get(4).getAction());
        assertEquals(WorkflowTransition.Category.APPROVAL, history.get(4).getCategory());
        assertEquals(WorkflowState.PENDING_APPROVAL, history.get(4).getNewState(),
                "partial approval must not change state");
        assertEquals(WorkflowAction.APPROVE, history.get(7).getAction());
        assertEquals(WorkflowTransition.Category.APPROVAL, history.get(7).getCategory());
        assertEquals(WorkflowState.APPROVED, history.get(7).getNewState());
    }
}
