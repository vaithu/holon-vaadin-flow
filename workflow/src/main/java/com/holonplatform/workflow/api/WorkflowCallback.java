package com.holonplatform.workflow.api;

import com.holonplatform.workflow.event.*;

/**
 * Lifecycle hook an app can register to react to workflow transitions.
 * Callbacks run after the operation's transaction has committed and before
 * the engine call returns; an exception thrown by a callback is logged and
 * swallowed, because the work it reports on is already committed.
 * <p>
 * For decoupled consumers, prefer {@link WorkflowEventListener}.
 */
public interface WorkflowCallback {

    default void onDocumentSubmitted(DocumentSubmittedEvent event) {
    }

    default void onApprovalCreated(ApprovalCreatedEvent event) {
    }

    default void onApprovalEscalated(ApprovalEscalatedEvent event) {
    }

    default void onDocumentApproved(DocumentApprovedEvent event) {
    }

    default void onDocumentRejected(DocumentRejectedEvent event) {
    }

    default void onDocumentReturned(DocumentReturnedEvent event) {
    }

    default void onDocumentResubmitted(DocumentResubmittedEvent event) {
    }

    default void onDocumentRecalled(DocumentRecalledEvent event) {
    }

    default void onDocumentCompleted(DocumentCompletedEvent event) {
    }

    default void onStageAdvanced(StageAdvancedEvent event) {
    }
}
