package com.holonplatform.workflow.core.engine;

import com.holonplatform.workflow.api.AuthorizationPolicy;
import com.holonplatform.workflow.core.model.ApprovalTask;
import com.holonplatform.workflow.core.model.ApproverIdentity;
import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.exception.UnauthorizedException;

import java.util.List;

/**
 * Default, safe-by-default {@link AuthorizationPolicy}. Every rule is
 * explicit; nothing falls through to "allow". Configure via
 * {@link #builder()}; the engine's {@code builder.authorizationPolicy(...)}
 * accepts the result.
 * <p>
 * Default policy:
 * <ul>
 *   <li>{@link WorkflowAction#SUBMIT} / {@link WorkflowAction#RESUBMIT} —
 *       only the document's creator may perform them.</li>
 *   <li>{@link WorkflowAction#RECALL} — creator only (you cannot recall
 *       someone else's document).</li>
 *   <li>{@link WorkflowAction#APPROVE} / {@link WorkflowAction#REJECT} —
 *       the user must have at least one eligible pending task. The creator
 *       is denied unless {@code allowSelfApproval(true)} was passed to the
 *       engine builder.</li>
 *   <li>{@link WorkflowAction#RETURN_TO_DRAFT} — the creator, OR a user with
 *       an eligible pending task (an approver may send the doc back for
 *       changes).</li>
 *   <li>{@link WorkflowAction#COMPLETE} — the creator only, unless
 *       {@code allowCompleteFromAnyone(true)} is set. Default is deny.</li>
 * </ul>
 */
public final class DefaultAuthorizationPolicy implements AuthorizationPolicy {

    private final boolean allowSelfApproval;
    private final boolean allowCompleteFromAnyone;

    private DefaultAuthorizationPolicy(boolean allowSelfApproval, boolean allowCompleteFromAnyone) {
        this.allowSelfApproval = allowSelfApproval;
        this.allowCompleteFromAnyone = allowCompleteFromAnyone;
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Match the engine's configuration 1:1 so the default builder chain
     * {@code DefaultWorkflowEngine.builder(...).authorizationPolicy(new DefaultAuthorizationPolicy(...))}
     * works without callers having to remember each flag in two places.
     */
    public static DefaultAuthorizationPolicy fromEngineConfig(boolean allowSelfApproval,
                                                                boolean allowCompleteFromAnyone) {
        return new DefaultAuthorizationPolicy(allowSelfApproval, allowCompleteFromAnyone);
    }

    @Override
    public void authorize(WorkflowAction action, WorkflowDocument document, ApproverIdentity identity,
                           WorkflowState state, List<?> eligibleTasks) {
        if (document == null || identity == null) {
            throw new IllegalArgumentException("document and identity are required");
        }
        boolean creator = identity.userId().equals(document.getCreatedBy());
        boolean hasEligibleTask = !eligibleTasks.isEmpty();

        switch (action) {
            case SUBMIT -> require(creator,
                    "Only the creator of document " + document.getId() + " may submit it");
            case RESUBMIT -> require(creator,
                    "Only the creator of document " + document.getId() + " may resubmit it");
            case RECALL -> require(creator,
                    "Only the creator of document " + document.getId() + " may recall it");
            case APPROVE, REJECT -> {
                if (!hasEligibleTask) {
                    throw new UnauthorizedException(
                            "User " + identity.userId() + " has no pending approval task for document "
                                    + document.getId());
                }
                if (!allowSelfApproval && creator) {
                    throw new UnauthorizedException(
                            "The creator of document " + document.getId()
                                    + " cannot approve or reject it (allowSelfApproval is off)");
                }
            }
            case RETURN_TO_DRAFT -> require(creator || hasEligibleTask,
                    "Only the creator or an assigned approver may return document "
                            + document.getId() + " to draft");
            case COMPLETE -> {
                if (!allowCompleteFromAnyone) {
                    require(creator,
                            "Only the creator of document " + document.getId()
                                    + " may complete it (allowCompleteFromAnyone is off)");
                }
            }
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new UnauthorizedException(message);
        }
    }

    /** Ergonomic builder so callers can opt in to less restrictive defaults without subclassing. */
    public static final class Builder {
        private boolean allowSelfApproval = false;
        private boolean allowCompleteFromAnyone = false;

        public Builder allowSelfApproval(boolean v) { this.allowSelfApproval = v; return this; }
        public Builder allowCompleteFromAnyone(boolean v) { this.allowCompleteFromAnyone = v; return this; }
        public DefaultAuthorizationPolicy build() { return new DefaultAuthorizationPolicy(allowSelfApproval, allowCompleteFromAnyone); }
    }

    // Silence "unused import" if ApprovalTask is later needed for richer policies; left in for clarity.
    @SuppressWarnings("unused")
    private static Class<?> taskRef() { return ApprovalTask.class; }
}
