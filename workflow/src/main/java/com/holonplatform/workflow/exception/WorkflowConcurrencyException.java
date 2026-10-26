package com.holonplatform.workflow.exception;

/**
 * Thrown when another transaction changed the same document or task first
 * (optimistic-lock failure). The caller should reload and retry.
 */
public class WorkflowConcurrencyException extends WorkflowException {

    public WorkflowConcurrencyException(String message, Throwable cause) {
        super(message, cause);
    }
}
