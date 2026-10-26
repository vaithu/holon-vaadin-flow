package com.holonplatform.einvoicing.core.model;

import com.holonplatform.einvoicing.api.ComplianceStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Tracks the compliance lifecycle (registration / clearance / reporting) of
 * one business invoice in one jurisdiction. Linked to the canonical invoice
 * only by {@link #getInvoiceId()} — a loose, by-id reference, never a JPA
 * relationship — so this module stays independent of whatever entity the
 * application uses to model its invoices.
 * <p>
 * A single invoice may have more than one {@code InvoiceComplianceRecord}
 * (e.g. a domestic filing and a separate cross-border one); each is tracked
 * and submitted independently. Optionally linked to one or more
 * {@code TransportDocument}s via {@link #getTransportDocumentIds()} — this is
 * never required: plenty of invoices have no associated goods movement, and
 * plenty of transport documents cover goods not yet invoiced.
 */
public final class InvoiceComplianceRecord implements TrackedComplianceDocument {

    private String id;
    private String tenantId;
    private String invoiceId;
    private String jurisdictionCode;
    /** The {@code CompliancePolicy} version this record is pinned to; set on first submission attempt. */
    private Long policyVersion;
    private ComplianceStatus status = ComplianceStatus.PENDING;
    private String externalReference;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private final List<String> transportDocumentIds = new ArrayList<>();
    private final List<StatusHistoryEntry> statusHistory = new ArrayList<>();
    private long version;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    public String getInvoiceId() { return invoiceId; }
    public void setInvoiceId(String invoiceId) { this.invoiceId = invoiceId; }

    public String getJurisdictionCode() { return jurisdictionCode; }
    public void setJurisdictionCode(String jurisdictionCode) { this.jurisdictionCode = jurisdictionCode; }

    public Long getPolicyVersion() { return policyVersion; }
    public void setPolicyVersion(Long policyVersion) { this.policyVersion = policyVersion; }

    public ComplianceStatus getStatus() { return status; }
    public void setStatus(ComplianceStatus status) { this.status = status; }

    /** Jurisdiction-issued reference (registration id, clearance number, ...); generic, no fixed format. */
    public String getExternalReference() { return externalReference; }
    public void setExternalReference(String externalReference) { this.externalReference = externalReference; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    /** Ids of {@code TransportDocument}s linked to this invoice; never required, may be empty. */
    public List<String> getTransportDocumentIds() { return transportDocumentIds; }

    public void linkTransportDocument(String transportDocumentId) {
        if (transportDocumentId != null && !transportDocumentIds.contains(transportDocumentId)) {
            transportDocumentIds.add(transportDocumentId);
        }
    }

    public List<StatusHistoryEntry> getStatusHistory() { return statusHistory; }

    public void appendStatusHistory(StatusHistoryEntry entry) {
        if (entry != null) {
            statusHistory.add(entry);
        }
    }

    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }

    /** Independent copy, used by in-memory stores so callers cannot mutate stored state by accident. */
    public InvoiceComplianceRecord copy() {
        InvoiceComplianceRecord c = new InvoiceComplianceRecord();
        c.id = id;
        c.tenantId = tenantId;
        c.invoiceId = invoiceId;
        c.jurisdictionCode = jurisdictionCode;
        c.policyVersion = policyVersion;
        c.status = status;
        c.externalReference = externalReference;
        c.createdAt = createdAt;
        c.updatedAt = updatedAt;
        c.transportDocumentIds.addAll(transportDocumentIds);
        c.statusHistory.addAll(statusHistory);
        c.version = version;
        return c;
    }
}
