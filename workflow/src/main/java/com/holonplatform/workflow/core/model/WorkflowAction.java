package com.holonplatform.workflow.core.model;

/**
 * The actions that can be applied to a document. {@code WorkflowEngine}
 * reports the subset currently available to a user via
 * {@code getAvailableActions} and applies any of them through
 * {@code perform}, so callers never have to write a dispatch switch of their
 * own.
 */
public enum WorkflowAction {

    SUBMIT("Submit"),
    APPROVE("Approve"),
    REJECT("Reject"),
    RETURN_TO_DRAFT("Return to draft"),
    RESUBMIT("Resubmit"),
    RECALL("Recall"),
    COMPLETE("Complete");

    private final String displayName;

    WorkflowAction(String displayName) {
        this.displayName = displayName;
    }

    /**
     * A human-readable English label, so simple user interfaces do not need a
     * label mapping of their own. Localized applications should resolve their
     * own messages from {@link #name()} instead.
     */
    public String displayName() {
        return displayName;
    }

    /** Whether the action carries a caller-supplied comment or reason. */
    public boolean acceptsComment() {
        return this == APPROVE || this == REJECT || this == RETURN_TO_DRAFT || this == RECALL;
    }
}
