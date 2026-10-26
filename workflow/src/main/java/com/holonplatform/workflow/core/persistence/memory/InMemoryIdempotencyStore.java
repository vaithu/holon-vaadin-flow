package com.holonplatform.workflow.core.persistence.memory;

import com.holonplatform.workflow.api.IdempotencyStore;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-process idempotency store backed by a {@link ConcurrentHashMap}. Good
 * enough for single-process apps and tests. For multi-process deployments
 * (load balancer, multiple app instances) supply a Redis-backed or
 * database-backed implementation instead.
 *
 * <p>Keys are evicted 24 hours after recording, so the map does not grow
 * unbounded in long-running processes. The eviction happens lazily on
 * {@link #reserve} — there is no background thread.
 */
public final class InMemoryIdempotencyStore implements IdempotencyStore {

    private static final int TTL_HOURS = 24;

    private final Map<String, Entry> store = new ConcurrentHashMap<>();
    private final Clock clock;

    public InMemoryIdempotencyStore() {
        this(Clock.systemUTC());
    }

    public InMemoryIdempotencyStore(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Result reserve(String tenantId, String key) {
        if (tenantId == null || key == null) return Result.unused();
        String composite = composite(tenantId, key);
        evictExpired();
        Entry existing = store.get(composite);
        if (existing != null) {
            return new Result(true, existing.documentId, existing.action, existing.resultingState, existing.recordedAt);
        }
        // Atomic "first writer wins" — putIfAbsent is a no-op for the loser.
        Entry placeholder = new Entry(null, null, null, LocalDateTime.now(clock));
        Entry prior = store.putIfAbsent(composite, placeholder);
        if (prior != null) {
            // Another thread reserved the key while we were deciding.
            return new Result(true, prior.documentId, prior.action, prior.resultingState, prior.recordedAt);
        }
        return Result.unused();
    }

    @Override
    public void record(String tenantId, String key, String documentId, String action, String resultingState) {
        if (tenantId == null || key == null) return;
        store.put(composite(tenantId, key),
                new Entry(documentId, action, resultingState, LocalDateTime.now(clock)));
    }

    private void evictExpired() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minusHours(TTL_HOURS);
        store.entrySet().removeIf(e -> e.getValue().recordedAt.isBefore(cutoff));
    }

    private static String composite(String tenantId, String key) {
        return tenantId + "::" + key;
    }

    private record Entry(String documentId, String action, String resultingState, LocalDateTime recordedAt) { }
}