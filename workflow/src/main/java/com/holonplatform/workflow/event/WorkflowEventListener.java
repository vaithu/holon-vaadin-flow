package com.holonplatform.workflow.event;

/**
 * Decoupled listener for workflow events, registered with the
 * {@code WorkflowEventPublisher}. Events are published after the
 * triggering operation's transaction has committed. A listener that throws
 * is logged and skipped; it never affects the operation or other listeners.
 */
public interface WorkflowEventListener {

    void onEvent(WorkflowEvent event);
}
