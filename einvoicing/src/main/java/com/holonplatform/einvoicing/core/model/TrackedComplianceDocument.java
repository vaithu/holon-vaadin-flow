package com.holonplatform.einvoicing.core.model;

import com.holonplatform.einvoicing.api.ComplianceStatus;

import java.time.LocalDateTime;

/**
 * Common shape shared by {@link InvoiceComplianceRecord} and
 * {@link TransportDocument}: both track the same {@link ComplianceStatus}
 * lifecycle, pin to the same kind of {@code CompliancePolicy} version, and
 * keep the same append-only status history. Letting the engine code against
 * this single shape — instead of duplicating the same status/history/policy
 * handling once per document kind — is what keeps
 * {@code DefaultComplianceEngine} a single, small implementation.
 * <p>
 * This is an internal consolidation detail: the two model classes still
 * expose their own, kind-specific linking methods
 * ({@code linkTransportDocument}/{@code linkInvoice}) and nothing outside
 * this module needs to reference this interface directly.
 */
public interface TrackedComplianceDocument {

    String getId();

    String getJurisdictionCode();

    Long getPolicyVersion();

    void setPolicyVersion(Long policyVersion);

    ComplianceStatus getStatus();

    void setStatus(ComplianceStatus status);

    String getExternalReference();

    void setExternalReference(String externalReference);

    LocalDateTime getCreatedAt();

    void setCreatedAt(LocalDateTime createdAt);

    LocalDateTime getUpdatedAt();

    void setUpdatedAt(LocalDateTime updatedAt);

    void appendStatusHistory(StatusHistoryEntry entry);
}
