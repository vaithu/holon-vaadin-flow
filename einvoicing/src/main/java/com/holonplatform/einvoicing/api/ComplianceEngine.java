package com.holonplatform.einvoicing.api;

import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;
import com.holonplatform.einvoicing.core.model.InvoiceReference;
import com.holonplatform.einvoicing.core.model.TransportDocument;

import java.util.List;

/**
 * Primary entry point apps use to drive invoice compliance and
 * goods-movement documents through their jurisdiction's submission process.
 * <p>
 * Every operation is tenant-scoped. Neither {@link #submitInvoiceCompliance}
 * nor {@link #submitTransportDocument} assumes the other kind of document is
 * involved — call only the one(s) your business process actually needs; a
 * link between them is created explicitly with {@link #linkTransportDocument}.
 * <p>
 * When the applicable {@code CompliancePolicy} marks a document kind as not
 * required for a tenant/jurisdiction, the submit methods return a record in
 * {@code ComplianceStatus#NOT_REQUIRED} without calling any
 * {@link SubmissionGateway} — most jurisdictions have no mandate at all, and
 * this module never assumes otherwise.
 */
public interface ComplianceEngine {

    default InvoiceComplianceRecord submitInvoiceCompliance(String tenantId, String jurisdictionCode,
            InvoiceReference invoice) {
        return submitInvoiceCompliance(tenantId, jurisdictionCode, invoice, null);
    }

    /**
     * @param idempotencyKey if non-null, a second call with the same (tenantId, key) returns the
     *                       same outcome without submitting again
     */
    InvoiceComplianceRecord submitInvoiceCompliance(String tenantId, String jurisdictionCode,
            InvoiceReference invoice, String idempotencyKey);

    default TransportDocument submitTransportDocument(String tenantId, String jurisdictionCode,
            List<InvoiceReference> invoices) {
        return submitTransportDocument(tenantId, jurisdictionCode, invoices, null);
    }

    TransportDocument submitTransportDocument(String tenantId, String jurisdictionCode,
            List<InvoiceReference> invoices, String idempotencyKey);

    /** Re-queries the jurisdiction for the current status of a submitted compliance record. */
    InvoiceComplianceRecord refreshInvoiceComplianceStatus(String tenantId, String recordId);

    /** Re-queries the jurisdiction for the current status of a submitted transport document. */
    TransportDocument refreshTransportDocumentStatus(String tenantId, String documentId);

    /** Records a link between an existing compliance record and transport document. Optional; never required. */
    void linkTransportDocument(String tenantId, String complianceRecordId, String transportDocumentId);
}
