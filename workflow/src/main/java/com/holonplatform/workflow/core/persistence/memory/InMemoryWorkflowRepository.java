package com.holonplatform.workflow.core.persistence.memory;

import com.holonplatform.workflow.api.DocumentNumberGenerator;
import com.holonplatform.workflow.core.model.WorkflowDocument;
import com.holonplatform.workflow.core.model.WorkflowState;
import com.holonplatform.workflow.core.persistence.WorkflowRepository;
import com.holonplatform.workflow.exception.UnauthorizedException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory {@link WorkflowRepository} for tests and
 * prototypes. Behaves like the JPA one where it matters: generates ids and
 * creation timestamps, filters every query by tenant, and refuses to
 * overwrite another tenant's document.
 * <p>
 * It stores the instances it is given (no copies), so unlike a real
 * database it cannot reveal a forgotten {@code save()}.
 */
public class InMemoryWorkflowRepository<T extends WorkflowDocument> implements WorkflowRepository<T> {

    private final Map<String, T> store = new ConcurrentHashMap<>();
    private final Clock clock;
    private final DocumentNumberGenerator numberGenerator;

    public InMemoryWorkflowRepository() {
        this(Clock.systemDefaultZone(), null);
    }

    public InMemoryWorkflowRepository(Clock clock, DocumentNumberGenerator numberGenerator) {
        this.clock = clock;
        this.numberGenerator = numberGenerator;
    }

    @Override
    public T save(T document) {
        if (document.getTenantId() == null || document.getTenantId().isBlank()) {
            throw new IllegalArgumentException("document.tenantId must be set");
        }
        if (document.getId() == null) {
            document.setId(UUID.randomUUID().toString());
            if (document.getCreatedAt() == null) {
                document.setCreatedAt(LocalDateTime.now(clock));
            }
            if (document.getDocumentNumber() == null && numberGenerator != null) {
                document.setDocumentNumber(numberGenerator.next(document.getTenantId(), document.getDocumentType()));
            }
        }
        T existing = store.get(document.getId());
        if (existing != null && !existing.getTenantId().equals(document.getTenantId())) {
            throw new UnauthorizedException("Document " + document.getId() + " belongs to another tenant");
        }
        store.put(document.getId(), document);
        return document;
    }

    @Override
    public Optional<T> findById(String tenantId, String documentId) {
        return Optional.ofNullable(store.get(documentId)).filter(d -> d.getTenantId().equals(tenantId));
    }

    @Override
    public List<T> findByTenantId(String tenantId) {
        return store.values().stream().filter(d -> d.getTenantId().equals(tenantId))
                .sorted(Comparator.comparing(T::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    @Override
    public List<T> findByTenantIdAndState(String tenantId, WorkflowState state) {
        return findByTenantId(tenantId).stream().filter(d -> d.getState() == state).toList();
    }

    @Override
    public List<T> findByTenantIdAndCreatedBy(String tenantId, String userId) {
        return findByTenantId(tenantId).stream().filter(d -> userId.equals(d.getCreatedBy())).toList();
    }

    @Override
    public void delete(String tenantId, String documentId) {
        findById(tenantId, documentId).ifPresent(d -> store.remove(documentId));
    }
}
