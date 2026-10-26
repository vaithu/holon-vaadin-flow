package com.holonplatform.workflow.core.persistence;

import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.model.WorkflowState;

import java.util.List;
import java.util.Optional;

/**
 * Persistence contract for {@code WorkflowDocument}s. Implementations MUST
 * filter every query by {@code tenantId} — this is the enforcement point for
 * the library's multi-tenancy guarantee.
 *
 * @param <T> the app's concrete document type
 */
public interface WorkflowRepository<T extends WorkflowDocument> {

    /** The concrete document class this repository persists. Used by the engine for type lookup. */
    @SuppressWarnings("unchecked")
    default Class<T> entityType() {
        // Best-effort: derive from the generic parameter via a runtime trick.
        // Most implementations either override this or extend DatastoreWorkflowRepository
        // which sets it explicitly. If a custom impl doesn't override and
        // doesn't extend, the engine falls back to WorkflowDocument.class.
        return (Class<T>) WorkflowDocument.class;
    }

    T save(T document);

    Optional<T> findById(String tenantId, String documentId);

    List<T> findByTenantId(String tenantId);

    List<T> findByTenantIdAndState(String tenantId, WorkflowState state);

    List<T> findByTenantIdAndCreatedBy(String tenantId, String userId);

    void delete(String tenantId, String documentId);
}
