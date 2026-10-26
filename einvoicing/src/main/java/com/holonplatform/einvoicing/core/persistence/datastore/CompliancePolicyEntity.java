package com.holonplatform.einvoicing.core.persistence.datastore;

import com.holonplatform.core.beans.Identifier;
import com.holonplatform.einvoicing.api.DocumentKind;
import com.holonplatform.einvoicing.core.model.CompliancePolicy;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.io.Serial;
import java.io.Serializable;

/**
 * One row per published version of a {@link CompliancePolicy}. The
 * {@code (tenant_id, jurisdiction_code, document_kind, policy_version)}
 * UNIQUE constraint prevents two writes for the same version. Reading "the
 * latest" is a query for the highest {@code policy_version} for the
 * (tenant, jurisdiction, kind) triple; reading a pinned version is a lookup
 * of the specific (tenant, jurisdiction, kind, version) quadruple. Rows are
 * never updated or deleted.
 */
@Entity(name = "compliancepolicyentity")
@Table(name = "einv_compliance_policy",
        uniqueConstraints = @UniqueConstraint(name = "uq_einv_policy_tenant_jur_kind_version",
                columnNames = {"tenant_id", "jurisdiction_code", "document_kind", "policy_version"}),
        indexes = @Index(name = "ix_einv_policy_tenant_jur_kind",
                columnList = "tenant_id, jurisdiction_code, document_kind"))
public class CompliancePolicyEntity implements Serializable {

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

    @Enumerated(EnumType.STRING)
    @Column(name = "document_kind", nullable = false, length = 20)
    private DocumentKind documentKind;

    @Column(name = "policy_version", nullable = false)
    private long policyVersion;

    @Column(name = "required", nullable = false)
    private boolean required;

    @Column(name = "rules_config", columnDefinition = "text")
    private String rulesConfig;

    /** Public no-arg constructor, required by the Holon {@code BeanIntrospector} and by JPA. */
    public CompliancePolicyEntity() {
    }

    public static CompliancePolicyEntity from(String id, CompliancePolicy p) {
        CompliancePolicyEntity e = new CompliancePolicyEntity();
        e.id = id;
        e.tenantId = p.getTenantId();
        e.jurisdictionCode = p.getJurisdictionCode();
        e.documentKind = p.getDocumentKind();
        e.policyVersion = p.getVersion();
        e.required = p.isRequired();
        e.rulesConfig = p.getRulesConfig();
        return e;
    }

    public CompliancePolicy toModel() {
        return new CompliancePolicy(tenantId, jurisdictionCode, documentKind, required, rulesConfig, policyVersion);
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    public String getJurisdictionCode() { return jurisdictionCode; }
    public void setJurisdictionCode(String jurisdictionCode) { this.jurisdictionCode = jurisdictionCode; }

    public DocumentKind getDocumentKind() { return documentKind; }
    public void setDocumentKind(DocumentKind documentKind) { this.documentKind = documentKind; }

    public long getPolicyVersion() { return policyVersion; }
    public void setPolicyVersion(long policyVersion) { this.policyVersion = policyVersion; }

    public boolean isRequired() { return required; }
    public void setRequired(boolean required) { this.required = required; }

    public String getRulesConfig() { return rulesConfig; }
    public void setRulesConfig(String rulesConfig) { this.rulesConfig = rulesConfig; }
}
