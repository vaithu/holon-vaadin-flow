package com.holonplatform.einvoicing.core.persistence.datastore;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.query.QuerySort;
import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.core.model.SubmissionRecord;
import com.holonplatform.einvoicing.core.persistence.SubmissionRecordRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Holon {@link Datastore}-backed {@link SubmissionRecordRepository}. Never
 * updates a row: {@link #save} always inserts, matching the append-only
 * contract of {@link SubmissionRecord}.
 */
public class DatastoreSubmissionRecordRepository implements SubmissionRecordRepository {

    private static final PathProperty<String> ID = PathProperty.create("id", String.class);
    private static final PathProperty<String> TENANT_ID = PathProperty.create("tenantId", String.class);
    private static final PathProperty<DocumentKind> OWNER_KIND = PathProperty.create("ownerKind", DocumentKind.class);
    private static final PathProperty<String> OWNER_ID = PathProperty.create("ownerId", String.class);
    private static final PathProperty<String> IDEMPOTENCY_KEY =
            PathProperty.create("idempotencyKey", String.class);
    private static final PathProperty<LocalDateTime> REQUESTED_AT =
            PathProperty.create("requestedAt", LocalDateTime.class);

    private static final QuerySort DEFAULT_SORT = QuerySort.of(REQUESTED_AT.asc(), ID.asc());

    private final BeanDatastoreHelper<SubmissionRecordEntity> submissions;

    public DatastoreSubmissionRecordRepository(Datastore datastore) {
        this.submissions = BeanDatastoreHelper.of(datastore, SubmissionRecordEntity.class);
    }

    @Override
    public SubmissionRecord save(SubmissionRecord record) {
        if (record.getTenantId() == null || record.getId() == null) {
            throw new IllegalArgumentException("record.tenantId and record.id must be set");
        }
        submissions.insert(SubmissionRecordEntity.from(record));
        return record;
    }

    @Override
    public Optional<SubmissionRecord> findById(String tenantId, String id) {
        return submissions.findOne(ID.eq(id).and(TENANT_ID.eq(tenantId))).map(SubmissionRecordEntity::toModel);
    }

    @Override
    public List<SubmissionRecord> findByOwner(String tenantId, DocumentKind ownerKind, String ownerId) {
        try (Stream<SubmissionRecordEntity> s = submissions.findAll(
                TENANT_ID.eq(tenantId).and(OWNER_KIND.eq(ownerKind)).and(OWNER_ID.eq(ownerId)), DEFAULT_SORT)) {
            return s.map(SubmissionRecordEntity::toModel).toList();
        }
    }

    @Override
    public Optional<SubmissionRecord> findByIdempotencyKey(String tenantId, String idempotencyKey) {
        if (idempotencyKey == null) {
            return Optional.empty();
        }
        return submissions.findFirst(TENANT_ID.eq(tenantId).and(IDEMPOTENCY_KEY.eq(idempotencyKey)))
                .map(SubmissionRecordEntity::toModel);
    }
}
