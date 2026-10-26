package com.holonplatform.workflow.core.persistence.datastore;

import com.holonplatform.core.beans.Identifier;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * One row per (tenant, idempotency key) that has been used by the engine.
 * Looked up by the engine to decide whether a call is a duplicate; the
 * {@code (tenant_id, idempotency_key)} UNIQUE constraint provides the
 * atomicity guarantee across processes.
 */
@Entity(name = "idempotencyentryentity")
@Table(name = "wf_idempotency",
        uniqueConstraints = @UniqueConstraint(name = "uq_wf_idempotency_tenant_key",
                columnNames = {"tenant_id", "idempotency_key"}),
        indexes = @Index(name = "ix_wf_idempotency_recorded_at", columnList = "recorded_at"))
public class IdempotencyEntryEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Identifier
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "idempotency_key", nullable = false, length = 200)
    private String idempotencyKey;

    @Column(name = "document_id", nullable = false, length = 64)
    private String documentId;

    @Column(name = "action", nullable = false, length = 30)
    private String action;

    @Column(name = "resulting_state", nullable = false, length = 30)
    private String resultingState;

    @Column(name = "recorded_at", nullable = false)
    private LocalDateTime recordedAt;

    /** Public no-arg constructor, required by the Holon {@code BeanIntrospector} and by JPA. */
    public IdempotencyEntryEntity() {
    }

    public IdempotencyEntryEntity(String tenantId, String idempotencyKey, String documentId,
                                  String action, String resultingState, LocalDateTime recordedAt) {
        this.tenantId = tenantId;
        this.idempotencyKey = idempotencyKey;
        this.documentId = documentId;
        this.action = action;
        this.resultingState = resultingState;
        this.recordedAt = recordedAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }

    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getResultingState() { return resultingState; }
    public void setResultingState(String resultingState) { this.resultingState = resultingState; }

    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
}
