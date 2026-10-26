package com.holonplatform.einvoicing.exception;

/**
 * Thrown when no {@code JurisdictionProfile} is registered for a jurisdiction
 * code the engine needs to resolve. Apps add jurisdiction support by
 * registering a profile — the engine never assumes a jurisdiction exists.
 */
public class JurisdictionProfileNotFoundException extends ComplianceException {

    public JurisdictionProfileNotFoundException(String jurisdictionCode) {
        super("No JurisdictionProfile registered for jurisdiction code '" + jurisdictionCode + "'");
    }
}
