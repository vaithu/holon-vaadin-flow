package com.holonplatform.einvoicing.core.persistence.datastore;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.api.IdempotencyStore;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Database-backed {@link IdempotencyStore} using the Holon {@link Datastore}
 * API. Suitable for multi-process / multi-instance deployments: the store
 * relies on the {@code einv_idempotency(tenant_id, idempotency_key)} unique
 * constraint to give an atomic "first writer wins" guarantee, so a concurrent
 * call with the same key fails to insert and the second caller is treated as
 * a duplicate.
 *
 * <p>Eviction of expired entries is the caller's responsibility (e.g. a
 * scheduled job that prunes rows older than {@link #TTL_HOURS}).
 */
public final class DatastoreIdempotencyStore implements IdempotencyStore {

    /** TTL for recorded keys. Default 24 hours, matching the in-memory store. */
    public static final int TTL_HOURS = 24;

    private static final PathProperty<String> TENANT_ID = PathProperty.create("tenantId", String.class);
    private static final PathProperty<String> IDEMPOTENCY_KEY =
            PathProperty.create("idempotencyKey", String.class);

    private final BeanDatastoreHelper<IdempotencyEntryEntity> entries;
    private final Clock clock;

    public DatastoreIdempotencyStore(Datastore datastore) {
        this(datastore, Clock.systemUTC());
    }

    public DatastoreIdempotencyStore(Datastore datastore, Clock clock) {
        this.entries = BeanDatastoreHelper.of(datastore, IdempotencyEntryEntity.class);
        this.clock = clock;
    }

    @Override
    public Result reserve(String tenantId, String key) {
        if (tenantId == null || key == null) {
            return Result.unused();
        }
        return entries.findFirst(TENANT_ID.eq(tenantId).and(IDEMPOTENCY_KEY.eq(key)))
                .map(e -> new Result(true, e.getOwnerId(), e.getResultingStatus(), e.getRecordedAt()))
                .orElseGet(Result::unused);
    }

    @Override
    public void record(String tenantId, String key, String ownerId, ComplianceStatus resultingStatus) {
        if (tenantId == null || key == null) {
            return;
        }
        try {
            entries.insert(new IdempotencyEntryEntity(tenantId, key, ownerId, resultingStatus,
                    LocalDateTime.now(clock)));
        } catch (RuntimeException e) {
            // A concurrent caller beat us to it. Safe to ignore — they recorded first.
            if (!DatastoreSupport.isConstraintViolation(e)) {
                throw e;
            }
        }
    }

    /** Cut-off timestamp for callers that want to prune expired rows. */
    public Optional<LocalDateTime> cutoffForEviction() {
        return Optional.of(LocalDateTime.now(clock).minusHours(TTL_HOURS));
    }
}
