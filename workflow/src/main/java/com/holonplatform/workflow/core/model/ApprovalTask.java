package com.holonplatform.workflow.core.model;

import java.time.LocalDateTime;

/**
 * One unit of required approval. A task is assigned to exactly one of: a
 * specific user, a role, or a department. A document leaves
 * {@code PENDING_APPROVAL} for {@code APPROVED} only when every one of its
 * tasks has been approved.
 */
public final class ApprovalTask {

    public enum Status { PENDING, APPROVED, REJECTED, ESCALATED, CANCELLED }

    private String id;
    private String tenantId;
    private String documentId;
    /** The document's creator, denormalized so {@code getApprovalTasks} can filter self-approval in one query. */
    private String createdBy;
    private String ruleName;
    private String assignedTo;
    private String assignedRole;
    private String assignedDepartment;
    private Status status = Status.PENDING;
    private LocalDateTime createdAt;
    private LocalDateTime dueAt;
    private String escalateToRole;
    private LocalDateTime resolvedAt;
    private String resolvedBy;
    private String comment;
    private long version;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }

    public String getAssignedTo() { return assignedTo; }
    public void setAssignedTo(String assignedTo) { this.assignedTo = assignedTo; }

    public String getAssignedRole() { return assignedRole; }
    public void setAssignedRole(String assignedRole) { this.assignedRole = assignedRole; }

    public String getAssignedDepartment() { return assignedDepartment; }
    public void setAssignedDepartment(String assignedDepartment) { this.assignedDepartment = assignedDepartment; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    /** When set, the task is overdue from this instant on. */
    public LocalDateTime getDueAt() { return dueAt; }
    public void setDueAt(LocalDateTime dueAt) { this.dueAt = dueAt; }

    /** Role that receives a replacement task if this one becomes overdue; null means no escalation. */
    public String getEscalateToRole() { return escalateToRole; }
    public void setEscalateToRole(String escalateToRole) { this.escalateToRole = escalateToRole; }

    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }

    public String getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(String resolvedBy) { this.resolvedBy = resolvedBy; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }

    /** Independent copy, used by in-memory stores so callers cannot mutate stored state by accident. */
    public ApprovalTask copy() {
        ApprovalTask c = new ApprovalTask();
        c.id = id; c.tenantId = tenantId; c.documentId = documentId; c.createdBy = createdBy; c.ruleName = ruleName;
        c.assignedTo = assignedTo; c.assignedRole = assignedRole; c.assignedDepartment = assignedDepartment;
        c.status = status; c.createdAt = createdAt; c.dueAt = dueAt; c.escalateToRole = escalateToRole;
        c.resolvedAt = resolvedAt; c.resolvedBy = resolvedBy; c.comment = comment; c.version = version;
        return c;
    }
}
