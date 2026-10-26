package com.holonplatform.workflow.core.engine;

import com.holonplatform.workflow.api.WorkflowCallback;
import com.holonplatform.workflow.event.*;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * In-process publisher: invokes registered {@link WorkflowCallback}s and then
 * {@link WorkflowEventListener}s, in registration order. A handler that
 * throws is logged and skipped — by the time events are published the work
 * is already committed, so one faulty consumer must not make a successful
 * operation look failed or starve the consumers after it.
 */
public class WorkflowEventPublisher {

    private static final System.Logger LOG = System.getLogger(WorkflowEventPublisher.class.getName());

    private final List<WorkflowCallback> callbacks = new CopyOnWriteArrayList<>();
    private final List<WorkflowEventListener> listeners = new CopyOnWriteArrayList<>();

    public void registerCallback(WorkflowCallback callback) {
        callbacks.add(callback);
    }

    public void registerListener(WorkflowEventListener listener) {
        listeners.add(listener);
    }

    public void publish(WorkflowEvent event) {
        for (WorkflowCallback callback : callbacks) {
            guarded(event, () -> dispatchToCallback(callback, event));
        }
        for (WorkflowEventListener listener : listeners) {
            guarded(event, () -> listener.onEvent(event));
        }
    }

    private void guarded(WorkflowEvent event, Runnable handler) {
        try {
            handler.run();
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.ERROR,
                    "Workflow event handler failed for " + event.getClass().getSimpleName()
                            + " on document " + event.getDocumentId() + "; continuing", e);
        }
    }

    private void dispatchToCallback(WorkflowCallback callback, WorkflowEvent event) {
        switch (event) {
            case DocumentSubmittedEvent e -> callback.onDocumentSubmitted(e);
            case ApprovalCreatedEvent e -> callback.onApprovalCreated(e);
            case ApprovalEscalatedEvent e -> callback.onApprovalEscalated(e);
            case DocumentApprovedEvent e -> callback.onDocumentApproved(e);
            case DocumentRejectedEvent e -> callback.onDocumentRejected(e);
            case DocumentReturnedEvent e -> callback.onDocumentReturned(e);
            case DocumentResubmittedEvent e -> callback.onDocumentResubmitted(e);
            case DocumentRecalledEvent e -> callback.onDocumentRecalled(e);
            case DocumentCompletedEvent e -> callback.onDocumentCompleted(e);
            case StageAdvancedEvent e -> callback.onStageAdvanced(e);
            default -> { /* event type without a callback method */ }
        }
    }
}
