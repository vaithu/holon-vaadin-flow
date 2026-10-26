package com.holonplatform.einvoicing.core.model;

import com.holonplatform.einvoicing.api.ComplianceStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Tracks the compliance lifecycle of one goods-movement / consignment
 * document (e.g. a transport note, waybill or delivery document) in one
 * jurisdiction. Lives entirely independently of any invoice: a transport
 * document may reference zero, one or many invoices via
 * {@link #getInvoiceIds()}, and nothing in this module requires that link to
 * exist before a transport document can be submitted.
 */
public final class TransportDocument implements TrackedComplianceDocument {

    private String id;
    private String tenantId;
    private String jurisdictionCode;
    /** The {@code CompliancePolicy} version this document is pinned to; set on first submission attempt. */
    private Long policyVersion;
    private ComplianceStatus status = ComplianceStatus.PENDING;
    private String externalReference;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private final List<String> invoiceIds = new ArrayList<>();
    private final List<StatusHistoryEntry> statusHistory = new ArrayList<>();
    private long version;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    public String getJurisdictionCode() { return jurisdictionCode; }
    public void setJurisdictionCode(String jurisdictionCode) { this.jurisdictionCode = jurisdictionCode; }

    public Long getPolicyVersion() { return policyVersion; }
    public void setPolicyVersion(Long policyVersion) { this.policyVersion = policyVersion; }

    public ComplianceStatus getStatus() { return status; }
    public void setStatus(ComplianceStatus status) { this.status = status; }

    /** Jurisdiction-issued reference (permit number, movement id, ...); generic, no fixed format. */
    public String getExternalReference() { return externalReference; }
    public void setExternalReference(String externalReference) { this.externalReference = externalReference; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    /** Ids of invoices this movement relates to; never required, may be empty. */
    public List<String> getInvoiceIds() { return invoiceIds; }

    public void linkInvoice(String invoiceId) {
        if (invoiceId != null && !invoiceIds.contains(invoiceId)) {
            invoiceIds.add(invoiceId);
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
    public TransportDocument copy() {
        TransportDocument c = new TransportDocument();
        c.id = id;
        c.tenantId = tenantId;
        c.jurisdictionCode = jurisdictionCode;
        c.policyVersion = policyVersion;
        c.status = status;
        c.externalReference = externalReference;
        c.createdAt = createdAt;
        c.updatedAt = updatedAt;
        c.invoiceIds.addAll(invoiceIds);
        c.statusHistory.addAll(statusHistory);
        c.version = version;
        return c;
    }
}
