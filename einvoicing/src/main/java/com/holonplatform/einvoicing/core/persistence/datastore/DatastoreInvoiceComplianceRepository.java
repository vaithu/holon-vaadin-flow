package com.holonplatform.einvoicing.core.persistence.datastore;

import com.holonplatform.core.datastore.Datastore;
import com.holonplatform.core.datastore.beans.BeanDatastoreHelper;
import com.holonplatform.core.property.PathProperty;
import com.holonplatform.core.query.QueryFilter;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;
import com.holonplatform.einvoicing.core.persistence.InvoiceComplianceRepository;
import com.holonplatform.einvoicing.exception.ComplianceConcurrencyException;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Holon {@link Datastore}-backed {@link InvoiceComplianceRepository}. Every
 * query carries the tenant; a record id found under another tenant is
 * reported the same way as "not found".
 */
public class DatastoreInvoiceComplianceRepository implements InvoiceComplianceRepository {

    private static final PathProperty<String> ID = PathProperty.create("id", String.class);
    private static final PathProperty<String> TENANT_ID = PathProperty.create("tenantId", String.class);
    private static final PathProperty<String> INVOICE_ID = PathProperty.create("invoiceId", String.class);
    private static final PathProperty<ComplianceStatus> STATUS =
            PathProperty.create("status", ComplianceStatus.class);

    private final BeanDatastoreHelper<InvoiceComplianceEntity> records;

    public DatastoreInvoiceComplianceRepository(Datastore datastore) {
        this.records = BeanDatastoreHelper.of(datastore, InvoiceComplianceEntity.class);
    }

    @Override
    public InvoiceComplianceRecord save(InvoiceComplianceRecord record) {
        if (record.getTenantId() == null || record.getId() == null) {
            throw new IllegalArgumentException("record.tenantId and record.id must be set");
        }
        Optional<InvoiceComplianceEntity> existing = records.findOne(ID.eq(record.getId()));
        if (existing.isPresent() && !existing.get().getTenantId().equals(record.getTenantId())) {
            throw new IllegalArgumentException("Record " + record.getId() + " belongs to another tenant");
        }
        try {
            InvoiceComplianceEntity row = InvoiceComplianceEntity.from(record);
            InvoiceComplianceEntity saved = existing.isEmpty()
                    ? records.insert(row).getResult().orElse(row)
                    : records.update(row).getResult().orElse(row);
            record.setVersion(saved.getVersion());
            return record;
        } catch (RuntimeException e) {
            throw DatastoreSupport.translate(e,
                    "Compliance record " + record.getId() + " was changed by someone else; reload and retry");
        }
    }

    @Override
    public Optional<InvoiceComplianceRecord> findById(String tenantId, String id) {
        return records.findOne(ID.eq(id).and(TENANT_ID.eq(tenantId))).map(InvoiceComplianceEntity::toModel);
    }

    @Override
    public List<InvoiceComplianceRecord> findByInvoiceId(String tenantId, String invoiceId) {
        return find(TENANT_ID.eq(tenantId).and(INVOICE_ID.eq(invoiceId)));
    }

    @Override
    public List<InvoiceComplianceRecord> findByStatus(String tenantId, ComplianceStatus status) {
        return find(TENANT_ID.eq(tenantId).and(STATUS.eq(status)));
    }

    @Override
    public void delete(String tenantId, String id) {
        records.findOne(ID.eq(id).and(TENANT_ID.eq(tenantId))).ifPresent(records::delete);
    }

    private List<InvoiceComplianceRecord> find(QueryFilter filter) {
        try (Stream<InvoiceComplianceEntity> s = records.findAll(filter)) {
            return s.map(InvoiceComplianceEntity::toModel).toList();
        }
    }
}
