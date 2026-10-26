package com.holonplatform.einvoicing.api;

import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import com.holonplatform.einvoicing.core.model.InvoiceReference;

import java.util.List;

/**
 * Jurisdiction-specific extension point. One implementation per jurisdiction
 * code (e.g. a country or a regional tax authority); this module ships no
 * implementations of its own — every rule, identifier format and payload
 * shape belongs to whichever app or add-on module registers a profile for
 * that jurisdiction.
 * <p>
 * A profile is looked up by {@link #jurisdictionCode()} via a
 * {@link JurisdictionProfileRegistry}; it declares which {@link DocumentKind}s
 * it supports, builds the submission payload, and selects the
 * {@link SubmissionGateway} used to actually send it.
 */
public interface JurisdictionProfile {

    /** The jurisdiction code this profile implements (e.g. an ISO country code); format is up to the app. */
    String jurisdictionCode();

    /** Whether this profile handles the given {@link DocumentKind}. */
    boolean supports(DocumentKind documentKind);

    /**
     * Builds the invoice-compliance submission payload for {@code invoice}, honoring
     * {@code policy}'s {@code rulesConfig}. Only called when {@code supports(INVOICE_COMPLIANCE)}
     * returns {@code true}; profiles that only support {@code TRANSPORT} need not override this.
     *
     * @param invoice the canonical invoice snapshot
     * @param policy  the active, pinned {@code CompliancePolicy}; never {@code null} when this
     *                method is called — a {@code NOT_REQUIRED} policy never reaches a profile
     * @return the opaque submission payload
     */
    default String buildInvoiceCompliancePayload(InvoiceReference invoice, CompliancePolicy policy) {
        throw new UnsupportedOperationException(
                jurisdictionCode() + " does not support " + DocumentKind.INVOICE_COMPLIANCE);
    }

    /**
     * Builds the transport-document submission payload. Only called when
     * {@code supports(TRANSPORT)} returns {@code true}; profiles that only support
     * {@code INVOICE_COMPLIANCE} need not override this.
     *
     * @param invoices the canonical invoice snapshots linked to the transport document, may be empty
     * @param policy   the active, pinned {@code CompliancePolicy}
     * @return the opaque submission payload
     */
    default String buildTransportPayload(List<InvoiceReference> invoices, CompliancePolicy policy) {
        throw new UnsupportedOperationException(jurisdictionCode() + " does not support " + DocumentKind.TRANSPORT);
    }

    /** The {@link SubmissionGateway} used to actually submit payloads built by this profile. */
    SubmissionGateway submissionGateway();
}
