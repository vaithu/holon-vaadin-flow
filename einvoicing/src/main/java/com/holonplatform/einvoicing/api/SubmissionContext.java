package com.holonplatform.einvoicing.api;

import java.io.Serializable;

/**
 * Everything a {@link SubmissionGateway} needs to perform one submission
 * attempt, independent of whether the owning document is an invoice
 * compliance record or a transport document.
 *
 * @param tenantId        tenant the submission belongs to
 * @param jurisdictionCode the jurisdiction code the submission targets
 * @param documentKind    which kind of document is being submitted
 * @param ownerId         id of the owning {@code InvoiceComplianceRecord} or {@code TransportDocument}
 * @param payload         the submission payload, built by the matching {@code JurisdictionProfile};
 *                         opaque to this module (JSON, XML, or any other format the jurisdiction expects)
 * @param policyVersion   the pinned {@code CompliancePolicy} version the payload was built against
 * @param idempotencyKey  caller-supplied key; a gateway/engine MAY use it to detect a retried call,
 *                         may be {@code null}
 */
public record SubmissionContext(String tenantId, String jurisdictionCode, DocumentKind documentKind,
        String ownerId, String payload, long policyVersion, String idempotencyKey) implements Serializable {
}
