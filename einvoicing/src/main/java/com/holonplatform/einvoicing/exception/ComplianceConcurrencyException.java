package com.holonplatform.einvoicing.exception;

/**
 * Thrown when another transaction changed the same record first (optimistic-lock
 * failure). The caller should reload and retry.
 */
public class ComplianceConcurrencyException extends ComplianceException {

    public ComplianceConcurrencyException(String message, Throwable cause) {
        super(message, cause);
    }
}
