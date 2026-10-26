package com.holonplatform.workflow.api;

import com.holonplatform.workflow.core.model.ApproverIdentity;
import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.exception.UnauthorizedException;

import java.util.List;

/**
 * Decides who is allowed to perform a given workflow action on a given
 * document. The engine calls this <em>before</em> it touches any state, so a
 * policy that throws leaves the document and its tasks exactly as they were.
 * <p>
 * The default implementation ({@code core.engine.DefaultAuthorizationPolicy})
 * encodes the safe-by-default rules this library ships with: only the
 * creator can submit / resubmit / recall / complete; only a user assigned a
 * pending task (directly, by role, or by department) can approve or reject;
 * the creator cannot approve their own document unless
 * {@code allowSelfApproval(true)} was set on the engine builder; return-to-draft
 * is allowed to either the creator or an assigned approver.
 * <p>
 * Apps with non-default rules (e.g. a finance controller may complete an
 * order without being the creator; an auditor may override a return) provide
 * their own implementation and pass it to
 * {@code DefaultWorkflowEngine.builder(...).authorizationPolicy(...)}.
 * <p>
 * Authorization is separate from state-machine validity. A
 * {@link WorkflowStateTransition} decides "is this action possible from the
 * current state?"; an {@code AuthorizationPolicy} decides "is this user
 * permitted to do it?". The engine calls the state validator first.
 */
public interface AuthorizationPolicy {

    /**
     * @param action     the action the user is attempting
     * @param document   the document it would be applied to (already loaded, tenant-checked)
     * @param identity   the calling user's identity (id, roles, department), as the
     *                   engine resolved it via {@link ApproverDirectory}
     * @param state      the document's current state
     * @param eligibleTasks  pending tasks on this document that {@code identity} may
     *                       action. The policy decides whether having one is enough;
     *                       the engine supplies them so the policy does not have to
     *                       re-query the task repository
     * @throws UnauthorizedException if the action is not permitted for this user/document
     */
    void authorize(WorkflowAction action, WorkflowDocument document, ApproverIdentity identity,
                    WorkflowState state, List<?> eligibleTasks);
}
