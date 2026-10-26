package com.holonplatform.workflow.core.persistence.datastore;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.workflow.core.model.WorkflowAction;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.core.model.WorkflowTransition;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** Append-only audit row. The identity {@code seq} gives a stable order even when timestamps tie. */
@Entity(name = "workflowtransitionentity")
@Table(name = "wf_transition")
public class WorkflowTransitionEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "seq")
    private Long seq;

    @Column(name = "transition_id", nullable = false, length = 64)
    private String transitionId;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "document_id", nullable = false, length = 64)
    private String documentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_state", nullable = false, length = 30)
    private WorkflowState previousState;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_state", nullable = false, length = 30)
    private WorkflowState newState;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 30)
    private WorkflowAction action;

    @Column(name = "performed_by", nullable = false, length = 200)
    private String performedBy;

    @Column(name = "comment_text", length = 2000)
    private String comment;

    @Column(name = "performed_at", nullable = false)
    private LocalDateTime performedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 30)
    private WorkflowTransition.Category category;

    @Column(name = "task_id", length = 64)
    private String taskId;

    @Column(name = "from_stage", length = 100)
    private String fromStage;

    @Column(name = "to_stage", length = 100)
    private String toStage;

    /** Public no-arg constructor, required by the Holon {@code BeanIntrospector} and by JPA. */
    public WorkflowTransitionEntity() {
    }

    public static WorkflowTransitionEntity from(WorkflowTransition t) {
        WorkflowTransitionEntity e = new WorkflowTransitionEntity();
        e.transitionId = t.getId();
        e.tenantId = t.getTenantId();
        e.documentId = t.getDocumentId();
        e.previousState = t.getPreviousState();
        e.newState = t.getNewState();
        e.action = t.getAction();
        e.performedBy = t.getPerformedBy();
        e.comment = t.getComment();
        e.performedAt = t.getPerformedAt();
        e.category = t.getCategory();
        e.taskId = t.getTaskId();
        e.fromStage = t.getFromStage();
        e.toStage = t.getToStage();
        return e;
    }

    public WorkflowTransition toModel() {
        return new WorkflowTransition(transitionId, tenantId, documentId, previousState, newState,
                action, performedBy, comment, performedAt, category, taskId, fromStage, toStage);
    }

    public Long getSeq() { return seq; }
    public void setSeq(Long seq) { this.seq = seq; }

    public String getTransitionId() { return transitionId; }
    public void setTransitionId(String transitionId) { this.transitionId = transitionId; }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public WorkflowState getPreviousState() { return previousState; }
    public void setPreviousState(WorkflowState previousState) { this.previousState = previousState; }

    public WorkflowState getNewState() { return newState; }
    public void setNewState(WorkflowState newState) { this.newState = newState; }

    public WorkflowAction getAction() { return action; }
    public void setAction(WorkflowAction action) { this.action = action; }

    public String getPerformedBy() { return performedBy; }
    public void setPerformedBy(String performedBy) { this.performedBy = performedBy; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public LocalDateTime getPerformedAt() { return performedAt; }
    public void setPerformedAt(LocalDateTime performedAt) { this.performedAt = performedAt; }

    public WorkflowTransition.Category getCategory() { return category; }
    public void setCategory(WorkflowTransition.Category category) { this.category = category; }

    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }

    public String getFromStage() { return fromStage; }
    public void setFromStage(String fromStage) { this.fromStage = fromStage; }

    public String getToStage() { return toStage; }
    public void setToStage(String toStage) { this.toStage = toStage; }
}
