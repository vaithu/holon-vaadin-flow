package com.holonplatform.workflow.core.persistence;

import com.holonplatform.workflow.core.model.ApprovalTask;
import com.holonplatform.workflow.core.model.ApproverIdentity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Persistence contract for approval tasks. Every lookup is tenant-scoped. */
public interface ApprovalTaskRepository {

    ApprovalTask save(ApprovalTask task);

    Optional<ApprovalTask> findById(String tenantId, String taskId);

    List<ApprovalTask> findByDocumentId(String tenantId, String documentId);

    /** PENDING tasks the identity may action: assigned to them, to a role they hold, or to their department. */
    List<ApprovalTask> findPendingTasks(String tenantId, ApproverIdentity identity);

    /** PENDING tasks with an escalation role whose due date is at or before {@code now}. */
    List<ApprovalTask> findOverdue(String tenantId, LocalDateTime now);

    void delete(String tenantId, String taskId);
}
