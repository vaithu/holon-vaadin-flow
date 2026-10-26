package com.holonplatform.einvoicing.api;

/**
 * Lifecycle status of an {@code InvoiceComplianceRecord}, a {@code TransportDocument}
 * or an individual {@code SubmissionRecord} attempt. Deliberately generic — no
 * status here names a particular jurisdiction's terminology (e.g. no "cleared",
 * no "IRN issued"); jurisdiction-specific wording belongs in the submission
 * payload / response, not in this enum.
 */
public enum ComplianceStatus {

    /**
     * The applicable {@code CompliancePolicy} marks this document kind as not
     * required for this tenant/jurisdiction. Terminal: no submission is ever
     * attempted. This is the default for jurisdictions with no electronic
     * invoicing or goods-movement mandate.
     */
    NOT_REQUIRED,

    /** Required, but not yet submitted (or a resubmission is pending after a failure). */
    PENDING,

    /** A submission attempt is in flight; waiting on the jurisdiction's response. */
    SUBMITTED,

    /** The jurisdiction accepted the submission. Terminal unless the app explicitly cancels. */
    ACCEPTED,

    /** The jurisdiction rejected the submission. The app may correct and resubmit (new PENDING). */
    REJECTED,

    /** The submission attempt failed before a jurisdiction response was obtained (timeout, transport error, ...). */
    FAILED,

    /** The app cancelled the document before (or instead of) submission. Terminal. */
    CANCELLED
}
