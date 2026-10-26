package com.holonplatform.workflow.core.engine;

import com.holonplatform.workflow.api.ApproverDirectory;
import com.holonplatform.workflow.api.AuthorizationPolicy;
import com.holonplatform.workflow.api.IdempotencyStore;
import com.holonplatform.workflow.api.TransactionRunner;
import com.holonplatform.workflow.api.WorkflowCallback;
import com.holonplatform.workflow.api.WorkflowEngine;
import com.holonplatform.workflow.api.WorkflowStateTransition;
import com.holonplatform.workflow.core.model.ApprovalStage;
import com.holonplatform.workflow.core.model.ApprovalTask;
import com.holonplatform.workflow.core.model.ApproverIdentity;
import com.holonplatform.workflow.core.model.RuleDefinition;
import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowContext;
import com.holonplatform.workflow.core.model.WorkflowDefinition;
import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.core.model.WorkflowTransition;
import com.holonplatform.workflow.core.persistence.ApprovalTaskRepository;
import com.holonplatform.workflow.core.persistence.WorkflowDefinitionRepository;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import com.holonplatform.workflow.core.persistence.WorkflowTransitionRepository;
import com.holonplatform.workflow.core.rule.RuleFactory;
import com.holonplatform.workflow.event.*;
import com.holonplatform.workflow.exception.DocumentNotFoundException;
import com.holonplatform.workflow.exception.InvalidStateTransitionException;
import com.holonplatform.workflow.exception.UnauthorizedException;
import com.holonplatform.workflow.exception.WorkflowDefinitionException;
import com.holonplatform.workflow.util.WorkflowUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Default, framework-agnostic {@link WorkflowEngine}.
 * <p>
 * How an operation runs: (1) everything that can fail for business reasons
 * (state, authorization, rule/definition resolution) is checked before
 * anything is changed; (2) the changes are made inside the
 * {@link TransactionRunner}; (3) events are published only after that
 * transaction has committed. Obtain an instance via {@link #builder}.
 * <p>
 * Approval semantics: every rule in a stage that matches a document
 * contributes one or more tasks, and <em>all</em> tasks of the current
 * stage must be approved before the document advances to the next stage.
 * One rejection rejects the document and cancels the remaining tasks of
 * every stage. A document whose only stage has no matching rule is
 * auto-approved by the engine rather than stalling forever.
 * <p>
 * Authorization: every mutating operation delegates the "who may do this"
 * question to an {@link AuthorizationPolicy}. The default policy is
 * safe-by-default ({@code completeDocument} is creator-only unless
 * explicitly opted in); apps with different rules supply their own policy.
 */
public class DefaultWorkflowEngine<T extends WorkflowDocument> implements WorkflowEngine {

    private static final String SYSTEM = "system";

    private final WorkflowRepository<T> documents;
    private final ApprovalTaskRepository tasks;
    private final WorkflowDefinitionRepository definitions;
    private final WorkflowStateTransition stateTransition;
    private final WorkflowExecutor executor;
    private final ApprovalResolver resolver;
    private final RuleFactory ruleFactory;
    private final ApproverDirectory directory;
    private final WorkflowEventPublisher publisher;
    private final TransactionRunner tx;
    private final Clock clock;
    private final boolean allowSelfApproval;
    private final AuthorizationPolicy authorizationPolicy;
    private final WorkflowTransitionRepository transitions;
    private final Class<T> documentType;
    private final IdempotencyStore idempotency;

    private DefaultWorkflowEngine(Builder<T> b) {
        this.documents = b.documents;
        this.tasks = b.tasks;
        this.definitions = b.definitions;
        this.stateTransition = b.stateTransition;
        this.directory = b.directory;
        this.ruleFactory = b.ruleFactory;
        this.publisher = b.publisher;
        this.tx = b.tx;
        this.clock = b.clock;
        this.allowSelfApproval = b.allowSelfApproval;
        this.transitions = b.transitions;
        this.documentType = b.documentType;
        this.idempotency = b.idempotency != null
                ? b.idempotency
                : new com.holonplatform.workflow.core.persistence.memory.InMemoryIdempotencyStore(b.clock);
        this.authorizationPolicy = b.authorizationPolicy != null
                ? b.authorizationPolicy
                : DefaultAuthorizationPolicy.fromEngineConfig(b.allowSelfApproval, b.allowCompleteFromAnyone);
        this.executor = new WorkflowExecutor(b.stateTransition, b.transitions, b.clock);
        this.resolver = new ApprovalResolver(b.definitions, b.ruleFactory, b.directory, b.defaultTimeoutDays);
    }

    public static <T extends WorkflowDocument> Builder<T> builder(WorkflowRepository<T> documents,
                                                                   WorkflowTransitionRepository transitions,
                                                                   ApprovalTaskRepository tasks,
                                                                   WorkflowDefinitionRepository definitions) {
        return new Builder<>(documents, transitions, tasks, definitions);
    }

    public static final class Builder<T extends WorkflowDocument> {
        private final WorkflowRepository<T> documents;
        private final WorkflowTransitionRepository transitions;
        private final ApprovalTaskRepository tasks;
        private final WorkflowDefinitionRepository definitions;
        private final Class<T> documentType;
        private WorkflowStateTransition stateTransition = new StateTransitionValidator();
        private WorkflowEventPublisher publisher = new WorkflowEventPublisher();
        private ApproverDirectory directory = ApproverDirectory.none();
        private RuleFactory ruleFactory = new RuleFactory();
        private TransactionRunner tx = TransactionRunner.NONE;
        private Clock clock = Clock.systemDefaultZone();
        private boolean allowSelfApproval = false;
        private boolean allowCompleteFromAnyone = false;
        private int defaultTimeoutDays = 2;
        private AuthorizationPolicy authorizationPolicy = null;
        private IdempotencyStore idempotency = null;

        private Builder(WorkflowRepository<T> documents, WorkflowTransitionRepository transitions,
                         ApprovalTaskRepository tasks, WorkflowDefinitionRepository definitions) {
            this.documents = Objects.requireNonNull(documents);
            this.transitions = Objects.requireNonNull(transitions);
            this.tasks = Objects.requireNonNull(tasks);
            this.definitions = Objects.requireNonNull(definitions);
            this.documentType = documents.entityType();
        }

        public Builder<T> stateTransition(WorkflowStateTransition v) { this.stateTransition = Objects.requireNonNull(v); return this; }
        public Builder<T> eventPublisher(WorkflowEventPublisher v) { this.publisher = Objects.requireNonNull(v); return this; }
        public Builder<T> approverDirectory(ApproverDirectory v) { this.directory = Objects.requireNonNull(v); return this; }
        public Builder<T> ruleFactory(RuleFactory v) { this.ruleFactory = Objects.requireNonNull(v); return this; }
        public Builder<T> transactionRunner(TransactionRunner v) { this.tx = Objects.requireNonNull(v); return this; }
        public Builder<T> clock(Clock v) { this.clock = Objects.requireNonNull(v); return this; }

        public Builder<T> allowSelfApproval(boolean v) { this.allowSelfApproval = v; return this; }
        public Builder<T> allowCompleteFromAnyone(boolean v) { this.allowCompleteFromAnyone = v; return this; }

        public Builder<T> defaultApprovalTimeoutDays(int v) {
            if (v <= 0) {
                throw new IllegalArgumentException("defaultApprovalTimeoutDays must be positive, was " + v);
            }
            this.defaultTimeoutDays = v;
            return this;
        }

        public Builder<T> authorizationPolicy(AuthorizationPolicy v) {
            this.authorizationPolicy = Objects.requireNonNull(v);
            return this;
        }

        public Builder<T> idempotencyStore(IdempotencyStore v) {
            this.idempotency = Objects.requireNonNull(v);
            return this;
        }

        public DefaultWorkflowEngine<T> build() {
            return new DefaultWorkflowEngine<>(this);
        }
    }

    public void registerCallback(WorkflowCallback callback) {
        publisher.registerCallback(callback);
    }

    public void registerListener(WorkflowEventListener listener) {
        publisher.registerListener(listener);
    }

    /** The concrete document class this engine was built for. Used by the Spring Boot starter. */
    public Class<T> documentType() {
        return documentType;
    }

    // ------------------------------------------------------------------ operations

    @Override
    public void submitDocument(String tenantId, String documentId, String userId) {
        submitDocument(tenantId, documentId, userId, null);
    }

    @Override
    public void submitDocument(String tenantId, String documentId, String userId, String idempotencyKey) {
        requireIds(tenantId, documentId, userId);
        if (idempotencyKey != null) {
            IdempotencyStore.Result prior = idempotency.reserve(tenantId, idempotencyKey);
            if (prior.alreadyUsed()) return;
        }
        WorkflowState finalState = transactWithResult(events -> {
            T doc = require(tenantId, documentId);
            WorkflowContext ctx = contextFor(doc, userId);
            assertValid(doc, WorkflowAction.SUBMIT, ctx);
            authorize(WorkflowAction.SUBMIT, doc, userId);

            WorkflowDefinition definition = resolver.requireDefinition(doc);
            List<ApprovalResolver.TaskSpec> plan = planForCurrentStage(doc, definition);

            // Pin the definition version on first submit so the document
            // keeps using these exact stages even if the definition is
            // republished before the document finishes.
            if (doc.getPinnedDefinitionVersion() == null) {
                doc.setPinnedDefinitionVersion(definition.getVersion());
            }

            LocalDateTime now = now();
            executor.execute(doc, WorkflowAction.SUBMIT, ctx, null,
                    WorkflowTransition.Category.SUBMISSION, null, null, null);          // DRAFT -> SUBMITTED
            doc.setSubmittedAt(now);
            documents.save(doc);
            events.add(new DocumentSubmittedEvent(doc, userId, null,
                    WorkflowState.DRAFT, WorkflowState.SUBMITTED, now));

            executor.execute(doc, WorkflowAction.SUBMIT, ctx, null,
                    WorkflowTransition.Category.SUBMISSION, null, null, null);          // SUBMITTED -> PENDING_APPROVAL
            documents.save(doc);

            if (plan.isEmpty() && !definition.isApprovalRequired()) {
                autoApprove(doc, now, events);
                return doc.getState();
            }
            if (plan.isEmpty()) {
                // Stage matched no rules; advance past it (or auto-approve if this is the only stage).
                if (advancePastEmptyStage(doc, definition, ctx, userId, now, events)) {
                    return doc.getState();
                }
                autoApprove(doc, now, events);
                return doc.getState();
            }
            for (ApprovalResolver.TaskSpec spec : plan) {
                ApprovalTask task = newTask(doc, spec, now);
                tasks.save(task);
                events.add(new ApprovalCreatedEvent(doc, userId, WorkflowState.SUBMITTED,
                        WorkflowState.PENDING_APPROVAL, task.getAssignedTo(), task.getAssignedRole(),
                        task.getAssignedDepartment(), now));
                executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                        WorkflowAction.APPROVE, SYSTEM,
                        "Task assigned to role '" + task.getAssignedRole() + "' (rule " + task.getRuleName() + ")",
                        WorkflowTransition.Category.TASK_ASSIGNED, task.getId(),
                        doc.getCurrentStage(), null);
            }
            return doc.getState();
        });
        if (idempotencyKey != null) {
            idempotency.record(tenantId, idempotencyKey, documentId,
                    WorkflowAction.SUBMIT.name(), finalState.name());
        }
    }

    @Override
    public void approveDocument(String tenantId, String documentId, String userId, String comment) {
        approveDocument(tenantId, documentId, userId, comment, null);
    }

    @Override
    public void approveDocument(String tenantId, String documentId, String userId, String comment, String idempotencyKey) {
        requireIds(tenantId, documentId, userId);
        if (idempotencyKey != null) {
            IdempotencyStore.Result prior = idempotency.reserve(tenantId, idempotencyKey);
            if (prior.alreadyUsed()) return;
        }
        WorkflowState finalState = transactWithResult(events -> {
            T doc = require(tenantId, documentId);
            WorkflowContext ctx = contextFor(doc, userId);
            assertValid(doc, WorkflowAction.APPROVE, ctx);
            List<ApprovalTask> mine = eligiblePendingInCurrentStage(doc, userId);
            authorize(WorkflowAction.APPROVE, doc, userId, mine);

            LocalDateTime now = now();
            int pendingBefore = pendingTasksInCurrentStage(doc).size();
            for (ApprovalTask t : mine) {
                resolve(t, ApprovalTask.Status.APPROVED, userId, comment, now);
                tasks.save(t);
                executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                        WorkflowAction.APPROVE, userId,
                        comment == null || comment.isBlank() ? "Approved" : comment,
                        WorkflowTransition.Category.APPROVAL, t.getId(),
                        doc.getCurrentStage(), null);
            }
            int outstanding = pendingBefore - mine.size();
            if (outstanding > 0) {
                executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                        WorkflowAction.APPROVE, userId,
                        "Partial approval, " + outstanding + " approval(s) outstanding in stage "
                                + doc.getCurrentStage()
                                + (comment == null || comment.isBlank() ? "" : ": " + comment));
                return doc.getState();
            }
            // All tasks of the current stage approved — advance or close.
            WorkflowDefinition definition = resolver.requireDefinition(doc);
            ApprovalStage nextStage = nextStageAfter(doc.getCurrentStage(), definition);
            if (nextStage == null) {
                // Last stage — close the document.
                String fromStage = doc.getCurrentStage();
                WorkflowState previous = executor.execute(doc, WorkflowAction.APPROVE, ctx, comment,
                        WorkflowTransition.Category.APPROVAL, null, fromStage, null);
                doc.setApprovedAt(now);
                doc.setCurrentStage(null);
                documents.save(doc);
                events.add(new DocumentApprovedEvent(doc, userId, comment, previous, doc.getState(), now));
            } else {
                // Advance to the next stage.
                String fromStage = doc.getCurrentStage();
                doc.setCurrentStage(nextStage.getName());
                List<ApprovalResolver.TaskSpec> plan = planForStage(doc, nextStage, ctx);
                if (plan.isEmpty()) {
                    // Next stage matched no rules either; recurse until a stage with tasks or last reached.
                    if (advanceThroughEmptyStages(doc, definition, ctx, userId, now, events, comment)) {
                        return doc.getState();
                    }
                    // No more stages with tasks — close the document.
                    WorkflowState previous = executor.execute(doc, WorkflowAction.APPROVE, ctx, comment,
                            WorkflowTransition.Category.APPROVAL, null, fromStage, null);
                    doc.setApprovedAt(now);
                    doc.setCurrentStage(null);
                    documents.save(doc);
                    events.add(new DocumentApprovedEvent(doc, userId, comment, previous, doc.getState(), now));
                    return doc.getState();
                }
                documents.save(doc);
                events.add(new StageAdvancedEvent(doc, userId, fromStage, nextStage.getName(), now));
                executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                        WorkflowAction.APPROVE, SYSTEM,
                        "Advanced to stage '" + nextStage.getName() + "'",
                        WorkflowTransition.Category.STAGE_ADVANCE, null, fromStage, nextStage.getName());
                for (ApprovalResolver.TaskSpec spec : plan) {
                    ApprovalTask task = newTask(doc, spec, now);
                    tasks.save(task);
                    events.add(new ApprovalCreatedEvent(doc, userId,
                            WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                            task.getAssignedTo(), task.getAssignedRole(),
                            task.getAssignedDepartment(), now));
                    executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                            WorkflowAction.APPROVE, SYSTEM,
                            "Task assigned to role '" + task.getAssignedRole() + "' (rule " + task.getRuleName() + ")",
                            WorkflowTransition.Category.TASK_ASSIGNED, task.getId(),
                            nextStage.getName(), null);
                }
            }
            return doc.getState();
        });
        if (idempotencyKey != null) {
            idempotency.record(tenantId, idempotencyKey, documentId,
                    WorkflowAction.APPROVE.name(), finalState.name());
        }
    }

    @Override
    public void rejectDocument(String tenantId, String documentId, String userId, String reason) {
        rejectDocument(tenantId, documentId, userId, reason, null);
    }

    @Override
    public void rejectDocument(String tenantId, String documentId, String userId, String reason, String idempotencyKey) {
        requireIds(tenantId, documentId, userId);
        WorkflowUtils.requireNonBlank(reason, "reason");
        if (idempotencyKey != null) {
            IdempotencyStore.Result prior = idempotency.reserve(tenantId, idempotencyKey);
            if (prior.alreadyUsed()) return;
        }
        WorkflowState finalState = transactWithResult(events -> {
            T doc = require(tenantId, documentId);
            WorkflowContext ctx = contextFor(doc, userId);
            assertValid(doc, WorkflowAction.REJECT, ctx);
            List<ApprovalTask> mine = eligiblePendingInCurrentStage(doc, userId);
            authorize(WorkflowAction.REJECT, doc, userId, mine);

            LocalDateTime now = now();
            for (ApprovalTask t : mine) {
                resolve(t, ApprovalTask.Status.REJECTED, userId, reason, now);
                tasks.save(t);
                executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                        WorkflowAction.REJECT, userId, reason,
                        WorkflowTransition.Category.APPROVAL, t.getId(),
                        doc.getCurrentStage(), null);
            }
            // Cancel every remaining PENDING task — they belong to the current stage
            // (all of which is being rejected) and to no future stage (we don't pre-create them).
            cancelPending(doc, userId, "Cancelled: document rejected by " + userId, now,
                    WorkflowTransition.Category.TASK_CANCELLED);

            String fromStage = doc.getCurrentStage();
            WorkflowState previous = executor.execute(doc, WorkflowAction.REJECT, ctx, reason,
                    WorkflowTransition.Category.SUBMISSION, null, fromStage, null);
            doc.setCurrentStage(null);
            documents.save(doc);
            events.add(new DocumentRejectedEvent(doc, userId, reason, previous, doc.getState(), now));
            return doc.getState();
        });
        if (idempotencyKey != null) {
            idempotency.record(tenantId, idempotencyKey, documentId,
                    WorkflowAction.REJECT.name(), finalState.name());
        }
    }

    @Override
    public void returnToDraft(String tenantId, String documentId, String userId, String reason) {
        returnToDraft(tenantId, documentId, userId, reason, null);
    }

    @Override
    public void returnToDraft(String tenantId, String documentId, String userId, String reason, String idempotencyKey) {
        requireIds(tenantId, documentId, userId);
        WorkflowUtils.requireNonBlank(reason, "reason");
        if (idempotencyKey != null) {
            IdempotencyStore.Result prior = idempotency.reserve(tenantId, idempotencyKey);
            if (prior.alreadyUsed()) return;
        }
        WorkflowState finalState = transactWithResult(events -> {
            T doc = require(tenantId, documentId);
            WorkflowContext ctx = contextFor(doc, userId);
            assertValid(doc, WorkflowAction.RETURN_TO_DRAFT, ctx);
            List<ApprovalTask> mine = doc.getState() == WorkflowState.PENDING_APPROVAL
                    ? eligiblePendingInCurrentStage(doc, userId)
                    : List.of();
            authorize(WorkflowAction.RETURN_TO_DRAFT, doc, userId, mine);

            LocalDateTime now = now();
            cancelPending(doc, userId, "Cancelled: document returned to draft by " + userId, now,
                    WorkflowTransition.Category.TASK_CANCELLED);
            String fromStage = doc.getCurrentStage();
            WorkflowState previous = executor.execute(doc, WorkflowAction.RETURN_TO_DRAFT, ctx, reason,
                    WorkflowTransition.Category.SUBMISSION, null, fromStage, null);
            doc.setSubmittedAt(null);
            doc.setApprovedAt(null);
            doc.setCurrentStage(null);
            documents.save(doc);
            events.add(new DocumentReturnedEvent(doc, userId, reason, previous, doc.getState(), now));
            return doc.getState();
        });
        if (idempotencyKey != null) {
            idempotency.record(tenantId, idempotencyKey, documentId,
                    WorkflowAction.RETURN_TO_DRAFT.name(), finalState.name());
        }
    }

    @Override
    public void resubmitRejectedDocument(String tenantId, String documentId, String userId) {
        resubmitRejectedDocument(tenantId, documentId, userId, null);
    }

    @Override
    public void resubmitRejectedDocument(String tenantId, String documentId, String userId, String idempotencyKey) {
        requireIds(tenantId, documentId, userId);
        if (idempotencyKey != null) {
            IdempotencyStore.Result prior = idempotency.reserve(tenantId, idempotencyKey);
            if (prior.alreadyUsed()) return;
        }
        WorkflowState finalState = transactWithResult(events -> {
            T doc = require(tenantId, documentId);
            WorkflowContext ctx = contextFor(doc, userId);
            assertValid(doc, WorkflowAction.RESUBMIT, ctx);
            authorize(WorkflowAction.RESUBMIT, doc, userId);

            LocalDateTime now = now();
            String fromStage = doc.getCurrentStage();
            WorkflowState previous = executor.execute(doc, WorkflowAction.RESUBMIT, ctx, null,
                    WorkflowTransition.Category.SUBMISSION, null, fromStage, null);
            doc.setSubmittedAt(null);
            doc.setApprovedAt(null);
            doc.setCurrentStage(null);
            documents.save(doc);
            events.add(new DocumentResubmittedEvent(doc, userId, null, previous, doc.getState(), now));
            return doc.getState();
        });
        if (idempotencyKey != null) {
            idempotency.record(tenantId, idempotencyKey, documentId,
                    WorkflowAction.RESUBMIT.name(), finalState.name());
        }
    }

    @Override
    public void recallDocument(String tenantId, String documentId, String userId, String reason) {
        recallDocument(tenantId, documentId, userId, reason, null);
    }

    @Override
    public void recallDocument(String tenantId, String documentId, String userId, String reason, String idempotencyKey) {
        requireIds(tenantId, documentId, userId);
        WorkflowUtils.requireNonBlank(reason, "reason");
        if (idempotencyKey != null) {
            IdempotencyStore.Result prior = idempotency.reserve(tenantId, idempotencyKey);
            if (prior.alreadyUsed()) return;
        }
        WorkflowState finalState = transactWithResult(events -> {
            T doc = require(tenantId, documentId);
            WorkflowContext ctx = contextFor(doc, userId);
            assertValid(doc, WorkflowAction.RECALL, ctx);
            authorize(WorkflowAction.RECALL, doc, userId);

            String fromStage = doc.getCurrentStage();
            WorkflowState previous = executor.execute(doc, WorkflowAction.RECALL, ctx, reason,
                    WorkflowTransition.Category.SUBMISSION, null, fromStage, null);
            doc.setCurrentStage(null);
            documents.save(doc);
            events.add(new DocumentRecalledEvent(doc, userId, reason, previous, doc.getState(), now()));
            return doc.getState();
        });
        if (idempotencyKey != null) {
            idempotency.record(tenantId, idempotencyKey, documentId,
                    WorkflowAction.RECALL.name(), finalState.name());
        }
    }

    @Override
    public void completeDocument(String tenantId, String documentId, String userId) {
        completeDocument(tenantId, documentId, userId, null);
    }

    @Override
    public void completeDocument(String tenantId, String documentId, String userId, String idempotencyKey) {
        requireIds(tenantId, documentId, userId);
        if (idempotencyKey != null) {
            IdempotencyStore.Result prior = idempotency.reserve(tenantId, idempotencyKey);
            if (prior.alreadyUsed()) return;
        }
        WorkflowState finalState = transactWithResult(events -> {
            T doc = require(tenantId, documentId);
            WorkflowContext ctx = contextFor(doc, userId);
            assertValid(doc, WorkflowAction.COMPLETE, ctx);
            authorize(WorkflowAction.COMPLETE, doc, userId);

            LocalDateTime now = now();
            String fromStage = doc.getCurrentStage();
            WorkflowState previous = executor.execute(doc, WorkflowAction.COMPLETE, ctx, null,
                    WorkflowTransition.Category.COMPLETION, null, fromStage, null);
            doc.setCompletedAt(now);
            documents.save(doc);
            events.add(new DocumentCompletedEvent(doc, userId, null, previous, doc.getState(), now));
            return doc.getState();
        });
        if (idempotencyKey != null) {
            idempotency.record(tenantId, idempotencyKey, documentId,
                    WorkflowAction.COMPLETE.name(), finalState.name());
        }
    }

    // ------------------------------------------------------------------ queries

    @Override
    public boolean canTransition(String tenantId, String documentId, WorkflowAction action) {
        T doc = require(tenantId, documentId);
        return stateTransition.resolveTargetState(doc.getState(), action) != null;
    }

    @Override
    public List<WorkflowAction> getAvailableActions(String tenantId, String documentId, String userId) {
        WorkflowUtils.requireNonBlank(userId, "userId");
        T doc = require(tenantId, documentId);
        ApproverIdentity identity = identityOf(doc.getTenantId(), userId);
        List<ApprovalTask> eligible = doc.getState() == WorkflowState.PENDING_APPROVAL
                ? eligiblePendingInCurrentStage(doc, userId) : List.of();

        List<WorkflowAction> available = new ArrayList<>();
        for (WorkflowAction action : WorkflowAction.values()) {
            if (stateTransition.resolveTargetState(doc.getState(), action) == null) {
                continue;
            }
            try {
                authorizationPolicy.authorize(action, doc, identity, doc.getState(), eligible);
                available.add(action);
            } catch (UnauthorizedException ignored) {
                // user not permitted — leave the action out of the result
            }
        }
        return available;
    }

    @Override
    public List<WorkflowTransition> getWorkflowHistory(String tenantId, String documentId) {
        require(tenantId, documentId);
        return transitions.findByDocumentId(tenantId, documentId);
    }

    @Override
    public List<ApprovalTask> getApprovalTasks(String tenantId, String userId) {
        WorkflowUtils.requireNonBlank(tenantId, "tenantId");
        WorkflowUtils.requireNonBlank(userId, "userId");
        ApproverIdentity identity = identityOf(tenantId, userId);
        // findPendingTasks already scopes to PENDING tasks the identity may action;
        // for a multi-stage doc those will only be the current-stage ones because
        // we never create tasks for future stages ahead of time.
        List<ApprovalTask> pending = tasks.findPendingTasks(tenantId, identity);
        if (allowSelfApproval) {
            return pending;
        }
        return pending.stream()
                .filter(t -> !userId.equals(t.getCreatedBy()))
                .toList();
    }

    @Override
    public void publishWorkflowDefinition(String tenantId, WorkflowDefinition definition) {
        WorkflowUtils.requireNonBlank(tenantId, "tenantId");
        if (!tenantId.equals(definition.getTenantId())) {
            throw new WorkflowDefinitionException(
                    "WorkflowDefinition tenantId does not match the publishing tenant " + tenantId);
        }
        // Validate every stage's rules up front.
        for (ApprovalStage stage : definition.getStages()) {
            resolver.buildRuleSetFor(stage);
        }
        tx.execute(() -> definitions.save(definition));
    }

    @Override
    public List<String> escalateOverdueTasks(String tenantId) {
        WorkflowUtils.requireNonBlank(tenantId, "tenantId");
        List<String> escalated = new ArrayList<>();
        transact(events -> {
            LocalDateTime now = now();
            List<ApprovalTask> overdue = tasks.findOverdue(tenantId, now);
            for (ApprovalTask listed : overdue) {
                ApprovalTask task = tasks.findById(tenantId, listed.getId()).orElse(null);
                if (task == null || task.getStatus() != ApprovalTask.Status.PENDING) {
                    continue;
                }
                T doc = documents.findById(tenantId, task.getDocumentId()).orElse(null);
                if (doc == null || doc.getState() != WorkflowState.PENDING_APPROVAL) {
                    resolve(task, ApprovalTask.Status.CANCELLED, SYSTEM,
                            "Cancelled: document no longer awaiting approval", now);
                    tasks.save(task);
                    executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                            WorkflowAction.APPROVE, SYSTEM,
                            "Cancelled: document no longer awaiting approval",
                            WorkflowTransition.Category.TASK_CANCELLED, task.getId(),
                            doc == null ? null : doc.getCurrentStage(), null);
                    continue;
                }
                String role = task.getEscalateToRole();
                resolve(task, ApprovalTask.Status.ESCALATED, SYSTEM,
                        "Escalated to role " + role + ": not actioned by " + task.getDueAt(), now);
                tasks.save(task);
                executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                        WorkflowAction.APPROVE, SYSTEM,
                        "Escalated to role " + role + " (was due " + task.getDueAt() + ")",
                        WorkflowTransition.Category.ESCALATION, task.getId(),
                        doc.getCurrentStage(), null);

                ApprovalTask replacement = new ApprovalTask();
                replacement.setId(UUID.randomUUID().toString());
                replacement.setTenantId(tenantId);
                replacement.setDocumentId(doc.getId());
                replacement.setRuleName(task.getRuleName());
                replacement.setCreatedBy(doc.getCreatedBy());
                replacement.setAssignedRole(role);
                replacement.setStatus(ApprovalTask.Status.PENDING);
                replacement.setCreatedAt(now);
                // The replacement deliberately has no due date: escalation runs once, never in a loop.
                tasks.save(replacement);
                executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                        WorkflowAction.APPROVE, SYSTEM,
                        "Task escalated to role '" + role + "'",
                        WorkflowTransition.Category.TASK_ASSIGNED, replacement.getId(),
                        doc.getCurrentStage(), null);

                events.add(new ApprovalEscalatedEvent(doc, task.getComment(), role, task.getId(), now));
                escalated.add(task.getId());
            }
        });
        return escalated;
    }

    // ------------------------------------------------------------------ internals

    private void transact(Consumer<List<WorkflowEvent>> work) {
        List<WorkflowEvent> events = new ArrayList<>();
        tx.execute(() -> {
            work.accept(events);
            return null;
        });
        events.forEach(publisher::publish);
    }

    /**
     * Like {@link #transact(Consumer)} but returns a value produced inside the
     * transaction. Used for idempotency: the engine records the resulting
     * document state against the key after a successful commit.
     */
    private <R> R transactWithResult(java.util.function.Function<List<WorkflowEvent>, R> work) {
        List<WorkflowEvent> events = new ArrayList<>();
        R result = tx.execute(() -> work.apply(events));
        events.forEach(publisher::publish);
        return result;
    }

    private T require(String tenantId, String documentId) {
        return documents.findById(tenantId, documentId)
                .orElseThrow(() -> new DocumentNotFoundException(tenantId, documentId));
    }

    private void requireIds(String tenantId, String documentId, String userId) {
        WorkflowUtils.requireNonBlank(tenantId, "tenantId");
        WorkflowUtils.requireNonBlank(documentId, "documentId");
        WorkflowUtils.requireNonBlank(userId, "userId");
    }

    private void assertValid(T doc, WorkflowAction action, WorkflowContext ctx) {
        stateTransition.validate(doc, action, ctx);
        if (action == WorkflowAction.SUBMIT && doc.getState() != WorkflowState.DRAFT) {
            throw new InvalidStateTransitionException(doc.getState(), action);
        }
    }

    private void authorize(WorkflowAction action, T doc, String userId) {
        authorize(action, doc, userId, List.of());
    }

    private void authorize(WorkflowAction action, T doc, String userId, List<ApprovalTask> eligible) {
        authorizationPolicy.authorize(action, doc, identityOf(doc.getTenantId(), userId),
                doc.getState(), eligible);
    }

    private List<ApprovalTask> pendingTasksInCurrentStage(T doc) {
        return tasks.findByDocumentId(doc.getTenantId(), doc.getId()).stream()
                .filter(t -> t.getStatus() == ApprovalTask.Status.PENDING)
                .toList();
    }

    private List<ApprovalTask> eligiblePendingInCurrentStage(T doc, String userId) {
        ApproverIdentity identity = identityOf(doc.getTenantId(), userId);
        return pendingTasksInCurrentStage(doc).stream().filter(identity::isEligibleFor).toList();
    }

    private ApproverIdentity identityOf(String tenantId, String userId) {
        return new ApproverIdentity(userId, directory.rolesOf(tenantId, userId),
                directory.departmentOf(tenantId, userId).orElse(null));
    }

    private WorkflowContext contextFor(T doc, String userId) {
        WorkflowContext ctx = new WorkflowContext(doc.getTenantId(), userId);
        if (doc.getCreatedBy() != null) {
            ctx.withAttribute("requester", doc.getCreatedBy());
            directory.departmentOf(doc.getTenantId(), doc.getCreatedBy())
                    .ifPresent(d -> ctx.withAttribute("department", d));
        }
        return ctx;
    }

    private void cancelPending(T doc, String userId, String comment, LocalDateTime now) {
        cancelPending(doc, userId, comment, now, WorkflowTransition.Category.OTHER);
    }

    private void cancelPending(T doc, String userId, String comment, LocalDateTime now,
                                WorkflowTransition.Category category) {
        for (ApprovalTask t : pendingTasksInCurrentStage(doc)) {
            resolve(t, ApprovalTask.Status.CANCELLED, userId, comment, now);
            tasks.save(t);
            executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                    WorkflowAction.REJECT, userId, comment,
                    category, t.getId(), doc.getCurrentStage(), null);
        }
    }

    private void resolve(ApprovalTask task, ApprovalTask.Status status, String userId, String comment, LocalDateTime now) {
        task.setStatus(status);
        task.setResolvedAt(now);
        task.setResolvedBy(userId);
        task.setComment(comment);
    }

    private ApprovalTask newTask(T doc, ApprovalResolver.TaskSpec spec, LocalDateTime now) {
        ApprovalTask task = new ApprovalTask();
        task.setId(UUID.randomUUID().toString());
        task.setTenantId(doc.getTenantId());
        task.setDocumentId(doc.getId());
        task.setCreatedBy(doc.getCreatedBy());
        task.setRuleName(spec.ruleName());
        task.setAssignedTo(spec.assignedTo());
        task.setAssignedRole(spec.assignedRole());
        task.setAssignedDepartment(spec.assignedDepartment());
        task.setStatus(ApprovalTask.Status.PENDING);
        task.setCreatedAt(now);
        if (spec.timeoutDays() != null) {
            task.setDueAt(now.plusDays(spec.timeoutDays()));
            task.setEscalateToRole(spec.escalateToRole());
        }
        return task;
    }

    private void autoApprove(T doc, LocalDateTime now, List<WorkflowEvent> events) {
        WorkflowContext systemCtx = new WorkflowContext(doc.getTenantId(), SYSTEM);
        String comment = "Auto-approved: no approval required";
        String fromStage = doc.getCurrentStage();
        WorkflowState previous = executor.execute(doc, WorkflowAction.APPROVE, systemCtx, comment,
                WorkflowTransition.Category.COMPLETION, null, fromStage, null);
        doc.setApprovedAt(now);
        doc.setCurrentStage(null);
        documents.save(doc);
        events.add(new DocumentApprovedEvent(doc, SYSTEM, comment, previous, doc.getState(), now));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    // ------------------------------------------------------------------ stage mechanics

    /**
     * Plan the tasks for the current stage of a document. For a freshly
     * submitted document, the current stage is the first stage. For a
     * document mid-chain, it's whatever {@code doc.currentStage} says.
     */
    private List<ApprovalResolver.TaskSpec> planForCurrentStage(T doc, WorkflowDefinition definition) {
        String stageName = doc.getCurrentStage();
        if (stageName == null) {
            ApprovalStage first = definition.getStages().isEmpty() ? null : definition.getStages().get(0);
            if (first == null) return List.of();
            doc.setCurrentStage(first.getName());
            return planForStage(doc, first, contextFor(doc, doc.getCreatedBy()));
        }
        ApprovalStage stage = definition.findStage(stageName);
        if (stage == null) {
            throw new WorkflowDefinitionException(
                    "Document " + doc.getId() + " is in stage '" + stageName
                            + "' but the published definition for " + doc.getDocumentType()
                            + " has no such stage");
        }
        return planForStage(doc, stage, contextFor(doc, doc.getCreatedBy()));
    }

    private List<ApprovalResolver.TaskSpec> planForStage(T doc, ApprovalStage stage, WorkflowContext ctx) {
        return resolver.planFor(stage, doc, ctx);
    }

    private ApprovalStage nextStageAfter(String stageName, WorkflowDefinition definition) {
        if (definition.getStages().isEmpty()) return null;
        for (int i = 0; i < definition.getStages().size() - 1; i++) {
            if (definition.getStages().get(i).getName().equals(stageName)) {
                return definition.getStages().get(i + 1);
            }
        }
        return null;
    }

    /**
     * On submit, if the first stage has no matching rules, advance through
     * any further empty stages and either land on a stage with tasks or
     * auto-approve the document. Returns true if the document was advanced
     * past one or more empty stages; false if nothing to advance through.
     */
    private boolean advancePastEmptyStage(T doc, WorkflowDefinition definition, WorkflowContext ctx,
                                           String userId, LocalDateTime now, List<WorkflowEvent> events) {
        ApprovalStage current = definition.findStage(doc.getCurrentStage());
        if (current == null) return false;
        ApprovalStage next = nextStageAfter(current.getName(), definition);
        while (next != null) {
            List<ApprovalResolver.TaskSpec> plan = planForStage(doc, next, ctx);
            if (!plan.isEmpty()) {
                String fromStage = doc.getCurrentStage();
                doc.setCurrentStage(next.getName());
                documents.save(doc);
                events.add(new StageAdvancedEvent(doc, userId, fromStage, next.getName(), now));
                executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                        WorkflowAction.APPROVE, SYSTEM,
                        "Skipped empty stage '" + fromStage + "'",
                        WorkflowTransition.Category.STAGE_ADVANCE, null, fromStage, next.getName());
                for (ApprovalResolver.TaskSpec spec : plan) {
                    ApprovalTask task = newTask(doc, spec, now);
                    tasks.save(task);
                    events.add(new ApprovalCreatedEvent(doc, userId,
                            WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                            task.getAssignedTo(), task.getAssignedRole(),
                            task.getAssignedDepartment(), now));
                    executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                            WorkflowAction.APPROVE, SYSTEM,
                            "Task assigned to role '" + task.getAssignedRole() + "' (rule " + task.getRuleName() + ")",
                            WorkflowTransition.Category.TASK_ASSIGNED, task.getId(),
                            next.getName(), null);
                }
                return true;
            }
            next = nextStageAfter(next.getName(), definition);
        }
        return false;
    }

    /** After a stage's full approval, if the next stage is empty, skip it; recurse. */
    private boolean advanceThroughEmptyStages(T doc, WorkflowDefinition definition, WorkflowContext ctx,
                                               String userId, LocalDateTime now, List<WorkflowEvent> events,
                                               String lastComment) {
        ApprovalStage next = nextStageAfter(doc.getCurrentStage(), definition);
        while (next != null) {
            List<ApprovalResolver.TaskSpec> plan = planForStage(doc, next, ctx);
            if (!plan.isEmpty()) {
                String fromStage = doc.getCurrentStage();
                doc.setCurrentStage(next.getName());
                documents.save(doc);
                events.add(new StageAdvancedEvent(doc, userId, fromStage, next.getName(), now));
                executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                        WorkflowAction.APPROVE, SYSTEM,
                        "Skipped empty stage '" + fromStage + "'",
                        WorkflowTransition.Category.STAGE_ADVANCE, null, fromStage, next.getName());
                for (ApprovalResolver.TaskSpec spec : plan) {
                    ApprovalTask task = newTask(doc, spec, now);
                    tasks.save(task);
                    events.add(new ApprovalCreatedEvent(doc, userId,
                            WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                            task.getAssignedTo(), task.getAssignedRole(),
                            task.getAssignedDepartment(), now));
                    executor.audit(doc, WorkflowState.PENDING_APPROVAL, WorkflowState.PENDING_APPROVAL,
                            WorkflowAction.APPROVE, SYSTEM,
                            "Task assigned to role '" + task.getAssignedRole() + "' (rule " + task.getRuleName() + ")",
                            WorkflowTransition.Category.TASK_ASSIGNED, task.getId(),
                            next.getName(), null);
                }
                return true;
            }
            next = nextStageAfter(next.getName(), definition);
        }
        return false;
    }
}
