package com.holonplatform.einvoicing.api;

import java.time.LocalDateTime;

/**
 * Persists idempotency keys for {@link ComplianceEngine} submission calls. A
 * key is a (tenantId, key) pair — a second call with the same pair replays
 * the first call's recorded outcome instead of submitting again, protecting
 * against duplicate submissions on retry (e.g. an HTTP client retrying a
 * timed-out request).
 * <p>
 * Two implementations ship: {@code InMemoryIdempotencyStore} (default,
 * single-process) and {@code DatastoreIdempotencyStore} (for multi-process
 * deployments). Mirrors the identically-shaped SPI in
 * {@code holon-workflow-engine}; kept local to this module so it has no
 * dependency on the workflow engine.
 */
public interface IdempotencyStore {

    Result reserve(String tenantId, String key);

    void record(String tenantId, String key, String ownerId, ComplianceStatus resultingStatus);

    /** Carries the result of a previous call. */
    record Result(boolean alreadyUsed, String ownerId, ComplianceStatus resultingStatus, LocalDateTime recordedAt) {
        public static Result unused() {
            return new Result(false, null, null, null);
        }
    }
}
