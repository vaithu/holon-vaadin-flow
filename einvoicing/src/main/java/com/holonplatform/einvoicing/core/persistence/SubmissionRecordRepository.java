package com.holonplatform.einvoicing.core.persistence;

import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.core.model.SubmissionRecord;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for {@link SubmissionRecord}s — the audit trail of every
 * submission attempt. Implementations MUST filter every query by tenantId and
 * MUST never update or delete a row: each attempt is append-only.
 */
public interface SubmissionRecordRepository {

    SubmissionRecord save(SubmissionRecord record);

    Optional<SubmissionRecord> findById(String tenantId, String id);

    /** All attempts for one owning document, ordered by {@code requestedAt}. */
    List<SubmissionRecord> findByOwner(String tenantId, DocumentKind ownerKind, String ownerId);

    /** Looks up a previous attempt by its idempotency key, to detect and replay a retried call. */
    Optional<SubmissionRecord> findByIdempotencyKey(String tenantId, String idempotencyKey);
}
