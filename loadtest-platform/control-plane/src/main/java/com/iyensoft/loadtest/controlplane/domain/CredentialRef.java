package com.iyensoft.loadtest.controlplane.domain;

/**
 * A reference to a secret held outside the platform database, e.g. {@code docker-secret:crm_test_password}.
 * The platform never stores the secret value itself (spec section 13).
 */
public record CredentialRef(CredentialPurpose purpose, String username, String secretRef) {
}
