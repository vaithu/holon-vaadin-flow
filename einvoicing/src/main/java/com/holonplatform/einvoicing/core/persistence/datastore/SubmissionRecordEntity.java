package com.holonplatform.einvoicing.core.persistence.datastore;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.core.model.SubmissionRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Persistent form of a {@link SubmissionRecord}; table
 * {@code einv_submission_record}, see {@code db/holon-einvoicing/einvoicing_tables.sql}.
 * One row per submission attempt, never updated once written.
 *
 * <p>Read and written through the Holon
 * {@link com.holonplatform.core.datastore.beans.BeanDatastoreHelper}: the
 * {@code jakarta.persistence} annotations supply the data path and column
 * mapping, and every attribute has a public getter/setter pair so the Holon
 * {@code BeanIntrospector} can both read and write it.
 */
@Entity(name = "submissionrecordentity")
@Table(name = "einv_submission_record",
        indexes = {
                @Index(name = "ix_einv_submission_tenant_owner", columnList = "tenant_id, owner_kind, owner_id"),
                @Index(name = "ix_einv_submission_tenant_idem", columnList = "tenant_id, idempotency_key")
        })
public class SubmissionRecordEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Identifier
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_kind", nullable = false, length = 20)
    private DocumentKind ownerKind;

    @Column(name = "owner_id", nullable = false, length = 64)
    private String ownerId;

    @Column(name = "idempotency_key", length = 200)
    private String idempotencyKey;

    @Column(name = "attempt", nullable = false)
    private int attempt;

    @Column(name = "request_payload", columnDefinition = "text")
    private String requestPayload;

    @Column(name = "response_payload", columnDefinition = "text")
    private String responsePayload;

    @Column(name = "external_reference", length = 200)
    private String externalReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ComplianceStatus status;

    @Column(name = "error_message", length = 2000)
    private String errorMessage;

    @Column(name = "requested_at")
    private LocalDateTime requestedAt;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Public no-arg constructor, required by the Holon {@code BeanIntrospector} and by JPA. */
    public SubmissionRecordEntity() {
    }

    public static SubmissionRecordEntity from(SubmissionRecord r) {
        SubmissionRecordEntity e = new SubmissionRecordEntity();
        e.id = r.getId();
        e.tenantId = r.getTenantId();
        e.ownerKind = r.getOwnerKind();
        e.ownerId = r.getOwnerId();
        e.idempotencyKey = r.getIdempotencyKey();
        e.attempt = r.getAttempt();
        e.requestPayload = r.getRequestPayload();
        e.responsePayload = r.getResponsePayload();
        e.externalReference = r.getExternalReference();
        e.status = r.getStatus();
        e.errorMessage = r.getErrorMessage();
        e.requestedAt = r.getRequestedAt();
        e.respondedAt = r.getRespondedAt();
        e.version = r.getVersion();
        return e;
    }

    public SubmissionRecord toModel() {
        SubmissionRecord r = new SubmissionRecord();
        r.setId(id);
        r.setTenantId(tenantId);
        r.setOwnerKind(ownerKind);
        r.setOwnerId(ownerId);
        r.setIdempotencyKey(idempotencyKey);
        r.setAttempt(attempt);
        r.setRequestPayload(requestPayload);
        r.setResponsePayload(responsePayload);
        r.setExternalReference(externalReference);
        r.setStatus(status);
        r.setErrorMessage(errorMessage);
        r.setRequestedAt(requestedAt);
        r.setRespondedAt(respondedAt);
        r.setVersion(version);
        return r;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    public DocumentKind getOwnerKind() { return ownerKind; }
    public void setOwnerKind(DocumentKind ownerKind) { this.ownerKind = ownerKind; }

    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }

    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }

    public int getAttempt() { return attempt; }
    public void setAttempt(int attempt) { this.attempt = attempt; }

    public String getRequestPayload() { return requestPayload; }
    public void setRequestPayload(String requestPayload) { this.requestPayload = requestPayload; }

    public String getResponsePayload() { return responsePayload; }
    public void setResponsePayload(String responsePayload) { this.responsePayload = responsePayload; }

    public String getExternalReference() { return externalReference; }
    public void setExternalReference(String externalReference) { this.externalReference = externalReference; }

    public ComplianceStatus getStatus() { return status; }
    public void setStatus(ComplianceStatus status) { this.status = status; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }

    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }

    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
