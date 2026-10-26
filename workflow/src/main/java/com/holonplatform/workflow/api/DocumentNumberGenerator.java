package com.holonplatform.workflow.api;

/**
 * Produces the human-facing document number (unique per tenant + type).
 * Production implementations should be backed by a database sequence or a
 * counter row updated in the same transaction; a JVM-local counter is not
 * safe across restarts or nodes.
 */
public interface DocumentNumberGenerator {

    String next(String tenantId, String documentType);
}
