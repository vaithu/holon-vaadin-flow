package com.holonplatform.einvoicing.core.persistence.memory;

import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.core.model.SubmissionRecord;
import com.holonplatform.einvoicing.core.persistence.SubmissionRecordRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe, append-only in-memory {@link SubmissionRecordRepository}. */
public class InMemorySubmissionRecordRepository implements SubmissionRecordRepository {

    private final Map<String, SubmissionRecord> store = new ConcurrentHashMap<>();

    @Override
    public SubmissionRecord save(SubmissionRecord record) {
        if (record.getTenantId() == null || record.getId() == null) {
            throw new IllegalArgumentException("record.tenantId and record.id must be set");
        }
        store.put(record.getId(), record.copy());
        return record;
    }

    @Override
    public Optional<SubmissionRecord> findById(String tenantId, String id) {
        return Optional.ofNullable(store.get(id)).filter(r -> r.getTenantId().equals(tenantId))
                .map(SubmissionRecord::copy);
    }

    @Override
    public List<SubmissionRecord> findByOwner(String tenantId, DocumentKind ownerKind, String ownerId) {
        return store.values().stream()
                .filter(r -> r.getTenantId().equals(tenantId) && r.getOwnerKind() == ownerKind
                        && r.getOwnerId().equals(ownerId))
                .sorted(Comparator.comparing(SubmissionRecord::getRequestedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(SubmissionRecord::getAttempt))
                .map(SubmissionRecord::copy).toList();
    }

    @Override
    public Optional<SubmissionRecord> findByIdempotencyKey(String tenantId, String idempotencyKey) {
        if (idempotencyKey == null) {
            return Optional.empty();
        }
        return store.values().stream()
                .filter(r -> r.getTenantId().equals(tenantId) && idempotencyKey.equals(r.getIdempotencyKey()))
                .findFirst().map(SubmissionRecord::copy);
    }
}
