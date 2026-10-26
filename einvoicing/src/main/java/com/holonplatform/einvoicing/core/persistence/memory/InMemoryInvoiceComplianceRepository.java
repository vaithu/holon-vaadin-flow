package com.holonplatform.einvoicing.core.persistence.memory;

import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;
import com.holonplatform.einvoicing.core.persistence.InvoiceComplianceRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe in-memory {@link InvoiceComplianceRepository}; stores and returns copies, like a database would. */
public class InMemoryInvoiceComplianceRepository implements InvoiceComplianceRepository {

    private final Map<String, InvoiceComplianceRecord> store = new ConcurrentHashMap<>();

    @Override
    public InvoiceComplianceRecord save(InvoiceComplianceRecord record) {
        if (record.getTenantId() == null || record.getId() == null) {
            throw new IllegalArgumentException("record.tenantId and record.id must be set");
        }
        InvoiceComplianceRecord existing = store.get(record.getId());
        if (existing != null && !existing.getTenantId().equals(record.getTenantId())) {
            throw new IllegalArgumentException("Record " + record.getId() + " belongs to another tenant");
        }
        store.put(record.getId(), record.copy());
        return record;
    }

    @Override
    public Optional<InvoiceComplianceRecord> findById(String tenantId, String id) {
        return Optional.ofNullable(store.get(id)).filter(r -> r.getTenantId().equals(tenantId))
                .map(InvoiceComplianceRecord::copy);
    }

    @Override
    public List<InvoiceComplianceRecord> findByInvoiceId(String tenantId, String invoiceId) {
        return tenantRecords(tenantId).filter(r -> r.getInvoiceId().equals(invoiceId))
                .map(InvoiceComplianceRecord::copy).toList();
    }

    @Override
    public List<InvoiceComplianceRecord> findByStatus(String tenantId, ComplianceStatus status) {
        return tenantRecords(tenantId).filter(r -> r.getStatus() == status)
                .map(InvoiceComplianceRecord::copy).toList();
    }

    @Override
    public void delete(String tenantId, String id) {
        findById(tenantId, id).ifPresent(r -> store.remove(id));
    }

    private java.util.stream.Stream<InvoiceComplianceRecord> tenantRecords(String tenantId) {
        return store.values().stream().filter(r -> r.getTenantId().equals(tenantId))
                .sorted(Comparator.comparing(InvoiceComplianceRecord::getCreatedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(InvoiceComplianceRecord::getId));
    }
}
