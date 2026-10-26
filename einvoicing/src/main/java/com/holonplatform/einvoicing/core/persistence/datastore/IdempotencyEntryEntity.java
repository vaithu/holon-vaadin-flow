package com.holonplatform.einvoicing.core.persistence.datastore;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * Looked up by the engine to decide whether a submission call is a
 * duplicate; the {@code (tenant_id, idempotency_key)} UNIQUE constraint
 * provides the atomicity guarantee across processes.
 */
@Entity(name = "idempotencyentryentity")
@Table(name = "einv_idempotency",
        uniqueConstraints = @UniqueConstraint(name = "uq_einv_idempotency_tenant_key",
                columnNames = {"tenant_id", "idempotency_key"}),
        indexes = @Index(name = "ix_einv_idempotency_recorded_at", columnList = "recorded_at"))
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

    @Column(name = "owner_id", nullable = false, length = 64)
    private String ownerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "resulting_status", nullable = false, length = 20)
    private ComplianceStatus resultingStatus;

    @Column(name = "recorded_at", nullable = false)
    private LocalDateTime recordedAt;

    /** Public no-arg constructor, required by the Holon {@code BeanIntrospector} and by JPA. */
    public IdempotencyEntryEntity() {
    }

    public IdempotencyEntryEntity(String tenantId, String idempotencyKey, String ownerId,
            ComplianceStatus resultingStatus, LocalDateTime recordedAt) {
        this.tenantId = tenantId;
        this.idempotencyKey = idempotencyKey;
        this.ownerId = ownerId;
        this.resultingStatus = resultingStatus;
        this.recordedAt = recordedAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }

    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }

    public ComplianceStatus getResultingStatus() { return resultingStatus; }
    public void setResultingStatus(ComplianceStatus resultingStatus) { this.resultingStatus = resultingStatus; }

    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
}
