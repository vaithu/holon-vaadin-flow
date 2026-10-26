package com.holonplatform.einvoicing.core.persistence.datastore;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.core.model.InvoiceComplianceRecord;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Persistent form of an {@link InvoiceComplianceRecord}; table
 * {@code einv_compliance_record}, see {@code db/holon-einvoicing/einvoicing_tables.sql}.
 *
 * <p>Read and written through the Holon
 * {@link com.holonplatform.core.datastore.beans.BeanDatastoreHelper}: the
 * {@code jakarta.persistence} annotations supply the data path and column
 * mapping, and every attribute has a public getter/setter pair so the Holon
 * {@code BeanIntrospector} can both read and write it.
 */
@Entity(name = "invoicecomplianceentity")
@Table(name = "einv_compliance_record",
        indexes = {
                @Index(name = "ix_einv_compliance_tenant_invoice", columnList = "tenant_id, invoice_id"),
                @Index(name = "ix_einv_compliance_tenant_status", columnList = "tenant_id, status")
        })
public class InvoiceComplianceEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Identifier
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "invoice_id", nullable = false, length = 64)
    private String invoiceId;

    @Column(name = "jurisdiction_code", nullable = false, length = 20)
    private String jurisdictionCode;

    @Column(name = "policy_version")
    private Long policyVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ComplianceStatus status;

    @Column(name = "external_reference", length = 200)
    private String externalReference;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "transport_document_ids", columnDefinition = "text")
    private String transportDocumentIds;

    @Column(name = "status_history", columnDefinition = "text")
    private String statusHistory;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Public no-arg constructor, required by the Holon {@code BeanIntrospector} and by JPA. */
    public InvoiceComplianceEntity() {
    }

    public static InvoiceComplianceEntity from(InvoiceComplianceRecord r) {
        InvoiceComplianceEntity e = new InvoiceComplianceEntity();
        e.id = r.getId();
        e.tenantId = r.getTenantId();
        e.invoiceId = r.getInvoiceId();
        e.jurisdictionCode = r.getJurisdictionCode();
        e.policyVersion = r.getPolicyVersion();
        e.status = r.getStatus();
        e.externalReference = r.getExternalReference();
        e.createdAt = r.getCreatedAt();
        e.updatedAt = r.getUpdatedAt();
        e.transportDocumentIds = IdListCodec.toText(r.getTransportDocumentIds());
        e.statusHistory = StatusHistoryCodec.toText(r.getStatusHistory());
        e.version = r.getVersion();
        return e;
    }

    public InvoiceComplianceRecord toModel() {
        InvoiceComplianceRecord r = new InvoiceComplianceRecord();
        r.setId(id);
        r.setTenantId(tenantId);
        r.setInvoiceId(invoiceId);
        r.setJurisdictionCode(jurisdictionCode);
        r.setPolicyVersion(policyVersion);
        r.setStatus(status);
        r.setExternalReference(externalReference);
        r.setCreatedAt(createdAt);
        r.setUpdatedAt(updatedAt);
        IdListCodec.fromText(transportDocumentIds).forEach(r::linkTransportDocument);
        StatusHistoryCodec.fromText(statusHistory).forEach(r::appendStatusHistory);
        r.setVersion(version);
        return r;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    public String getInvoiceId() { return invoiceId; }
    public void setInvoiceId(String invoiceId) { this.invoiceId = invoiceId; }

    public String getJurisdictionCode() { return jurisdictionCode; }
    public void setJurisdictionCode(String jurisdictionCode) { this.jurisdictionCode = jurisdictionCode; }

    public Long getPolicyVersion() { return policyVersion; }
    public void setPolicyVersion(Long policyVersion) { this.policyVersion = policyVersion; }

    public ComplianceStatus getStatus() { return status; }
    public void setStatus(ComplianceStatus status) { this.status = status; }

    public String getExternalReference() { return externalReference; }
    public void setExternalReference(String externalReference) { this.externalReference = externalReference; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public String getTransportDocumentIds() { return transportDocumentIds; }
    public void setTransportDocumentIds(String transportDocumentIds) { this.transportDocumentIds = transportDocumentIds; }

    public String getStatusHistory() { return statusHistory; }
    public void setStatusHistory(String statusHistory) { this.statusHistory = statusHistory; }

    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
