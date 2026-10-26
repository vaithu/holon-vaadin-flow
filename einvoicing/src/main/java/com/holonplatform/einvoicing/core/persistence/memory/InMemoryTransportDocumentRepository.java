package com.holonplatform.einvoicing.core.persistence.memory;

import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.core.model.TransportDocument;
import com.holonplatform.einvoicing.core.persistence.TransportDocumentRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/** Thread-safe in-memory {@link TransportDocumentRepository}; stores and returns copies, like a database would. */
public class InMemoryTransportDocumentRepository implements TransportDocumentRepository {

    private final Map<String, TransportDocument> store = new ConcurrentHashMap<>();

    @Override
    public TransportDocument save(TransportDocument document) {
        if (document.getTenantId() == null || document.getId() == null) {
            throw new IllegalArgumentException("document.tenantId and document.id must be set");
        }
        TransportDocument existing = store.get(document.getId());
        if (existing != null && !existing.getTenantId().equals(document.getTenantId())) {
            throw new IllegalArgumentException("Document " + document.getId() + " belongs to another tenant");
        }
        store.put(document.getId(), document.copy());
        return document;
    }

    @Override
    public Optional<TransportDocument> findById(String tenantId, String id) {
        return Optional.ofNullable(store.get(id)).filter(d -> d.getTenantId().equals(tenantId))
                .map(TransportDocument::copy);
    }

    @Override
    public List<TransportDocument> findByInvoiceId(String tenantId, String invoiceId) {
        return tenantDocuments(tenantId).filter(d -> d.getInvoiceIds().contains(invoiceId))
                .map(TransportDocument::copy).toList();
    }

    @Override
    public List<TransportDocument> findByStatus(String tenantId, ComplianceStatus status) {
        return tenantDocuments(tenantId).filter(d -> d.getStatus() == status).map(TransportDocument::copy).toList();
    }

    @Override
    public void delete(String tenantId, String id) {
        findById(tenantId, id).ifPresent(d -> store.remove(id));
    }

    private Stream<TransportDocument> tenantDocuments(String tenantId) {
        return store.values().stream().filter(d -> d.getTenantId().equals(tenantId))
                .sorted(Comparator.comparing(TransportDocument::getCreatedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(TransportDocument::getId));
    }
}
