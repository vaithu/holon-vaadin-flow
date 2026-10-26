package com.holonplatform.workflow.core.persistence.datastore;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.workflow.core.model.ApprovalTask;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Persistent form of an {@link ApprovalTask}; table {@code wf_approval_task},
 * see {@code db/holon-workflow/wf_tables.sql}.
 *
 * <p>Read and written through the Holon
 * {@link com.holonplatform.core.datastore.beans.BeanDatastoreHelper}: the
 * {@code jakarta.persistence} annotations supply the data path and column
 * mapping (via {@code holon-jpa-bean-processors}), and every attribute has a
 * public getter/setter pair so the Holon {@code BeanIntrospector} can both
 * read and write it.
 */
@Entity(name = "approvaltaskentity")
@Table(name = "wf_approval_task")
public class ApprovalTaskEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Identifier
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "document_id", nullable = false, length = 64)
    private String documentId;

    /**
     * Denormalized: copied from {@code WorkflowDocument.createdBy} at task creation so
     * {@code getApprovalTasks} can filter self-approval in one query.
     */
    @Column(name = "creator_user_id", length = 200)
    private String createdBy;

    @Column(name = "rule_name", length = 200)
    private String ruleName;

    @Column(name = "assigned_to", length = 200)
    private String assignedTo;

    @Column(name = "assigned_role", length = 200)
    private String assignedRole;

    @Column(name = "assigned_department", length = 200)
    private String assignedDepartment;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ApprovalTask.Status status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "due_at")
    private LocalDateTime dueAt;

    @Column(name = "escalate_to_role", length = 200)
    private String escalateToRole;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by", length = 200)
    private String resolvedBy;

    @Column(name = "comment_text", length = 2000)
    private String comment;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Public no-arg constructor, required by the Holon {@code BeanIntrospector} and by JPA. */
    public ApprovalTaskEntity() {
    }

    public static ApprovalTaskEntity from(ApprovalTask t) {
        ApprovalTaskEntity e = new ApprovalTaskEntity();
        e.id = t.getId();
        e.tenantId = t.getTenantId();
        e.documentId = t.getDocumentId();
        e.createdBy = t.getCreatedBy();
        e.ruleName = t.getRuleName();
        e.assignedTo = t.getAssignedTo();
        e.assignedRole = t.getAssignedRole();
        e.assignedDepartment = t.getAssignedDepartment();
        e.status = t.getStatus();
        e.createdAt = t.getCreatedAt();
        e.dueAt = t.getDueAt();
        e.escalateToRole = t.getEscalateToRole();
        e.resolvedAt = t.getResolvedAt();
        e.resolvedBy = t.getResolvedBy();
        e.comment = t.getComment();
        e.version = t.getVersion();
        return e;
    }

    public ApprovalTask toModel() {
        ApprovalTask t = new ApprovalTask();
        t.setId(id);
        t.setTenantId(tenantId);
        t.setDocumentId(documentId);
        t.setCreatedBy(createdBy);
        t.setRuleName(ruleName);
        t.setAssignedTo(assignedTo);
        t.setAssignedRole(assignedRole);
        t.setAssignedDepartment(assignedDepartment);
        t.setStatus(status);
        t.setCreatedAt(createdAt);
        t.setDueAt(dueAt);
        t.setEscalateToRole(escalateToRole);
        t.setResolvedAt(resolvedAt);
        t.setResolvedBy(resolvedBy);
        t.setComment(comment);
        t.setVersion(version);
        return t;
    }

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

    public ApprovalTask.Status getStatus() { return status; }
    public void setStatus(ApprovalTask.Status status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getDueAt() { return dueAt; }
    public void setDueAt(LocalDateTime dueAt) { this.dueAt = dueAt; }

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
}
