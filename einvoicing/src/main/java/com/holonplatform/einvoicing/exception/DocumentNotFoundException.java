package com.holonplatform.einvoicing.exception;

/**
 * Thrown when an {@code InvoiceComplianceRecord} or {@code TransportDocument}
 * does not exist <em>for the given tenant</em>. A document that exists under
 * a different tenant is deliberately reported the same way, so callers cannot
 * probe for other tenants' data.
 */
public class DocumentNotFoundException extends ComplianceException {

    public DocumentNotFoundException(String tenantId, String documentId) {
        super("No document " + documentId + " found for tenant " + tenantId);
    }
}
