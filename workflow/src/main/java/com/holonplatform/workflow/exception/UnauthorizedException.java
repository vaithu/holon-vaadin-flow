package com.holonplatform.workflow.exception;

/**
 * Thrown when a user attempts an action they are not entitled to perform —
 * e.g. approving a task not assigned to them or their role, or acting
 * outside their tenant.
 */
public class UnauthorizedException extends WorkflowException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
