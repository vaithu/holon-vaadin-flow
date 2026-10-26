package com.holonplatform.einvoicing.exception;

/** Base, unchecked exception for all electronic invoicing / goods-movement compliance failures. */
public class ComplianceException extends RuntimeException {

    public ComplianceException(String message) {
        super(message);
    }

    public ComplianceException(String message, Throwable cause) {
        super(message, cause);
    }
}
