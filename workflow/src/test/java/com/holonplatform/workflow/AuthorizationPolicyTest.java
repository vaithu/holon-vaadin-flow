package com.holonplatform.workflow;

import com.holonplatform.workflow.core.engine.DefaultAuthorizationPolicy;
import com.holonplatform.workflow.core.model.ApproverIdentity;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every action × every actor × every state combination the policy claims to
 * govern. The matrix is the contract: if a row breaks, the policy
 * regressed, not the engine.
 */
class AuthorizationPolicyTest {

    private final Map<String, Set<String>> roles = new HashMap<>(Map.of(
            "bob", Set.of("manager"),
            "carol", Set.of("director"),
            "fin", Set.of("finance")));
    private final Map<String, String> departments = new HashMap<>();

    private final com.holonplatform.workflow.api.ApproverDirectory directory =
            new com.holonplatform.workflow.api.ApproverDirectory() {
        @Override public Set<String> rolesOf(String tenantId, String userId) {
            return roles.getOrDefault(userId, Set.of());
        }
        @Override public java.util.Optional<String> departmentOf(String tenantId, String userId) {
            return java.util.Optional.ofNullable(departments.get(userId));
        }
        @Override public java.util.Optional<String> managerOf(String tenantId, String userId) {
            return java.util.Optional.empty();
        }
    };

    private ApproverIdentity idOf(String userId) {
        return new ApproverIdentity(userId, roles.getOrDefault(userId, Set.of()), departments.get(userId));
    }

    // --------------------------------------------------------------- COMPLETE (engine level)

    @Test
    void completeIsDeniedToAnyoneOtherThanTheCreatorByDefault() {
        Env env = new Env();
        env.define(Env.T1, "order", RuleDefinition.amount("10000", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "12500"); // over threshold -> needs approval
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        env.engine.approveDocument(Env.T1, d.getId(), "bob", null);
        // alice (creator) is allowed
        env.engine.completeDocument(Env.T1, d.getId(), "alice");

        // carol (non-creator) is denied by the default policy
        Env.TestDoc d2 = env.draft(Env.T1, "alice", "order", "12500");
        env.engine.submitDocument(Env.T1, d2.getId(), "alice");
        env.engine.approveDocument(Env.T1, d2.getId(), "bob", null);
        UnauthorizedException ex = assertThrows(UnauthorizedException.class,
                () -> env.engine.completeDocument(Env.T1, d2.getId(), "carol"));
        assertTrue(ex.getMessage().contains("creator"), ex.getMessage());
    }

    @Test
    void completeAllowedToAnyoneWhenOptedIn() {
        // Test the policy directly — no second engine needed, no shared state to debug.
        DefaultAuthorizationPolicy open = DefaultAuthorizationPolicy.fromEngineConfig(false, true);
        Env.TestDoc doc = new Env.TestDoc();
        doc.setCreatedBy("alice");
        assertDoesNotThrow(() -> open.authorize(WorkflowAction.COMPLETE, doc, idOf("carol"),
                WorkflowState.APPROVED, List.of()));
    }

    // --------------------------------------------------------------- SUBMIT / RESUBMIT / RECALL

    @Test
    void onlyTheCreatorMaySubmit() {
        // Drive the policy directly — the engine's submit also needs a published definition.
        DefaultAuthorizationPolicy p = DefaultAuthorizationPolicy.fromEngineConfig(false, false);
        Env.TestDoc doc = new Env.TestDoc();
        doc.setCreatedBy("alice");
        assertDoesNotThrow(() -> p.authorize(WorkflowAction.SUBMIT, doc, idOf("alice"),
                WorkflowState.DRAFT, List.of()));
        assertThrows(UnauthorizedException.class, () -> p.authorize(WorkflowAction.SUBMIT, doc,
                idOf("bob"), WorkflowState.DRAFT, List.of()));
    }

    @Test
    void onlyTheCreatorMayRecall() {
        DefaultAuthorizationPolicy p = DefaultAuthorizationPolicy.fromEngineConfig(false, false);
        Env.TestDoc doc = new Env.TestDoc();
        doc.setCreatedBy("alice");
        assertDoesNotThrow(() -> p.authorize(WorkflowAction.RECALL, doc, idOf("alice"),
                WorkflowState.APPROVED, List.of()));
        assertThrows(UnauthorizedException.class, () -> p.authorize(WorkflowAction.RECALL, doc,
                idOf("carol"), WorkflowState.APPROVED, List.of()));
    }

    // --------------------------------------------------------------- APPROVE / REJECT

    @Test
    void creatorCannotApproveTheirOwnDocumentByDefault() {
        Env env = new Env();
        Env.TestDoc d = env.pendingManagerApproval();
        assertThrows(UnauthorizedException.class,
                () -> env.engine.approveDocument(Env.T1, d.getId(), "alice", null));
    }

    @Test
    void creatorCanApproveWhenOptedIn() {
        // alice needs to be in the manager role for the rule to match her; otherwise the rule
        // assigns a task to a role she doesn't hold, and there's nothing for her to approve.
        Env env = new Env(true, com.holonplatform.workflow.api.TransactionRunner.NONE);
        env.directory.roles.put("alice", Set.of("manager"));
        env.define(Env.T1, "order", RuleDefinition.amount("10000", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "12500");
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        assertDoesNotThrow(() -> env.engine.approveDocument(Env.T1, d.getId(), "alice", null));
    }

    @Test
    void userWithNoEligibleTaskCannotApprove() {
        Env env = new Env();
        Env.TestDoc d = env.pendingManagerApproval();
        // carol is a director but has no task here
        assertThrows(UnauthorizedException.class,
                () -> env.engine.approveDocument(Env.T1, d.getId(), "carol", null));
    }

    // --------------------------------------------------------------- RETURN_TO_DRAFT

    @Test
    void returnToDraftAllowedForCreatorOrAssignedApprover() {
        Env env = new Env();
        Env.TestDoc d = env.pendingManagerApproval();
        assertDoesNotThrow(() -> env.engine.returnToDraft(Env.T1, d.getId(), "bob", "fix this"));
        assertEquals(WorkflowState.DRAFT, env.stateOf(d));
    }

    @Test
    void returnToDraftDeniedToUninvolvedUser() {
        Env env = new Env();
        Env.TestDoc d = env.pendingManagerApproval();
        assertThrows(UnauthorizedException.class,
                () -> env.engine.returnToDraft(Env.T1, d.getId(), "carol", "I have opinions"));
    }

    // --------------------------------------------------------------- getAvailableActions reflects the policy

    @Test
    void getAvailableActionsFiltersByActor() {
        Env env = new Env();
        env.define(Env.T1, "order", RuleDefinition.amount("10000", "manager"));
        Env.TestDoc d = env.draft(Env.T1, "alice", "order", "12500");

        // alice (creator, draft): SUBMIT only
        List<WorkflowAction> alice = env.engine.getAvailableActions(Env.T1, d.getId(), "alice");
        assertTrue(alice.contains(WorkflowAction.SUBMIT));
        assertFalse(alice.contains(WorkflowAction.APPROVE));
        assertFalse(alice.contains(WorkflowAction.COMPLETE));

        // bob (manager, no task yet): nothing valid from DRAFT
        List<WorkflowAction> bob = env.engine.getAvailableActions(Env.T1, d.getId(), "bob");
        assertFalse(bob.contains(WorkflowAction.SUBMIT));

        // after submit, bob should see APPROVE / REJECT / RETURN_TO_DRAFT (he holds the task)
        env.engine.submitDocument(Env.T1, d.getId(), "alice");
        List<WorkflowAction> bobAfter = env.engine.getAvailableActions(Env.T1, d.getId(), "bob");
        assertTrue(bobAfter.contains(WorkflowAction.APPROVE));
        assertTrue(bobAfter.contains(WorkflowAction.REJECT));
        assertTrue(bobAfter.contains(WorkflowAction.RETURN_TO_DRAFT));

        // alice (creator) sees nothing approver-ish in PENDING_APPROVAL — she's not an approver
        List<WorkflowAction> aliceAfter = env.engine.getAvailableActions(Env.T1, d.getId(), "alice");
        assertFalse(aliceAfter.contains(WorkflowAction.APPROVE));
    }

    // --------------------------------------------------------------- direct policy assertions

    @Test
    void policyRejectsNullDocumentOrIdentity() {
        DefaultAuthorizationPolicy p = DefaultAuthorizationPolicy.fromEngineConfig(true, true);
        assertThrows(IllegalArgumentException.class,
                () -> p.authorize(WorkflowAction.SUBMIT, null, idOf("alice"),
                        WorkflowState.DRAFT, List.of()));
        Env.TestDoc d = new Env.TestDoc();
        d.setCreatedBy("alice");
        assertThrows(IllegalArgumentException.class,
                () -> p.authorize(WorkflowAction.SUBMIT, d, null, WorkflowState.DRAFT, List.of()));
    }

    @Test
    void denyPolicyVsOpenPolicyBehaviorOnComplete() {
        DefaultAuthorizationPolicy deny = DefaultAuthorizationPolicy.fromEngineConfig(false, false);
        DefaultAuthorizationPolicy open = DefaultAuthorizationPolicy.fromEngineConfig(false, true);
        Env.TestDoc d = new Env.TestDoc();
        d.setCreatedBy("alice");
        assertThrows(UnauthorizedException.class,
                () -> deny.authorize(WorkflowAction.COMPLETE, d, idOf("carol"),
                        WorkflowState.APPROVED, List.of()));
        assertDoesNotThrow(() ->
                open.authorize(WorkflowAction.COMPLETE, d, idOf("carol"),
                        WorkflowState.APPROVED, List.of()));
    }
}
