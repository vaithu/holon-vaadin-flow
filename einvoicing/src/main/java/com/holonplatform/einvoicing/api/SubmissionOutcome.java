package com.holonplatform.einvoicing.api;

import java.io.Serializable;

/**
 * The result of one {@link SubmissionGateway} call: either
 * {@link #submit(SubmissionContext)} or {@link #checkStatus(SubmissionContext, String)}.
 *
 * @param status            the status the jurisdiction reported; never {@code NOT_REQUIRED}
 *                          or {@code PENDING} — a gateway reports a definite outcome
 * @param externalReference the jurisdiction-issued reference for this submission, may be
 *                          {@code null} (e.g. on a {@code FAILED} outcome)
 * @param responsePayload   the raw response from the jurisdiction, opaque to this module, may be
 *                          {@code null}
 * @param message           human-readable detail (error or rejection reason), may be {@code null}
 */
public record SubmissionOutcome(ComplianceStatus status, String externalReference, String responsePayload,
        String message) implements Serializable {

    public SubmissionOutcome {
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
    }

    public static SubmissionOutcome accepted(String externalReference, String responsePayload) {
        return new SubmissionOutcome(ComplianceStatus.ACCEPTED, externalReference, responsePayload, null);
    }

    public static SubmissionOutcome rejected(String responsePayload, String message) {
        return new SubmissionOutcome(ComplianceStatus.REJECTED, null, responsePayload, message);
    }

    public static SubmissionOutcome failed(String message) {
        return new SubmissionOutcome(ComplianceStatus.FAILED, null, null, message);
    }
}
