package com.holonplatform.einvoicing.core.persistence.memory;

import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.api.IdempotencyStore;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-process idempotency store backed by a {@link ConcurrentHashMap}. Good
 * enough for single-process apps and tests; mirrors the workflow engine's
 * {@code InMemoryIdempotencyStore}. Keys are evicted 24 hours after
 * recording, lazily on {@link #reserve}.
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
        if (tenantId == null || key == null) {
            return Result.unused();
        }
        String composite = composite(tenantId, key);
        evictExpired();
        Entry existing = store.get(composite);
        if (existing != null) {
            return new Result(true, existing.ownerId, existing.resultingStatus, existing.recordedAt);
        }
        Entry placeholder = new Entry(null, null, LocalDateTime.now(clock));
        Entry prior = store.putIfAbsent(composite, placeholder);
        if (prior != null) {
            return new Result(true, prior.ownerId, prior.resultingStatus, prior.recordedAt);
        }
        return Result.unused();
    }

    @Override
    public void record(String tenantId, String key, String ownerId, ComplianceStatus resultingStatus) {
        if (tenantId == null || key == null) {
            return;
        }
        store.put(composite(tenantId, key), new Entry(ownerId, resultingStatus, LocalDateTime.now(clock)));
    }

    private void evictExpired() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minusHours(TTL_HOURS);
        store.entrySet().removeIf(e -> e.getValue().recordedAt.isBefore(cutoff));
    }

    private static String composite(String tenantId, String key) {
        return tenantId + "::" + key;
    }

    private record Entry(String ownerId, ComplianceStatus resultingStatus, LocalDateTime recordedAt) { }
}
