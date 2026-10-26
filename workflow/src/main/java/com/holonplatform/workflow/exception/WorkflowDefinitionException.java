package com.holonplatform.workflow.exception;

/** Thrown when a {@code WorkflowDefinition} is invalid or cannot be resolved for a document type. */
public class WorkflowDefinitionException extends WorkflowException {

    public WorkflowDefinitionException(String message) {
        super(message);
    }
}
