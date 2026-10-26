package com.holonplatform.workflow.core.persistence.memory;

import com.holonplatform.workflow.core.model.ApprovalTask;
import com.holonplatform.workflow.core.model.ApproverIdentity;
import com.holonplatform.workflow.core.persistence.ApprovalTaskRepository;
import com.holonplatform.workflow.exception.UnauthorizedException;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/** Thread-safe in-memory {@link ApprovalTaskRepository}; stores and returns copies, like a database would. */
public class InMemoryApprovalTaskRepository implements ApprovalTaskRepository {

    private final Map<String, ApprovalTask> store = new ConcurrentHashMap<>();

    @Override
    public ApprovalTask save(ApprovalTask task) {
        if (task.getTenantId() == null || task.getId() == null) {
            throw new IllegalArgumentException("task.tenantId and task.id must be set");
        }
        ApprovalTask existing = store.get(task.getId());
        if (existing != null && !existing.getTenantId().equals(task.getTenantId())) {
            throw new UnauthorizedException("Task " + task.getId() + " belongs to another tenant");
        }
        store.put(task.getId(), task.copy());
        return task;
    }

    @Override
    public Optional<ApprovalTask> findById(String tenantId, String taskId) {
        return Optional.ofNullable(store.get(taskId)).filter(t -> t.getTenantId().equals(tenantId)).map(ApprovalTask::copy);
    }

    @Override
    public List<ApprovalTask> findByDocumentId(String tenantId, String documentId) {
        return tenantTasks(tenantId).filter(t -> t.getDocumentId().equals(documentId)).map(ApprovalTask::copy).toList();
    }

    @Override
    public List<ApprovalTask> findPendingTasks(String tenantId, ApproverIdentity identity) {
        return tenantTasks(tenantId)
                .filter(t -> t.getStatus() == ApprovalTask.Status.PENDING && identity.isEligibleFor(t))
                .map(ApprovalTask::copy).toList();
    }

    @Override
    public List<ApprovalTask> findOverdue(String tenantId, LocalDateTime now) {
        return tenantTasks(tenantId)
                .filter(t -> t.getStatus() == ApprovalTask.Status.PENDING && t.getEscalateToRole() != null
                        && t.getDueAt() != null && !t.getDueAt().isAfter(now))
                .map(ApprovalTask::copy).toList();
    }

    @Override
    public void delete(String tenantId, String taskId) {
        findById(tenantId, taskId).ifPresent(t -> store.remove(taskId));
    }

    private Stream<ApprovalTask> tenantTasks(String tenantId) {
        return store.values().stream().filter(t -> t.getTenantId().equals(tenantId))
                .sorted(Comparator.comparing(ApprovalTask::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ApprovalTask::getId));
    }
}
