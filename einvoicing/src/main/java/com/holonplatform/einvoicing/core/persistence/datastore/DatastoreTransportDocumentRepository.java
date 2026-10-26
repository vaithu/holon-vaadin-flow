package com.holonplatform.einvoicing.core.persistence.datastore;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.core.model.TransportDocument;
import com.holonplatform.einvoicing.core.persistence.TransportDocumentRepository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Holon {@link Datastore}-backed {@link TransportDocumentRepository}. Every
 * query carries the tenant; a document id found under another tenant is
 * reported the same way as "not found". {@link #findByInvoiceId} filters the
 * comma-separated {@code invoice_ids} column in memory since it is a free-text
 * link list, not a relational join.
 */
public class DatastoreTransportDocumentRepository implements TransportDocumentRepository {

    private static final PathProperty<String> ID = PathProperty.create("id", String.class);
    private static final PathProperty<String> TENANT_ID = PathProperty.create("tenantId", String.class);
    private static final PathProperty<ComplianceStatus> STATUS =
            PathProperty.create("status", ComplianceStatus.class);

    private final BeanDatastoreHelper<TransportDocumentEntity> documents;

    public DatastoreTransportDocumentRepository(Datastore datastore) {
        this.documents = BeanDatastoreHelper.of(datastore, TransportDocumentEntity.class);
    }

    @Override
    public TransportDocument save(TransportDocument document) {
        if (document.getTenantId() == null || document.getId() == null) {
            throw new IllegalArgumentException("document.tenantId and document.id must be set");
        }
        Optional<TransportDocumentEntity> existing = documents.findOne(ID.eq(document.getId()));
        if (existing.isPresent() && !existing.get().getTenantId().equals(document.getTenantId())) {
            throw new IllegalArgumentException("Document " + document.getId() + " belongs to another tenant");
        }
        try {
            TransportDocumentEntity row = TransportDocumentEntity.from(document);
            TransportDocumentEntity saved = existing.isEmpty()
                    ? documents.insert(row).getResult().orElse(row)
                    : documents.update(row).getResult().orElse(row);
            document.setVersion(saved.getVersion());
            return document;
        } catch (RuntimeException e) {
            throw DatastoreSupport.translate(e,
                    "Transport document " + document.getId() + " was changed by someone else; reload and retry");
        }
    }

    @Override
    public Optional<TransportDocument> findById(String tenantId, String id) {
        return documents.findOne(ID.eq(id).and(TENANT_ID.eq(tenantId))).map(TransportDocumentEntity::toModel);
    }

    @Override
    public List<TransportDocument> findByInvoiceId(String tenantId, String invoiceId) {
        return find(TENANT_ID.eq(tenantId)).stream()
                .filter(d -> d.getInvoiceIds().contains(invoiceId)).toList();
    }

    @Override
    public List<TransportDocument> findByStatus(String tenantId, ComplianceStatus status) {
        return find(TENANT_ID.eq(tenantId).and(STATUS.eq(status)));
    }

    @Override
    public void delete(String tenantId, String id) {
        documents.findOne(ID.eq(id).and(TENANT_ID.eq(tenantId))).ifPresent(documents::delete);
    }

    private List<TransportDocument> find(QueryFilter filter) {
        try (Stream<TransportDocumentEntity> s = documents.findAll(filter)) {
            return s.map(TransportDocumentEntity::toModel).toList();
        }
    }
}
