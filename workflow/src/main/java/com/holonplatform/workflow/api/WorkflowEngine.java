package com.holonplatform.workflow.api;

import com.holonplatform.workflow.core.model.ApprovalTask;
import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.core.model.WorkflowTransition;

import java.util.List;

/**
 * Primary entry point apps use to drive documents through their workflow.
 * Every operation is tenant-scoped: a document that belongs to another
 * tenant is indistinguishable from one that does not exist.
 * <p>
 * Authorization is delegated to an {@link AuthorizationPolicy}; the default
 * policy is safe-by-default: only the creator may submit, resubmit or
 * recall; only an assigned approver may approve or reject; creators may not
 * approve their own documents (unless explicitly enabled); and only the
 * creator may complete a document (unless explicitly enabled). Apps with
 * different rules supply their own policy via
 * {@code DefaultWorkflowEngine.builder(...).authorizationPolicy(...)}.
 * <p>
 * Mutating methods accept an optional {@code idempotencyKey}. When a key is
 * supplied, the engine records the result of the call against the key; a
 * later call with the same (tenantId, key) is a no-op and returns the
 * cached result. This protects against HTTP retries duplicating work.
 */
public interface WorkflowEngine {

    default void submitDocument(String tenantId, String documentId, String userId) {
        submitDocument(tenantId, documentId, userId, null);
    }

    /**
     * @param idempotencyKey if non-null, the call is treated as idempotent: a
     *                       second call with the same (tenantId, key) returns
     *                       the same outcome without mutating state. Keys are
     *                       scoped to a tenant; pick UUIDs or hash the request.
     */
    void submitDocument(String tenantId, String documentId, String userId, String idempotencyKey);

    default void approveDocument(String tenantId, String documentId, String userId, String comment) {
        approveDocument(tenantId, documentId, userId, comment, null);
    }

    void approveDocument(String tenantId, String documentId, String userId, String comment, String idempotencyKey);

    default void rejectDocument(String tenantId, String documentId, String userId, String reason) {
        rejectDocument(tenantId, documentId, userId, reason, null);
    }

    void rejectDocument(String tenantId, String documentId, String userId, String reason, String idempotencyKey);

    default void returnToDraft(String tenantId, String documentId, String userId, String reason) {
        returnToDraft(tenantId, documentId, userId, reason, null);
    }

    void returnToDraft(String tenantId, String documentId, String userId, String reason, String idempotencyKey);

    /** Moves a REJECTED or RECALLED document back to DRAFT for editing; call {@link #submitDocument} to send it again. */
    default void resubmitRejectedDocument(String tenantId, String documentId, String userId) {
        resubmitRejectedDocument(tenantId, documentId, userId, null);
    }

    void resubmitRejectedDocument(String tenantId, String documentId, String userId, String idempotencyKey);

    default void recallDocument(String tenantId, String documentId, String userId, String reason) {
        recallDocument(tenantId, documentId, userId, reason, null);
    }

    void recallDocument(String tenantId, String documentId, String userId, String reason, String idempotencyKey);

    default void completeDocument(String tenantId, String documentId, String userId) {
        completeDocument(tenantId, documentId, userId, null);
    }

    void completeDocument(String tenantId, String documentId, String userId, String idempotencyKey);

    /** State-only check: is {@code action} valid from the document's current state? */
    boolean canTransition(String tenantId, String documentId, WorkflowAction action);

    /**
     * Applies any {@link WorkflowAction} without the caller having to switch on
     * it — pair it with {@link #getAvailableActions} to drive a user interface
     * that knows nothing about the state machine:
     * <pre>{@code
     * for (WorkflowAction action : engine.getAvailableActions(tenant, id, user)) {
     *     bar.add(new Button(action.displayName(),
     *             e -> engine.perform(tenant, id, user, action, "from UI")));
     * }
     * }</pre>
     *
     * @param comment reason or comment; ignored by actions that do not take one
     *                (see {@link WorkflowAction#acceptsComment()})
     */
    default void perform(String tenantId, String documentId, String userId,
                         WorkflowAction action, String comment) {
        perform(tenantId, documentId, userId, action, comment, null);
    }

    /**
     * Idempotent variant of {@link #perform(String, String, String, WorkflowAction, String)}.
     *
     * @param idempotencyKey if non-null, a second call with the same
     *                       (tenantId, key) returns the same outcome without
     *                       mutating state
     */
    default void perform(String tenantId, String documentId, String userId,
                         WorkflowAction action, String comment, String idempotencyKey) {
        switch (action) {
            case SUBMIT -> submitDocument(tenantId, documentId, userId, idempotencyKey);
            case APPROVE -> approveDocument(tenantId, documentId, userId, comment, idempotencyKey);
            case REJECT -> rejectDocument(tenantId, documentId, userId, comment, idempotencyKey);
            case RETURN_TO_DRAFT -> returnToDraft(tenantId, documentId, userId, comment, idempotencyKey);
            case RESUBMIT -> resubmitRejectedDocument(tenantId, documentId, userId, idempotencyKey);
            case RECALL -> recallDocument(tenantId, documentId, userId, comment, idempotencyKey);
            case COMPLETE -> completeDocument(tenantId, documentId, userId, idempotencyKey);
        }
    }

    /** Actions valid from the current state <em>and</em> permitted for this user. */
    List<WorkflowAction> getAvailableActions(String tenantId, String documentId, String userId);

    List<WorkflowTransition> getWorkflowHistory(String tenantId, String documentId);

    /** Pending approval tasks this user can action (assigned directly, via a role they hold, or via their department). */
    List<ApprovalTask> getApprovalTasks(String tenantId, String userId);

    void publishWorkflowDefinition(String tenantId, WorkflowDefinition definition);

    /**
     * Escalates every pending task of the tenant whose due date has passed
     * and whose rule defined an escalation role. The whole batch runs in one
     * transaction — either every overdue task is escalated and replaced, or
     * none are. Meant to be called by a scheduler in the app (the library
     * does not run threads of its own).
     *
     * @return the original task IDs that were escalated, in the order they
     *         were processed. Empty if nothing was overdue.
     */
    List<String> escalateOverdueTasks(String tenantId);
}
