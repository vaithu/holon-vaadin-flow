package com.holonplatform.einvoicing.core.persistence;

import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.core.model.TransportDocument;

import java.util.List;
import java.util.Optional;

/** Persistence contract for {@link TransportDocument}s. Implementations MUST filter every query by tenantId. */
public interface TransportDocumentRepository {

    TransportDocument save(TransportDocument document);

    Optional<TransportDocument> findById(String tenantId, String id);

    /** All transport documents that reference a given invoice; may be empty — the link is optional. */
    List<TransportDocument> findByInvoiceId(String tenantId, String invoiceId);

    /** Used by a scheduler to find documents awaiting resubmission or a status refresh. */
    List<TransportDocument> findByStatus(String tenantId, ComplianceStatus status);

    void delete(String tenantId, String id);
}
