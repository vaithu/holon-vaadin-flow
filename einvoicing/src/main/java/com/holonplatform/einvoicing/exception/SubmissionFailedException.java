package com.holonplatform.einvoicing.exception;

/** Thrown when a {@code SubmissionGateway} call fails and no response could be obtained. */
public class SubmissionFailedException extends ComplianceException {

    public SubmissionFailedException(String message) {
        super(message);
    }

    public SubmissionFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
