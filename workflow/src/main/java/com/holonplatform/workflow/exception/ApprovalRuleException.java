package com.holonplatform.workflow.exception;

/** Thrown when an {@code ApprovalRule} fails to evaluate or is misconfigured. */
public class ApprovalRuleException extends WorkflowException {

    public ApprovalRuleException(String message) {
        super(message);
    }

    public ApprovalRuleException(String message, Throwable cause) {
        super(message, cause);
    }
}
