package com.holonplatform.einvoicing.core.persistence;

import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;

import java.util.List;
import java.util.Optional;

/** Persistence contract for {@link InvoiceComplianceRecord}s. Implementations MUST filter every query by tenantId. */
public interface InvoiceComplianceRepository {

    InvoiceComplianceRecord save(InvoiceComplianceRecord record);

    Optional<InvoiceComplianceRecord> findById(String tenantId, String id);

    /** All compliance records tracked for a given invoice (there can be more than one jurisdiction). */
    List<InvoiceComplianceRecord> findByInvoiceId(String tenantId, String invoiceId);

    /** Used by a scheduler to find records awaiting resubmission or a status refresh. */
    List<InvoiceComplianceRecord> findByStatus(String tenantId, ComplianceStatus status);

    void delete(String tenantId, String id);
}
