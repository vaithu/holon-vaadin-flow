package com.holonplatform.workflow.core.engine;

import com.holonplatform.workflow.api.DocumentWorkflow;
import com.holonplatform.workflow.api.WorkflowStateTransition;
import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowContext;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.core.model.WorkflowTransition;
import com.holonplatform.workflow.core.persistence.WorkflowTransitionRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Applies a single validated transition: asks the
 * {@link WorkflowStateTransition} to validate and resolve the target state,
 * mutates the document, and records the audit entry. Persisting the
 * document and publishing events are the caller's job.
 */
public class WorkflowExecutor {

    private final WorkflowStateTransition stateTransition;
    private final WorkflowTransitionRepository transitionRepository;
    private final Clock clock;

    public WorkflowExecutor(WorkflowStateTransition stateTransition,
                             WorkflowTransitionRepository transitionRepository, Clock clock) {
        this.stateTransition = stateTransition;
        this.transitionRepository = transitionRepository;
        this.clock = clock;
    }

    /** Applies {@code action}; returns the state the document was in before. */
    public WorkflowState execute(DocumentWorkflow document, WorkflowAction action,
                                  WorkflowContext context, String comment) {
        stateTransition.validate(document, action, context);
        WorkflowState previous = document.getState();
        WorkflowState target = stateTransition.resolveTargetState(previous, action);
        document.setState(target);
        audit(document, previous, target, action, context.getUserId(), comment);
        return previous;
    }

    /**
     * Variant of {@link #execute} that tags the audit row with a
     * {@link WorkflowTransition.Category} and an optional task id / stage transition.
     * Used by the engine when it knows the audit's purpose (e.g. APPROVAL vs OTHER).
     */
    public WorkflowState execute(DocumentWorkflow document, WorkflowAction action,
                                  WorkflowContext context, String comment,
                                  WorkflowTransition.Category category,
                                  String taskId, String fromStage, String toStage) {
        stateTransition.validate(document, action, context);
        WorkflowState previous = document.getState();
        WorkflowState target = stateTransition.resolveTargetState(previous, action);
        document.setState(target);
        transitionRepository.save(new WorkflowTransition(
                UUID.randomUUID().toString(), document.getTenantId(), document.getId(),
                previous, target, action, context.getUserId(), comment,
                LocalDateTime.now(clock), category, taskId, fromStage, toStage));
        return previous;
    }

    /** Records an audit entry without changing state (e.g. a task creation or escalation). */
    public void audit(DocumentWorkflow document, WorkflowState previous, WorkflowState next,
                       WorkflowAction action, String userId, String comment) {
        audit(document, previous, next, action, userId, comment,
                WorkflowTransition.Category.OTHER, null, null, null);
    }

    /** Records an audit entry with a category and optional context. */
    public void audit(DocumentWorkflow document, WorkflowState previous, WorkflowState next,
                       WorkflowAction action, String userId, String comment,
                       WorkflowTransition.Category category,
                       String taskId, String fromStage, String toStage) {
        transitionRepository.save(new WorkflowTransition(
                UUID.randomUUID().toString(), document.getTenantId(), document.getId(),
                previous, next, action, userId, comment, LocalDateTime.now(clock),
                category, taskId, fromStage, toStage));
    }
}