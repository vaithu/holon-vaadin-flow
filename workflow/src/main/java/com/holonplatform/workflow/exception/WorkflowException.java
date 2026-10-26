package com.holonplatform.workflow.exception;

/** Base, unchecked exception for all workflow-engine failures. */
public class WorkflowException extends RuntimeException {

    public WorkflowException(String message) {
        super(message);
    }

    public WorkflowException(String message, Throwable cause) {
        super(message, cause);
    }
}
