package com.holonplatform.einvoicing.core.model;

import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.api.DocumentKind;

import java.time.LocalDateTime;

/**
 * One submission attempt against a jurisdiction, for either an
 * {@code InvoiceComplianceRecord} or a {@code TransportDocument} (see
 * {@link #getOwnerKind()} / {@link #getOwnerId()}). Preserved in full —
 * request payload, response payload, external reference, timestamps and
 * outcome — for auditability and so a retry can tell a genuine duplicate
 * submission from a first attempt via {@link #getIdempotencyKey()}.
 * <p>
 * Never updated in place for a new attempt: each retry is its own row, so
 * the full submission history of a document is reconstructable from the set
 * of its {@code SubmissionRecord}s ordered by {@link #getRequestedAt()}.
 */
public final class SubmissionRecord {

    private String id;
    private String tenantId;
    private DocumentKind ownerKind;
    private String ownerId;
    private String idempotencyKey;
    private int attempt = 1;
    private String requestPayload;
    private String responsePayload;
    private String externalReference;
    private ComplianceStatus status = ComplianceStatus.PENDING;
    private String errorMessage;
    private LocalDateTime requestedAt;
    private LocalDateTime respondedAt;
    private long version;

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

    /** Independent copy, used by in-memory stores so callers cannot mutate stored state by accident. */
    public SubmissionRecord copy() {
        SubmissionRecord c = new SubmissionRecord();
        c.id = id;
        c.tenantId = tenantId;
        c.ownerKind = ownerKind;
        c.ownerId = ownerId;
        c.idempotencyKey = idempotencyKey;
        c.attempt = attempt;
        c.requestPayload = requestPayload;
        c.responsePayload = responsePayload;
        c.externalReference = externalReference;
        c.status = status;
        c.errorMessage = errorMessage;
        c.requestedAt = requestedAt;
        c.respondedAt = respondedAt;
        c.version = version;
        return c;
    }
}
