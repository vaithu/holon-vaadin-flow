package com.holonplatform.workflow.api;

import java.time.LocalDateTime;

/**
 * Persists idempotency keys for {@link WorkflowEngine} mutating calls. A
 * key is a (tenantId, key) pair — a second call with the same pair is
 * a no-op and replays the first call's result.
 *
 * <p>Two implementations ship in the engine:
 * {@code InMemoryIdempotencyStore} (default, good enough for single-process
 * apps) and {@code DatastoreIdempotencyStore} (in the {@code core.persistence.datastore}
 * package, for multi-process / multi-instance deployments). Apps with
 * their own caching layer (Redis, Memcached) should provide their own
 * implementation and pass it to the engine builder.
 */
public interface IdempotencyStore {

    /**
     * Reserves a key. Returns an empty result if the call may proceed
     * (no prior result for this key) or a populated result with the
     * previously recorded outcome if the key was already used.
     *
     * <p>Implementations should atomically reserve the key to handle
     * the case where two concurrent callers race with the same key —
     * the second caller should see a populated result and not proceed.
     */
    Result reserve(String tenantId, String key);

    /**
     * Records the outcome of a successful call against the key. Subsequent
     * {@link #reserve} calls with the same (tenantId, key) will return this
     * result without executing the operation again.
     */
    void record(String tenantId, String key, String documentId, String action, String resultingState);

    /** Carries the result of a previous call. */
    record Result(boolean alreadyUsed, String documentId, String action, String resultingState, LocalDateTime recordedAt) {
        public static Result unused() {
            return new Result(false, null, null, null, null);
        }
    }
}