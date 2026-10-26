package com.holonplatform.einvoicing.core.persistence.datastore;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.einvoicing.api.ComplianceStatus;
import com.holonplatform.einvoicing.core.model.TransportDocument;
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
 * Persistent form of a {@link TransportDocument}; table
 * {@code einv_transport_document}, see {@code db/holon-einvoicing/einvoicing_tables.sql}.
 *
 * <p>Read and written through the Holon
 * {@link com.holonplatform.core.datastore.beans.BeanDatastoreHelper}: the
 * {@code jakarta.persistence} annotations supply the data path and column
 * mapping, and every attribute has a public getter/setter pair so the Holon
 * {@code BeanIntrospector} can both read and write it.
 */
@Entity(name = "transportdocumententity")
@Table(name = "einv_transport_document",
        indexes = @Index(name = "ix_einv_transport_tenant_status", columnList = "tenant_id, status"))
public class TransportDocumentEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Identifier
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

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

    @Column(name = "invoice_ids", columnDefinition = "text")
    private String invoiceIds;

    @Column(name = "status_history", columnDefinition = "text")
    private String statusHistory;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Public no-arg constructor, required by the Holon {@code BeanIntrospector} and by JPA. */
    public TransportDocumentEntity() {
    }

    public static TransportDocumentEntity from(TransportDocument d) {
        TransportDocumentEntity e = new TransportDocumentEntity();
        e.id = d.getId();
        e.tenantId = d.getTenantId();
        e.jurisdictionCode = d.getJurisdictionCode();
        e.policyVersion = d.getPolicyVersion();
        e.status = d.getStatus();
        e.externalReference = d.getExternalReference();
        e.createdAt = d.getCreatedAt();
        e.updatedAt = d.getUpdatedAt();
        e.invoiceIds = IdListCodec.toText(d.getInvoiceIds());
        e.statusHistory = StatusHistoryCodec.toText(d.getStatusHistory());
        e.version = d.getVersion();
        return e;
    }

    public TransportDocument toModel() {
        TransportDocument d = new TransportDocument();
        d.setId(id);
        d.setTenantId(tenantId);
        d.setJurisdictionCode(jurisdictionCode);
        d.setPolicyVersion(policyVersion);
        d.setStatus(status);
        d.setExternalReference(externalReference);
        d.setCreatedAt(createdAt);
        d.setUpdatedAt(updatedAt);
        IdListCodec.fromText(invoiceIds).forEach(d::linkInvoice);
        StatusHistoryCodec.fromText(statusHistory).forEach(d::appendStatusHistory);
        d.setVersion(version);
        return d;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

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

    public String getInvoiceIds() { return invoiceIds; }
    public void setInvoiceIds(String invoiceIds) { this.invoiceIds = invoiceIds; }

    public String getStatusHistory() { return statusHistory; }
    public void setStatusHistory(String statusHistory) { this.statusHistory = statusHistory; }

    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
